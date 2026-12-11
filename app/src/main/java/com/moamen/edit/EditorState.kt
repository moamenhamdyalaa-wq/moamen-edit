package com.moamen.edit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

enum class Tool { NONE, CROP, ADJUST, FILTER, TEXT, STICKER, SHAPE, DRAW, CUTOUT, LAYERS }

sealed class BitmapOp {
    abstract fun apply(bmp: Bitmap): Bitmap

    data class Rotate(val cw: Boolean) : BitmapOp() {
        override fun apply(bmp: Bitmap): Bitmap {
            val m = Matrix()
            m.postRotate(if (cw) 90f else -90f)
            return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
    }

    data class Flip(val horizontal: Boolean) : BitmapOp() {
        override fun apply(bmp: Bitmap): Bitmap {
            val m = Matrix()
            if (horizontal) m.postScale(-1f, 1f) else m.postScale(1f, -1f)
            return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
    }

    fun toJson(): JSONObject = when (this) {
        is Rotate -> JSONObject().put("t", "rot").put("cw", cw)
        is Flip -> JSONObject().put("t", "flip").put("h", horizontal)
    }

    companion object {
        fun fromJson(o: JSONObject): BitmapOp? = when (o.optString("t")) {
            "rot" -> Rotate(o.optBoolean("cw", true))
            "flip" -> Flip(o.optBoolean("h", true))
            else -> null
        }
    }
}

data class Snapshot(
    val bitmap: Bitmap?,
    val ops: List<BitmapOp>,
    val cutout: Boolean,
    val straighten: Float,
    val crop: RectF,
    val adjust: Adjust,
    val filter: FilterKind,
    val filterIntensity: Float,
    val layers: List<Layer>
)

class EditorState(private val ctx: Context) {

    var bitmap by mutableStateOf<Bitmap?>(null)
    var ops by mutableStateOf<List<BitmapOp>>(emptyList())
    var cutout by mutableStateOf(false)
    var straighten by mutableStateOf(0f)
    var crop by mutableStateOf(RectF(0f, 0f, 1f, 1f))
    var adjust by mutableStateOf(Adjust())
    var filter by mutableStateOf(FilterKind.NONE)
    var filterIntensity by mutableStateOf(0.85f)
    var layers by mutableStateOf<List<Layer>>(emptyList())
    var selectedId by mutableStateOf<String?>(null)
    var tool by mutableStateOf(Tool.NONE)
    var revision by mutableStateOf(0)
    var preview by mutableStateOf<Bitmap?>(null)
    var busy by mutableStateOf<String?>(null)
    var message by mutableStateOf<String?>(null)
    var originalUri by mutableStateOf<Uri?>(null)
    var compare by mutableStateOf(false)
    var cropAspect by mutableStateOf<Float?>(null)
    var drawColor by mutableStateOf(0xFFFF3B30.toInt())
    var drawWidth by mutableStateOf(0.014f)
    var erasing by mutableStateOf(false)
    var textColor by mutableStateOf(0xFFFFFFFF.toInt())
    var shapeColor by mutableStateOf(0xFFFFC65C.toInt())
    var histVersion by mutableStateOf(0)

    private val undoStack = ArrayDeque<Snapshot>()
    private val redoStack = ArrayDeque<Snapshot>()

    val canUndo: Boolean
        get() { histVersion; return undoStack.isNotEmpty() }

    val canRedo: Boolean
        get() { histVersion; return redoStack.isNotEmpty() }

    val selected: Layer?
        get() = layers.firstOrNull { it.id == selectedId }

    fun bump() { revision++ }

    private fun snapshot() = Snapshot(bitmap, ops, cutout, straighten, RectF(crop), adjust, filter, filterIntensity, layers)

    private fun restore(s: Snapshot) {
        bitmap = s.bitmap
        ops = s.ops
        cutout = s.cutout
        straighten = s.straighten
        crop = RectF(s.crop)
        adjust = s.adjust
        filter = s.filter
        filterIntensity = s.filterIntensity
        layers = s.layers
        if (layers.none { it.id == selectedId }) selectedId = null
        bump()
    }

    fun pushUndo() {
        undoStack.addLast(snapshot())
        while (undoStack.size > 24) undoStack.removeFirst()
        redoStack.clear()
        histVersion++
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val s = undoStack.removeLast()
        redoStack.addLast(snapshot())
        restore(s)
        histVersion++
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val s = redoStack.removeLast()
        undoStack.addLast(snapshot())
        restore(s)
        histVersion++
    }

    fun mutate(block: () -> Unit) {
        pushUndo()
        block()
        bump()
    }

    suspend fun open(uri: Uri) {
        busy = "جاري تحميل الصورة…"
        val bmp = withContext(Dispatchers.IO) { Engine.loadBitmap(ctx, uri, 2000) }
        busy = null
        if (bmp == null) {
            message = "مش قادر أفتح الصورة دي"
            return
        }
        setBitmap(bmp, uri)
    }

    fun setBitmap(bmp: Bitmap, uri: Uri?) {
        bitmap = bmp
        originalUri = uri
        ops = emptyList()
        cutout = false
        straighten = 0f
        crop = RectF(0f, 0f, 1f, 1f)
        adjust = Adjust()
        filter = FilterKind.NONE
        filterIntensity = 0.85f
        layers = emptyList()
        selectedId = null
        tool = Tool.NONE
        cropAspect = null
        undoStack.clear()
        redoStack.clear()
        histVersion++
        bump()
    }

    fun blank(width: Int, height: Int, color: Int) {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        setBitmap(bmp, null)
    }

    // ------------------------------------------------------------- transform

    fun rotate90(cw: Boolean) {
        val b = bitmap ?: return
        val nb = BitmapOp.Rotate(cw).apply(b)
        mutate {
            bitmap = nb
            ops = ops + BitmapOp.Rotate(cw)
            crop = if (cw) RectF(1f - crop.bottom, crop.left, 1f - crop.top, crop.right)
            else RectF(crop.top, 1f - crop.right, crop.bottom, 1f - crop.left)
            layers = layers.map { rotateLayer(it, cw) }
        }
    }

    fun flip(horizontal: Boolean) {
        val b = bitmap ?: return
        val nb = BitmapOp.Flip(horizontal).apply(b)
        mutate {
            bitmap = nb
            ops = ops + BitmapOp.Flip(horizontal)
            crop = if (horizontal) RectF(1f - crop.right, crop.top, 1f - crop.left, crop.bottom)
            else RectF(crop.left, 1f - crop.bottom, crop.right, 1f - crop.top)
            layers = layers.map { flipLayer(it, horizontal) }
        }
    }

    private fun rotateLayer(l: Layer, cw: Boolean): Layer = when (l) {
        is TextLayer -> {
            val nx = if (cw) 1f - l.cy else l.cy
            val ny = if (cw) l.cx else 1f - l.cx
            l.copy(cx = nx, cy = ny, rotation = l.rotation + if (cw) 90f else -90f)
        }
        is StickerLayer -> {
            val nx = if (cw) 1f - l.cy else l.cy
            val ny = if (cw) l.cx else 1f - l.cx
            l.copy(cx = nx, cy = ny, rotation = l.rotation + if (cw) 90f else -90f)
        }
        is ShapeLayer -> {
            val nx = if (cw) 1f - l.cy else l.cy
            val ny = if (cw) l.cx else 1f - l.cx
            l.copy(cx = nx, cy = ny, rotation = l.rotation + if (cw) 90f else -90f)
        }
        is DrawLayer -> {
            val strokes = l.strokes.map { s ->
                val pts = FloatArray(s.points.size)
                var i = 0
                while (i + 1 < s.points.size) {
                    val x = s.points[i]
                    val y = s.points[i + 1]
                    if (cw) { pts[i] = 1f - y; pts[i + 1] = x } else { pts[i] = y; pts[i + 1] = 1f - x }
                    i += 2
                }
                s.copy(points = pts)
            }
            l.copy(strokes = strokes)
        }
    }

    private fun flipLayer(l: Layer, horizontal: Boolean): Layer = when (l) {
        is TextLayer -> l.copy(
            cx = if (horizontal) 1f - l.cx else l.cx,
            cy = if (horizontal) l.cy else 1f - l.cy,
            rotation = -l.rotation
        )
        is StickerLayer -> l.copy(
            cx = if (horizontal) 1f - l.cx else l.cx,
            cy = if (horizontal) l.cy else 1f - l.cy,
            rotation = -l.rotation
        )
        is ShapeLayer -> l.copy(
            cx = if (horizontal) 1f - l.cx else l.cx,
            cy = if (horizontal) l.cy else 1f - l.cy,
            rotation = -l.rotation
        )
        is DrawLayer -> {
            val strokes = l.strokes.map { s ->
                val pts = FloatArray(s.points.size)
                var i = 0
                while (i + 1 < s.points.size) {
                    pts[i] = if (horizontal) 1f - s.points[i] else s.points[i]
                    pts[i + 1] = if (horizontal) s.points[i + 1] else 1f - s.points[i + 1]
                    i += 2
                }
                s.copy(points = pts)
            }
            l.copy(strokes = strokes)
        }
    }

    fun resetCrop() {
        mutate {
            crop = RectF(0f, 0f, 1f, 1f)
            straighten = 0f
            cropAspect = null
        }
    }

    // ---------------------------------------------------------------- layers

    fun addLayer(l: Layer) {
        mutate { layers = layers + l }
        selectedId = l.id
    }

    fun updateLayer(id: String, f: (Layer) -> Layer) {
        layers = layers.map { if (it.id == id) f(it) else it }
        bump()
    }

    fun removeLayer(id: String) {
        mutate { layers = layers.filterNot { it.id == id } }
        if (selectedId == id) selectedId = null
    }

    fun moveLayer(id: String, up: Boolean) {
        val i = layers.indexOfFirst { it.id == id }
        if (i < 0) return
        val j = if (up) i + 1 else i - 1
        if (j < 0 || j >= layers.size) return
        mutate {
            val list = layers.toMutableList()
            val item = list.removeAt(i)
            list.add(j, item)
            layers = list
        }
    }

    fun addStroke(stroke: BrushStroke) {
        val existing = layers.filterIsInstance<DrawLayer>().firstOrNull()
        if (existing == null) {
            addLayer(DrawLayer(strokes = listOf(stroke)))
        } else {
            pushUndo()
            updateLayer(existing.id) { (it as DrawLayer).copy(strokes = it.strokes + stroke) }
        }
    }

    fun undoStroke() {
        val existing = layers.filterIsInstance<DrawLayer>().firstOrNull() ?: return
        if (existing.strokes.isEmpty()) return
        pushUndo()
        updateLayer(existing.id) { (it as DrawLayer).copy(strokes = it.strokes.dropLast(1)) }
    }

    // -------------------------------------------------------------- cutout

    suspend fun removeBackground() {
        val b = bitmap ?: return
        busy = "بشيل الخلفية…"
        val out = withContext(Dispatchers.Default) { Cutout.removeBackground(ctx, b) }
        busy = null
        if (out == null) {
            message = "مش لاقي جسم واضح في الصورة أشيله. جرّب صورة فيها عنصر واضح."
            return
        }
        pushUndo()
        bitmap = out
        cutout = true
        bump()
    }

    fun restoreBackground() {
        val uri = originalUri
        if (uri == null) {
            message = "الصورة دي مرسومة، مفيش خلفية أصلية"
            return
        }
        pushUndo()
        val bmp = Engine.loadBitmap(ctx, uri, 2000)
        if (bmp != null) {
            var b: Bitmap = bmp
            for (op in ops) { val next = op.apply(b); if (next != null) b = next }
            bitmap = b
        }
        cutout = false
        bump()
    }

    // -------------------------------------------------------------- export

    private fun exportCap(): Int {
        val maxMem = Runtime.getRuntime().maxMemory()
        val px = maxMem * 0.35 / 12.0
        val side = Math.sqrt(px).toInt()
        return side.coerceIn(2000, 4096)
    }

    suspend fun exportFull(): Bitmap? {
        val work = bitmap ?: return null
        val cap = exportCap()
        return withContext(Dispatchers.Default) {
            runCatching {
                var src: Bitmap = work
                val uri = originalUri
                if (uri != null) {
                    val full = Engine.loadBitmap(ctx, uri, cap)
                    if (full != null) src = full
                }
                for (op in ops) {
                    val next = op.apply(src)
                    if (next !== src && src !== work) src.recycle()
                    src = next
                }
                if (cutout) {
                    val c = Cutout.removeBackground(ctx, src)
                    if (c != null) src = c
                }
                Engine.render(src, straighten, crop, adjust, filter, filterIntensity, layers, cap)
            }.getOrNull()
        }
    }

    // ------------------------------------------------------------- project

    fun projectFile() = File(ctx.filesDir, "project.json")
    fun baseFile() = File(ctx.filesDir, "base.png")

    fun hasProject(): Boolean = projectFile().exists() && baseFile().exists()

    suspend fun saveProject() = withContext(Dispatchers.IO) {
        val b = bitmap ?: return@withContext
        runCatching {
            FileOutputStream(baseFile()).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val o = ModelJson.encode(straighten, crop, adjust, filter, filterIntensity, layers)
            val opsArr = JSONArray()
            ops.forEach { opsArr.put(it.toJson()) }
            o.put("ops", opsArr)
            o.put("cutout", cutout)
            projectFile().writeText(o.toString())
        }
    }

    fun loadProject(): Boolean {
        val pf = projectFile()
        val bf = baseFile()
        if (!pf.exists() || !bf.exists()) return false
        return runCatching {
            val b = BitmapFactory.decodeFile(bf.absolutePath)
            if (b == null) {
                false
            } else {
                val o = JSONObject(pf.readText())
                bitmap = b
                ops = runCatching {
                    val arr = o.optJSONArray("ops") ?: JSONArray()
                    (0 until arr.length()).mapNotNull { i -> BitmapOp.fromJson(arr.optJSONObject(i) ?: JSONObject()) }
                }.getOrDefault(emptyList())
                cutout = o.optBoolean("cutout", false)
                straighten = o.optDouble("straighten", 0.0).toFloat()
                crop = ModelJson.decodeCrop(o)
                adjust = ModelJson.decodeAdjust(o)
                filter = ModelJson.decodeFilter(o)
                filterIntensity = o.optDouble("filterIntensity", 0.85).toFloat()
                layers = ModelJson.decodeLayers(o)
                selectedId = null
                tool = Tool.NONE
                originalUri = null
                undoStack.clear()
                redoStack.clear()
                histVersion++
                bump()
                true
            }
        }.getOrDefault(false)
    }

    fun clearProject() {
        runCatching { projectFile().delete() }
        runCatching { baseFile().delete() }
    }

    fun previewSize(): Int {
        val b = bitmap ?: return 1400
        val long = max(b.width, b.height)
        return min(1500, long)
    }
}
