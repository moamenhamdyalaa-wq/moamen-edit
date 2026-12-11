package com.moamen.edit

import android.graphics.Bitmap
import android.graphics.RectF
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Photo adjustments, all normalised to -1..1 (0 = untouched). */
data class Adjust(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val exposure: Float = 0f,
    val warmth: Float = 0f,
    val sharpness: Float = 0f,
    val vignette: Float = 0f,
    val blur: Float = 0f
) {
    val isDefault: Boolean
        get() = brightness == 0f && contrast == 0f && saturation == 0f && exposure == 0f &&
                warmth == 0f && sharpness == 0f && vignette == 0f && blur == 0f
}

enum class FilterKind(val label: String) {
    NONE("بدون"),
    WARM("دافئ"),
    COOL("بارد"),
    VIVID("حيوي"),
    SEPIA("كلاسيك"),
    MONO("أبيض وأسود"),
    FADE("حالم"),
    CINEMA("سينمائي"),
    SUNSET("غروب"),
    NEON("نيون"),
    MATTE("مطفي"),
    VINTAGE("قديم")
}

enum class ShapeKind(val label: String) {
    RECT("مستطيل"), CIRCLE("دايرة"), TRIANGLE("مثلث"), STAR("نجمة"), LINE("خط"), ARROW("سهم")
}

enum class AlignKind(val label: String) { START("يمين"), CENTER("وسط"), END("شمال") }

enum class FontKind(val label: String) {
    SYSTEM("النظام"), SANS("عادي"), SERIF("أميري"), MONO("أحادي"), CURSIVE("يدوي")
}

sealed class Layer {
    abstract val id: String
    abstract val visible: Boolean
    abstract val opacity: Float
}

data class TextLayer(
    override val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val cx: Float = 0.5f,
    val cy: Float = 0.5f,
    val size: Float = 0.09f,
    val color: Int = 0xFFFFFFFF.toInt(),
    val align: AlignKind = AlignKind.CENTER,
    val rotation: Float = 0f,
    val font: FontKind = FontKind.SERIF,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val shadow: Boolean = true,
    val background: Boolean = false,
    override val visible: Boolean = true,
    override val opacity: Float = 1f
) : Layer()

data class StickerLayer(
    override val id: String = UUID.randomUUID().toString(),
    val emoji: String = "😀",
    val cx: Float = 0.5f,
    val cy: Float = 0.5f,
    val scale: Float = 0.22f,
    val rotation: Float = 0f,
    override val visible: Boolean = true,
    override val opacity: Float = 1f
) : Layer()

data class ShapeLayer(
    override val id: String = UUID.randomUUID().toString(),
    val kind: ShapeKind = ShapeKind.RECT,
    val cx: Float = 0.5f,
    val cy: Float = 0.5f,
    val scale: Float = 0.3f,
    val rotation: Float = 0f,
    val color: Int = 0xFFFFB300.toInt(),
    val filled: Boolean = true,
    val strokeWidth: Float = 0.012f,
    override val visible: Boolean = true,
    override val opacity: Float = 1f
) : Layer()

data class BrushStroke(
    val points: FloatArray,
    val color: Int,
    val width: Float,
    val erase: Boolean = false
)

data class DrawLayer(
    override val id: String = UUID.randomUUID().toString(),
    val strokes: List<BrushStroke> = emptyList(),
    override val visible: Boolean = true,
    override val opacity: Float = 1f
) : Layer()

/** Full undoable state of the edit (bitmap referenced, never mutated in place). */
data class Snapshot(
    val bitmap: Bitmap?,
    val straighten: Float,
    val crop: RectF,
    val adjust: Adjust,
    val filter: FilterKind,
    val filterIntensity: Float,
    val layers: List<Layer>
)

object ModelJson {

    fun encode(
        straighten: Float,
        crop: RectF,
        adjust: Adjust,
        filter: FilterKind,
        filterIntensity: Float,
        layers: List<Layer>
    ): JSONObject {
        val o = JSONObject()
        o.put("v", 1)
        o.put("straighten", straighten.toDouble())
        o.put("crop", JSONArray(listOf(crop.left, crop.top, crop.right, crop.bottom).map { it.toDouble() }))
        o.put("adjust", JSONObject().apply {
            put("brightness", adjust.brightness.toDouble())
            put("contrast", adjust.contrast.toDouble())
            put("saturation", adjust.saturation.toDouble())
            put("exposure", adjust.exposure.toDouble())
            put("warmth", adjust.warmth.toDouble())
            put("sharpness", adjust.sharpness.toDouble())
            put("vignette", adjust.vignette.toDouble())
            put("blur", adjust.blur.toDouble())
        })
        o.put("filter", filter.name)
        o.put("filterIntensity", filterIntensity.toDouble())
        val arr = JSONArray()
        layers.forEach { l -> arr.put(encodeLayer(l)) }
        o.put("layers", arr)
        return o
    }

    private fun encodeLayer(l: Layer): JSONObject {
        val o = JSONObject()
        when (l) {
            is TextLayer -> {
                o.put("t", "text"); o.put("id", l.id); o.put("text", l.text)
                o.put("cx", l.cx.toDouble()); o.put("cy", l.cy.toDouble()); o.put("size", l.size.toDouble())
                o.put("color", l.color); o.put("align", l.align.name); o.put("rotation", l.rotation.toDouble())
                o.put("font", l.font.name); o.put("bold", l.bold); o.put("italic", l.italic)
                o.put("shadow", l.shadow); o.put("background", l.background)
                o.put("visible", l.visible); o.put("opacity", l.opacity.toDouble())
            }
            is StickerLayer -> {
                o.put("t", "sticker"); o.put("id", l.id); o.put("emoji", l.emoji)
                o.put("cx", l.cx.toDouble()); o.put("cy", l.cy.toDouble()); o.put("scale", l.scale.toDouble())
                o.put("rotation", l.rotation.toDouble())
                o.put("visible", l.visible); o.put("opacity", l.opacity.toDouble())
            }
            is ShapeLayer -> {
                o.put("t", "shape"); o.put("id", l.id); o.put("kind", l.kind.name)
                o.put("cx", l.cx.toDouble()); o.put("cy", l.cy.toDouble()); o.put("scale", l.scale.toDouble())
                o.put("rotation", l.rotation.toDouble()); o.put("color", l.color)
                o.put("filled", l.filled); o.put("strokeWidth", l.strokeWidth.toDouble())
                o.put("visible", l.visible); o.put("opacity", l.opacity.toDouble())
            }
            is DrawLayer -> {
                o.put("t", "draw"); o.put("id", l.id)
                o.put("visible", l.visible); o.put("opacity", l.opacity.toDouble())
                val strokes = JSONArray()
                l.strokes.forEach { s ->
                    val so = JSONObject()
                    so.put("c", s.color); so.put("w", s.width.toDouble()); so.put("e", s.erase)
                    val pts = JSONArray()
                    s.points.forEach { p -> pts.put(p.toDouble()) }
                    so.put("p", pts)
                    strokes.put(so)
                }
                o.put("strokes", strokes)
            }
        }
        return o
    }

    fun decodeLayers(o: JSONObject): List<Layer> {
        val arr = o.optJSONArray("layers") ?: return emptyList()
        val out = ArrayList<Layer>()
        for (i in 0 until arr.length()) {
            val l = arr.optJSONObject(i) ?: continue
            when (l.optString("t")) {
                "text" -> out.add(
                    TextLayer(
                        id = l.optString("id", UUID.randomUUID().toString()),
                        text = l.optString("text"),
                        cx = l.optDouble("cx", 0.5).toFloat(),
                        cy = l.optDouble("cy", 0.5).toFloat(),
                        size = l.optDouble("size", 0.09).toFloat(),
                        color = l.optInt("color", 0xFFFFFFFF.toInt()),
                        align = runCatching { AlignKind.valueOf(l.optString("align", "CENTER")) }.getOrDefault(AlignKind.CENTER),
                        rotation = l.optDouble("rotation", 0.0).toFloat(),
                        font = runCatching { FontKind.valueOf(l.optString("font", "SERIF")) }.getOrDefault(FontKind.SERIF),
                        bold = l.optBoolean("bold", false),
                        italic = l.optBoolean("italic", false),
                        shadow = l.optBoolean("shadow", true),
                        background = l.optBoolean("background", false),
                        visible = l.optBoolean("visible", true),
                        opacity = l.optDouble("opacity", 1.0).toFloat()
                    )
                )
                "sticker" -> out.add(
                    StickerLayer(
                        id = l.optString("id", UUID.randomUUID().toString()),
                        emoji = l.optString("emoji", "😀"),
                        cx = l.optDouble("cx", 0.5).toFloat(),
                        cy = l.optDouble("cy", 0.5).toFloat(),
                        scale = l.optDouble("scale", 0.22).toFloat(),
                        rotation = l.optDouble("rotation", 0.0).toFloat(),
                        visible = l.optBoolean("visible", true),
                        opacity = l.optDouble("opacity", 1.0).toFloat()
                    )
                )
                "shape" -> out.add(
                    ShapeLayer(
                        id = l.optString("id", UUID.randomUUID().toString()),
                        kind = runCatching { ShapeKind.valueOf(l.optString("kind", "RECT")) }.getOrDefault(ShapeKind.RECT),
                        cx = l.optDouble("cx", 0.5).toFloat(),
                        cy = l.optDouble("cy", 0.5).toFloat(),
                        scale = l.optDouble("scale", 0.3).toFloat(),
                        rotation = l.optDouble("rotation", 0.0).toFloat(),
                        color = l.optInt("color", 0xFFFFB300.toInt()),
                        filled = l.optBoolean("filled", true),
                        strokeWidth = l.optDouble("strokeWidth", 0.012).toFloat(),
                        visible = l.optBoolean("visible", true),
                        opacity = l.optDouble("opacity", 1.0).toFloat()
                    )
                )
                "draw" -> {
                    val strokes = ArrayList<BrushStroke>()
                    val sa = l.optJSONArray("strokes")
                    if (sa != null) for (j in 0 until sa.length()) {
                        val so = sa.optJSONObject(j) ?: continue
                        val pa = so.optJSONArray("p") ?: continue
                        val pts = FloatArray(pa.length()) { k -> pa.optDouble(k, 0.0).toFloat() }
                        strokes.add(
                            BrushStroke(
                                pts,
                                so.optInt("c", 0xFFFF0000.toInt()),
                                so.optDouble("w", 0.02).toFloat(),
                                so.optBoolean("e", false)
                            )
                        )
                    }
                    out.add(
                        DrawLayer(
                            id = l.optString("id", UUID.randomUUID().toString()),
                            strokes = strokes,
                            visible = l.optBoolean("visible", true),
                            opacity = l.optDouble("opacity", 1.0).toFloat()
                        )
                    )
                }
            }
        }
        return out
    }

    fun decodeAdjust(o: JSONObject): Adjust {
        val a = o.optJSONObject("adjust") ?: return Adjust()
        return Adjust(
            brightness = a.optDouble("brightness", 0.0).toFloat(),
            contrast = a.optDouble("contrast", 0.0).toFloat(),
            saturation = a.optDouble("saturation", 0.0).toFloat(),
            exposure = a.optDouble("exposure", 0.0).toFloat(),
            warmth = a.optDouble("warmth", 0.0).toFloat(),
            sharpness = a.optDouble("sharpness", 0.0).toFloat(),
            vignette = a.optDouble("vignette", 0.0).toFloat(),
            blur = a.optDouble("blur", 0.0).toFloat()
        )
    }

    fun decodeCrop(o: JSONObject): RectF {
        val a = o.optJSONArray("crop") ?: return RectF(0f, 0f, 1f, 1f)
        if (a.length() < 4) return RectF(0f, 0f, 1f, 1f)
        return RectF(
            a.optDouble(0, 0.0).toFloat(), a.optDouble(1, 0.0).toFloat(),
            a.optDouble(2, 1.0).toFloat(), a.optDouble(3, 1.0).toFloat()
        )
    }

    fun decodeFilter(o: JSONObject): FilterKind =
        runCatching { FilterKind.valueOf(o.optString("filter", "NONE")) }.getOrDefault(FilterKind.NONE)
}
