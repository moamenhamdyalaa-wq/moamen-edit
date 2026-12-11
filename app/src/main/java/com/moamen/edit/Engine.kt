package com.moamen.edit

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object Engine {

    // ---------------------------------------------------------------- filters

    private fun matrixOf(vararg v: Float) = ColorMatrix(v)

    fun filterMatrix(kind: FilterKind): ColorMatrix = when (kind) {
        FilterKind.NONE -> ColorMatrix()
        FilterKind.WARM -> matrixOf(
            1.10f, 0f, 0f, 0f, 6f,
            0f, 1.03f, 0f, 0f, 2f,
            0f, 0f, 0.92f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterKind.COOL -> matrixOf(
            0.93f, 0f, 0f, 0f, -4f,
            0f, 1.01f, 0f, 0f, 2f,
            0f, 0f, 1.12f, 0f, 8f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterKind.VIVID -> {
            val m = ColorMatrix(); m.setSaturation(1.38f)
            m.postConcat(matrixOf(
                1.08f, 0f, 0f, 0f, -10f,
                0f, 1.08f, 0f, 0f, -10f,
                0f, 0f, 1.08f, 0f, -10f,
                0f, 0f, 0f, 1f, 0f
            ))
            m
        }
        FilterKind.SEPIA -> matrixOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterKind.MONO -> {
            val m = ColorMatrix(); m.setSaturation(0f)
            m.postConcat(matrixOf(
                1.14f, 0f, 0f, 0f, -18f,
                0f, 1.14f, 0f, 0f, -18f,
                0f, 0f, 1.14f, 0f, -18f,
                0f, 0f, 0f, 1f, 0f
            ))
            m
        }
        FilterKind.FADE -> {
            val m = ColorMatrix(); m.setSaturation(0.85f)
            m.postConcat(matrixOf(
                0.88f, 0f, 0f, 0f, 26f,
                0f, 0.88f, 0f, 0f, 24f,
                0f, 0f, 0.88f, 0f, 22f,
                0f, 0f, 0f, 1f, 0f
            ))
            m
        }
        FilterKind.CINEMA -> {
            val m = ColorMatrix(); m.setSaturation(0.88f)
            m.postConcat(matrixOf(
                1.16f, 0f, 0f, 0f, -14f,
                0f, 1.12f, 0f, 0f, -10f,
                0f, 0f, 1.05f, 0f, -2f,
                0f, 0f, 0f, 1f, 0f
            ))
            m
        }
        FilterKind.SUNSET -> matrixOf(
            1.16f, 0f, 0f, 0f, 14f,
            0f, 1.02f, 0f, 0f, 2f,
            0f, 0f, 0.86f, 0f, -12f,
            0f, 0f, 0f, 1f, 0f
        )
        FilterKind.NEON -> {
            val m = ColorMatrix(); m.setSaturation(1.65f)
            m.postConcat(matrixOf(
                1.12f, 0f, 0f, 0f, -8f,
                0f, 1.10f, 0f, 0f, -8f,
                0f, 0f, 1.20f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f
            ))
            m
        }
        FilterKind.MATTE -> {
            val m = ColorMatrix(); m.setSaturation(0.92f)
            m.postConcat(matrixOf(
                0.92f, 0f, 0f, 0f, 18f,
                0f, 0.92f, 0f, 0f, 17f,
                0f, 0f, 0.92f, 0f, 15f,
                0f, 0f, 0f, 1f, 0f
            ))
            m
        }
        FilterKind.VINTAGE -> matrixOf(
            0.62f, 0.32f, 0.10f, 0f, 14f,
            0.22f, 0.68f, 0.10f, 0f, 8f,
            0.18f, 0.28f, 0.52f, 0f, 2f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    private val IDENTITY = FloatArray(20).also { for (i in 0 until 20) it[i] = if (i % 6 == 0) 1f else 0f }

    private fun lerp(a: FloatArray, b: FloatArray, t: Float): ColorMatrix {
        val out = FloatArray(20)
        for (i in 0 until 20) out[i] = a[i] + (b[i] - a[i]) * t
        return ColorMatrix(out)
    }

    fun adjustMatrix(a: Adjust): ColorMatrix {
        val cm = ColorMatrix()
        if (a.exposure != 0f) {
            val k = Math.pow(2.0, (a.exposure * 1.1).toDouble()).toFloat()
            cm.postConcat(ColorMatrix().apply { setScale(k, k, k, 1f) })
        }
        if (a.brightness != 0f) {
            val t = a.brightness * 80f
            cm.postConcat(
                matrixOf(
                    1f, 0f, 0f, 0f, t,
                    0f, 1f, 0f, 0f, t,
                    0f, 0f, 1f, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        if (a.contrast != 0f) {
            val c = 1f + a.contrast * 0.85f
            val t = (1f - c) * 127.5f
            cm.postConcat(
                matrixOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        if (a.saturation != 0f) {
            cm.postConcat(ColorMatrix().apply { setSaturation(max(0f, 1f + a.saturation)) })
        }
        if (a.warmth != 0f) {
            val t = a.warmth * 42f
            cm.postConcat(
                matrixOf(
                    1f, 0f, 0f, 0f, t,
                    0f, 1f, 0f, 0f, t * 0.25f,
                    0f, 0f, 1f, 0f, -t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        return cm
    }

    fun combinedMatrix(adjust: Adjust, filter: FilterKind, intensity: Float): ColorMatrix {
        val adj = adjustMatrix(adjust)
        if (filter == FilterKind.NONE || intensity <= 0f) return adj
        val f = lerp(IDENTITY, filterMatrix(filter).array, intensity.coerceIn(0f, 1f))
        val out = ColorMatrix(f.array)
        out.postConcat(adj)
        return out
    }

    // ------------------------------------------------------------------ types

    fun typeface(font: FontKind, bold: Boolean, italic: Boolean): Typeface =
        Fonts.typeface(font, bold, italic)

    // -------------------------------------------------------------- rendering

    fun render(
        src: Bitmap,
        straighten: Float,
        crop: RectF,
        adjust: Adjust,
        filter: FilterKind,
        filterIntensity: Float,
        layers: List<Layer>,
        maxSide: Int
    ): Bitmap {
        var img: Bitmap = if (abs(straighten) > 0.01f) rotateZoom(src, straighten) else src

        val cw = (crop.width() * img.width).toInt().coerceIn(8, img.width)
        val ch = (crop.height() * img.height).toInt().coerceIn(8, img.height)
        val cx = (crop.left * img.width).toInt().coerceIn(0, img.width - cw)
        val cy = (crop.top * img.height).toInt().coerceIn(0, img.height - ch)
        var work: Bitmap = if (cw == img.width && ch == img.height) img
        else Bitmap.createBitmap(img, cx, cy, cw, ch)

        val longSide = max(work.width, work.height)
        if (longSide > maxSide) {
            val s = maxSide.toFloat() / longSide
            val scaled = Bitmap.createScaledBitmap(
                work,
                max(8, (work.width * s).toInt()),
                max(8, (work.height * s).toInt()),
                true
            )
            if (work !== img && work !== src) work.recycle()
            work = scaled
        }

        var out = Bitmap.createBitmap(work.width, work.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val cm = combinedMatrix(adjust, filter, filterIntensity)
        if (!isIdentity(cm)) paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(work, 0f, 0f, paint)
        if (work !== src && work !== img) work.recycle()

        if (adjust.sharpness > 0.01f) sharpen(out, adjust.sharpness)
        if (adjust.blur > 0.01f) {
            val blurred = blur(out, adjust.blur)
            out.recycle()
            out = blurred
        }
        if (adjust.vignette > 0.01f) vignette(out, adjust.vignette)
        drawLayers(Canvas(out), layers)
        return out
    }

    private fun isIdentity(cm: ColorMatrix): Boolean {
        val a = cm.array
        for (i in 0 until 20) if (abs(a[i] - IDENTITY[i]) > 0.0005f) return false
        return true
    }

    fun rotateZoom(src: Bitmap, deg: Float): Bitmap {
        val w = src.width
        val h = src.height
        val rad = Math.toRadians(deg.toDouble())
        val c = abs(cos(rad)).toFloat()
        val s = abs(sin(rad)).toFloat()
        val scale = max(w / (w * c + h * s), h / (w * s + h * c))
        val m = Matrix()
        m.postRotate(deg, w / 2f, h / 2f)
        m.postScale(scale, scale, w / 2f, h / 2f)
        val rot = Bitmap.createBitmap(src, 0, 0, w, h, m, true)
        val left = ((rot.width - w) / 2).coerceAtLeast(0)
        val top = ((rot.height - h) / 2).coerceAtLeast(0)
        val cw = min(w, rot.width - left)
        val ch = min(h, rot.height - top)
        val cropped = Bitmap.createBitmap(rot, left, top, cw, ch)
        if (rot !== cropped) rot.recycle()
        return cropped
    }

    private fun sharpen(bmp: Bitmap, amount: Float) {
        val w = bmp.width
        val h = bmp.height
        if (w < 3 || h < 3) return
        val a = amount.coerceIn(0f, 1f) * 0.9f
        val src = IntArray(w * h)
        bmp.getPixels(src, 0, w, 0, 0, w, h)
        val dst = IntArray(w * h)
        System.arraycopy(src, 0, dst, 0, src.size)
        val center = 1f + 4f * a
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                var r = 0f
                var g = 0f
                var b = 0f
                val c0 = src[i]
                r += ((c0 shr 16) and 0xFF) * center
                g += ((c0 shr 8) and 0xFF) * center
                b += (c0 and 0xFF) * center
                val n = intArrayOf(i - 1, i + 1, i - w, i + w)
                for (k in 0 until 4) {
                    val c1 = src[n[k]]
                    r -= ((c1 shr 16) and 0xFF) * a
                    g -= ((c1 shr 8) and 0xFF) * a
                    b -= (c1 and 0xFF) * a
                }
                val alpha = c0 ushr 24
                dst[i] = (alpha shl 24) or
                        (r.toInt().coerceIn(0, 255) shl 16) or
                        (g.toInt().coerceIn(0, 255) shl 8) or
                        b.toInt().coerceIn(0, 255)
            }
        }
        bmp.setPixels(dst, 0, w, 0, 0, w, h)
    }

    private fun blur(bmp: Bitmap, amount: Float): Bitmap {
        val factor = 1f / (1f + amount * 22f)
        var sw = max(4, (bmp.width * factor).toInt())
        var sh = max(4, (bmp.height * factor).toInt())
        var small = Bitmap.createScaledBitmap(bmp, sw, sh, true)
        val pass2 = Bitmap.createScaledBitmap(small, max(2, sw / 2), max(2, sh / 2), true)
        small.recycle()
        val up = Bitmap.createScaledBitmap(pass2, bmp.width, bmp.height, true)
        pass2.recycle()
        return up
    }

    private fun vignette(bmp: Bitmap, amount: Float) {
        val w = bmp.width
        val h = bmp.height
        val canvas = Canvas(bmp)
        val alpha = (amount.coerceIn(0f, 1f) * 235).toInt()
        val shader = RadialGradient(
            w / 2f, h / 2f, max(w, h) * 0.72f,
            intArrayOf(0x00000000, 0x00000000, (alpha shl 24)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = shader
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    }

    // ----------------------------------------------------------------- layers

    fun drawLayers(canvas: Canvas, layers: List<Layer>) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        for (layer in layers) {
            if (!layer.visible) continue
            when (layer) {
                is TextLayer -> drawText(canvas, layer, w, h)
                is StickerLayer -> drawSticker(canvas, layer, w, h)
                is ShapeLayer -> drawShape(canvas, layer, w, h)
                is DrawLayer -> drawStrokes(canvas, layer, w, h)
            }
        }
    }

    private fun drawText(canvas: Canvas, layer: TextLayer, w: Float, h: Float) {
        if (layer.text.isBlank()) return
        val base = min(w, h)
        val px = max(8f, layer.size * base)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.textSize = px
        tp.typeface = typeface(layer.font, layer.bold, layer.italic)
        tp.color = layer.color
        val alpha = (255 * layer.opacity.coerceIn(0f, 1f)).toInt()
        tp.alpha = alpha
        if (layer.shadow) tp.setShadowLayer(px * 0.14f, 0f, px * 0.05f, 0xAA000000.toInt())
        val align = when (layer.align) {
            AlignKind.START -> Layout.Alignment.ALIGN_NORMAL
            AlignKind.CENTER -> Layout.Alignment.ALIGN_CENTER
            AlignKind.END -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val maxWidth = max(16, (w * 0.94f).toInt())
        val layout = StaticLayout.Builder
            .obtain(layer.text, 0, layer.text.length, tp, maxWidth)
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
            .setLineSpacing(0f, 1.08f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(layer.cx * w, layer.cy * h)
        canvas.rotate(layer.rotation)
        if (layer.background) {
            val pad = px * 0.28f
            val bg = Paint(Paint.ANTI_ALIAS_FLAG)
            bg.color = 0x66000000
            val rect = RectF(
                -layout.width / 2f - pad,
                -layout.height / 2f - pad,
                layout.width / 2f + pad,
                layout.height / 2f + pad
            )
            canvas.drawRoundRect(rect, px * 0.22f, px * 0.22f, bg)
        }
        canvas.translate(-layout.width / 2f, -layout.height / 2f)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawSticker(canvas: Canvas, layer: StickerLayer, w: Float, h: Float) {
        val base = min(w, h)
        val px = max(10f, layer.scale * base)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.textSize = px
        tp.alpha = (255 * layer.opacity.coerceIn(0f, 1f)).toInt()
        val layout = StaticLayout.Builder
            .obtain(layer.emoji, 0, layer.emoji.length, tp, max(16, (px * 3).toInt()))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(layer.cx * w, layer.cy * h)
        canvas.rotate(layer.rotation)
        canvas.translate(-layout.width / 2f, -layout.height / 2f)
        layout.draw(canvas)
        canvas.restore()
    }

    fun shapePath(kind: ShapeKind, size: Float): Path {
        val p = Path()
        val r = size / 2f
        when (kind) {
            ShapeKind.RECT -> p.addRoundRect(RectF(-r, -r, r, r), size * 0.08f, size * 0.08f, Path.Direction.CW)
            ShapeKind.CIRCLE -> p.addCircle(0f, 0f, r, Path.Direction.CW)
            ShapeKind.TRIANGLE -> {
                p.moveTo(0f, -r)
                p.lineTo(r, r)
                p.lineTo(-r, r)
                p.close()
            }
            ShapeKind.STAR -> {
                val outer = r
                val inner = r * 0.45f
                for (i in 0 until 10) {
                    val ang = Math.toRadians((-90 + i * 36).toDouble())
                    val rad = if (i % 2 == 0) outer else inner
                    val x = (cos(ang) * rad).toFloat()
                    val y = (sin(ang) * rad).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
            }
            ShapeKind.LINE -> {
                p.moveTo(-r, 0f)
                p.lineTo(r, 0f)
            }
            ShapeKind.ARROW -> {
                p.moveTo(-r, 0f)
                p.lineTo(r * 0.45f, 0f)
                p.moveTo(r * 0.1f, -r * 0.42f)
                p.lineTo(r, 0f)
                p.lineTo(r * 0.1f, r * 0.42f)
            }
        }
        return p
    }

    private fun drawShape(canvas: Canvas, layer: ShapeLayer, w: Float, h: Float) {
        val base = min(w, h)
        val size = max(12f, layer.scale * base)
        val p = shapePath(layer.kind, size)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = layer.color
        paint.alpha = (255 * layer.opacity.coerceIn(0f, 1f)).toInt()
        if (layer.filled) {
            paint.style = Paint.Style.FILL
        } else {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(1f, layer.strokeWidth * base)
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
        }
        canvas.save()
        canvas.translate(layer.cx * w, layer.cy * h)
        canvas.rotate(layer.rotation)
        canvas.drawPath(p, paint)
        canvas.restore()
    }

    private fun drawStrokes(canvas: Canvas, layer: DrawLayer, w: Float, h: Float) {
        if (layer.strokes.isEmpty()) return
        val layerBmp = Bitmap.createBitmap(
            max(1, w.toInt()), max(1, h.toInt()), Bitmap.Config.ARGB_8888
        )
        val lc = Canvas(layerBmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        val base = min(w, h)
        for (s in layer.strokes) {
            paint.strokeWidth = max(1f, s.width * base)
            if (s.erase) {
                paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
                paint.color = Color.TRANSPARENT
            } else {
                paint.xfermode = null
                paint.color = s.color
            }
            if (s.points.size >= 4) {
                val path = Path()
                path.moveTo(s.points[0] * w, s.points[1] * h)
                var i = 2
                while (i + 1 < s.points.size) {
                    path.lineTo(s.points[i] * w, s.points[i + 1] * h)
                    i += 2
                }
                lc.drawPath(path, paint)
            } else if (s.points.size == 2) {
                lc.drawPoint(s.points[0] * w, s.points[1] * h, paint)
            }
        }
        val p = Paint(Paint.FILTER_BITMAP_FLAG)
        p.alpha = (255 * layer.opacity.coerceIn(0f, 1f)).toInt()
        canvas.drawBitmap(layerBmp, 0f, 0f, p)
        layerBmp.recycle()
    }

    // ------------------------------------------------------------ image input

    fun loadBitmap(ctx: Context, uri: Uri, maxSide: Int): Bitmap? {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bmp = runCatching {
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull() ?: return null

        val orientation = runCatching {
            cr.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
        }
        if (!m.isIdentity) {
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (rotated !== bmp) bmp.recycle()
            bmp = rotated
        }
        val longSide = max(bmp.width, bmp.height)
        if (longSide > maxSide) {
            val s = maxSide.toFloat() / longSide
            val scaled = Bitmap.createScaledBitmap(
                bmp,
                max(1, (bmp.width * s).toInt()),
                max(1, (bmp.height * s).toInt()),
                true
            )
            bmp.recycle()
            bmp = scaled
        }
        return bmp
    }

    fun saveToGallery(ctx: Context, bmp: Bitmap, namePrefix: String = "MoamenEdit", png: Boolean = false): Uri? {
        val ext = if (png) "png" else "jpg"
        val name = namePrefix + "_" + System.currentTimeMillis() + "." + ext
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, if (png) "image/png" else "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MoamenEdit")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        runCatching {
            resolver.openOutputStream(uri)?.use { os ->
                if (png) bmp.compress(Bitmap.CompressFormat.PNG, 100, os)
                else bmp.compress(Bitmap.CompressFormat.JPEG, 95, os)
            }
        }.onFailure { return null }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }

    fun saveToCache(ctx: Context, bmp: Bitmap, png: Boolean = false): File {
        val dir = File(ctx.cacheDir, "share")
        if (!dir.exists()) dir.mkdirs()
        val f = File(dir, "moamen_edit_" + System.currentTimeMillis() + if (png) ".png" else ".jpg")
        FileOutputStream(f).use {
            if (png) bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            else bmp.compress(Bitmap.CompressFormat.JPEG, 95, it)
        }
        return f
    }
}
