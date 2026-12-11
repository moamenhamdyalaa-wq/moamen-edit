package com.moamen.edit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { if (cont.isActive) cont.resume(it) }
    addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
}

/**
 * Background removal. Primary path is ML Kit's on-device subject segmentation
 * (bundled model, no account, no network). If the device has no usable model or
 * finds no subject, it falls back to a plain-background flood cut from the edges.
 */
object Cutout {

    var lastEngine: String? = null
        private set

    suspend fun removeBackground(ctx: Context, src: Bitmap): Bitmap? {
        val viaMl = runCatching { mlKit(src) }.getOrNull()
        if (viaMl != null) {
            lastEngine = "mlkit"
            return viaMl
        }
        val viaFlood = runCatching { edgeCut(src) }.getOrNull()
        lastEngine = if (viaFlood != null) "edge" else null
        return viaFlood
    }

    private suspend fun mlKit(src: Bitmap): Bitmap? {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .enableForegroundConfidenceMask()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        try {
            val image = InputImage.fromBitmap(src, 0)
            val result = segmenter.process(image).awaitTask()
            return result.foregroundBitmap
        } finally {
            runCatching { segmenter.close() }
        }
    }

    /** Removes a near-uniform background connected to the image edges. */
    private fun edgeCut(src: Bitmap): Bitmap? {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return null
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)

        var rs = 0L; var gs = 0L; var bs = 0L; var n = 0
        fun sample(i: Int) { val c = px[i]; rs += (c shr 16) and 0xFF; gs += (c shr 8) and 0xFF; bs += c and 0xFF; n++ }
        for (x in 0 until w) { sample(x); sample((h - 1) * w + x) }
        for (y in 0 until h) { sample(y * w); sample(y * w + w - 1) }
        val r0 = (rs / n).toInt(); val g0 = (gs / n).toInt(); val b0 = (bs / n).toInt()
        val tol = 46.0

        val seen = BooleanArray(w * h)
        val stack = IntArray(w * h)
        var sp = 0
        fun near(i: Int): Boolean {
            val c = px[i]
            val dr = ((c shr 16) and 0xFF) - r0
            val dg = ((c shr 8) and 0xFF) - g0
            val db = (c and 0xFF) - b0
            return Math.sqrt((dr * dr + dg * dg + db * db).toDouble()) < tol
        }
        for (x in 0 until w) { for (i in intArrayOf(x, (h - 1) * w + x)) if (!seen[i] && near(i)) { seen[i] = true; stack[sp++] = i } }
        for (y in 0 until h) { for (i in intArrayOf(y * w, y * w + w - 1)) if (!seen[i] && near(i)) { seen[i] = true; stack[sp++] = i } }
        while (sp > 0) {
            val i = stack[--sp]
            val x = i % w; val y = i / w
            if (x > 0 && !seen[i - 1] && near(i - 1)) { seen[i - 1] = true; stack[sp++] = i - 1 }
            if (x < w - 1 && !seen[i + 1] && near(i + 1)) { seen[i + 1] = true; stack[sp++] = i + 1 }
            if (y > 0 && !seen[i - w] && near(i - w)) { seen[i - w] = true; stack[sp++] = i - w }
            if (y < h - 1 && !seen[i + w] && near(i + w)) { seen[i + w] = true; stack[sp++] = i + w }
        }
        var removed = 0
        for (i in 0 until w * h) if (seen[i]) { px[i] = px[i] and 0x00FFFFFF; removed++ }
        if (removed < (w * h) / 100 || removed > (w * h) * 95 / 100) return null

        val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        mask.setPixels(px, 0, w, 0, 0, w, h)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(mask, 0f, 0f, null)
        // soften the cut edge
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        val feather = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val fc = Canvas(feather)
        val soft = 2f
        val p2 = Paint(Paint.ANTI_ALIAS_FLAG)
        p2.color = 0xFFFFFFFF.toInt()
        fc.drawRect(soft, soft, w - soft, h - soft, p2)
        canvas.drawBitmap(feather, 0f, 0f, paint)
        mask.recycle()
        feather.recycle()
        return out
    }

    fun hasAlpha(bmp: Bitmap): Boolean {
        if (!bmp.hasAlpha()) return false
        val px = IntArray(bmp.width)
        for (y in 0 until bmp.height step 17) {
            bmp.getPixels(px, 0, bmp.width, 0, y, bmp.width, 1)
            for (c in px) if (abs((c ushr 24) - 255) > 4) return true
        }
        return false
    }
}
