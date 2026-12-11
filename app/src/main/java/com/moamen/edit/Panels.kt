package com.moamen.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val palette = listOf(
    0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFFC65C.toInt(), 0xFFEF9F1C.toInt(),
    0xFFFF3B30.toInt(), 0xFF7C5CFF.toInt(), 0xFF34C759.toInt(), 0xFF0A84FF.toInt(),
    0xFFFF2D55.toInt(), 0xFF00C7BE.toInt(), 0xFFAF52DE.toInt(), 0xFFFF9500.toInt()
)

val emojis = listOf(
    "😀", "😍", "😎", "🤩", "🥳", "😅", "🙌", "👍", "🔥", "✨",
    "⭐", "💫", "❤️", "💜", "💛", "🎉", "🎈", "🎁", "🏆", "👑",
    "🌸", "🌹", "🌿", "🍀", "☀️", "🌙", "⚡", "🌈", "☕", "🍕",
    "📸", "🎨", "🎵", "💬", "✅", "❌", "➡️", "⬅️", "💯", "🚀"
)

@Composable
fun PanelShell(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .background(Surface2)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(title, color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        content()
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onStart: () -> Unit,
    format: (Float) -> String = { ((it - range.start) / (range.endInclusive - range.start) * 100).roundToInt().toString() },
    onChange: (Float) -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TextMuted, fontSize = 12.sp)
            Text(format(value), color = TextMain, fontSize = 12.sp)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = {
                if (!dragging) {
                    dragging = true
                    onStart()
                }
                onChange(it)
            },
            onValueChangeFinished = { dragging = false },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Gold,
                activeTrackColor = Gold,
                inactiveTrackColor = Surface3
            ),
            modifier = Modifier.fillMaxWidth().height(30.dp)
        )
    }
}

@Composable
fun ChipRow(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) Gold else Surface3)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(label, color = if (on) Color(0xFF2A1A00) else TextMain, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun ColorRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        palette.forEach { c ->
            val on = c == selected
            Box(
                modifier = Modifier
                    .size(if (on) 34.dp else 30.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .border(if (on) 2.dp else 1.dp, if (on) Gold else Color(0x55FFFFFF), CircleShape)
                    .clickable { onSelect(c) }
            )
        }
    }
}

@Composable
fun SmallButton(label: String, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) Gold else Surface3,
            contentColor = if (primary) Color(0xFF2A1A00) else TextMain
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 13.sp, fontWeight = if (primary) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun PanelHost(state: EditorState) {
    when (state.tool) {
        Tool.CROP -> CropPanel(state)
        Tool.ADJUST -> AdjustPanel(state)
        Tool.FILTER -> FilterPanel(state)
        Tool.TEXT -> TextPanel(state)
        Tool.STICKER -> StickerPanel(state)
        Tool.SHAPE -> ShapePanel(state)
        Tool.DRAW -> DrawPanel(state)
        Tool.CUTOUT -> CutoutPanel(state)
        Tool.LAYERS -> LayersPanel(state)
        Tool.NONE -> {}
    }
}

@Composable
fun CropPanel(state: EditorState) {
    val aspects = listOf("حر", "1:1", "4:5", "9:16", "16:9")
    val values = listOf(null, 1f, 0.8f, 0.5625f, 1.7778f)
    val sel = values.indexOf(state.cropAspect)
    PanelShell("قص وتدوير") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("تدوير ↻") { state.rotate90(true) }
            SmallButton("تدوير ↺") { state.rotate90(false) }
            SmallButton("قلب أفقي") { state.flip(true) }
            SmallButton("قلب رأسي") { state.flip(false) }
        }
        Spacer(Modifier.height(10.dp))
        ChipRow(aspects, if (sel < 0) 0 else sel) { i ->
            state.cropAspect = values[i]
            val asp = values[i]
            if (asp != null) {
                val c = state.crop
                val w = c.width()
                val hPx = (w * c.width() * 1f) / asp
                state.bump()
            }
            state.bump()
        }
        Spacer(Modifier.height(8.dp))
        SliderRow(
            label = "تعديل الميل",
            value = state.straighten,
            range = -15f..15f,
            onStart = { state.pushUndo() },
            onChange = {
                state.straighten = it
                state.bump()
            },
            format = { "${it.roundToInt()}°" }
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("إعادة ضبط") { state.resetCrop() }
        }
    }
}

@Composable
fun AdjustPanel(state: EditorState) {
    val a = state.adjust
    PanelShell("الضبط") {
        SliderRow("السطوع", a.brightness, -1f..1f, { state.pushUndo() }) {
            state.adjust = state.adjust.copy(brightness = it); state.bump()
        }
        SliderRow("التباين", a.contrast, -1f..1f, { state.pushUndo() }) {
            state.adjust = state.adjust.copy(contrast = it); state.bump()
        }
        SliderRow("التشبع", a.saturation, -1f..1f, { state.pushUndo() }) {
            state.adjust = state.adjust.copy(saturation = it); state.bump()
        }
        SliderRow("التعريض", a.exposure, -1f..1f, { state.pushUndo() }) {
            state.adjust = state.adjust.copy(exposure = it); state.bump()
        }
        SliderRow("الدفء", a.warmth, -1f..1f, { state.pushUndo() }) {
            state.adjust = state.adjust.copy(warmth = it); state.bump()
        }
        SliderRow("الحدّة", a.sharpness, 0f..1f, { state.pushUndo() }) {
            state.adjust = state.adjust.copy(sharpness = it); state.bump()
        }
        SliderRow("الضبابية", a.blur, 0f..1f, { state.pushUndo() }) {
            state.adjust = state.adjust.copy(blur = it); state.bump()
        }
        SliderRow("التظليل (فينييت)", a.vignette, 0f..1f, { state.pushUndo() }) {
            state.adjust = state.adjust.copy(vignette = it); state.bump()
        }
        Spacer(Modifier.height(6.dp))
        SmallButton("إعادة ضبط الكل") {
            state.mutate { state.adjust = Adjust() }
        }
    }
}

@Composable
fun FilterPanel(state: EditorState) {
    val kinds = FilterKind.values().toList()
    val sel = kinds.indexOf(state.filter)
    PanelShell("فلاتر") {
        ChipRow(kinds.map { it.label }, if (sel < 0) 0 else sel) { i ->
            state.mutate { state.filter = kinds[i] }
        }
        Spacer(Modifier.height(10.dp))
        SliderRow(
            label = "قوة الفلتر",
            value = state.filterIntensity,
            range = 0f..1f,
            onStart = { state.pushUndo() },
            onChange = { state.filterIntensity = it; state.bump() }
        )
    }
}

@Composable
fun TextPanel(state: EditorState) {
    val sel = state.selected as? TextLayer
    val fonts = FontKind.values().toList()
    PanelShell("نص") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("أضف نص", primary = true) {
                state.addLayer(
                    TextLayer(
                        text = "اكتب هنا",
                        cy = 0.5f,
                        size = 0.09f,
                        color = state.textColor,
                        font = FontKind.SERIF
                    )
                )
            }
            if (sel != null) {
                SmallButton("حذف") { state.removeLayer(sel.id) }
                SmallButton("فوق") { state.moveLayer(sel.id, true) }
                SmallButton("تحت") { state.moveLayer(sel.id, false) }
            }
        }
        if (sel == null) {
            Spacer(Modifier.height(8.dp))
            Text("اختار نص من الصورة أو أضف واحد جديد", color = TextMuted, fontSize = 12.sp)
            return@PanelShell
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Surface3)
                .padding(10.dp)
        ) {
            BasicTextField(
                value = sel.text,
                onValueChange = { v -> state.updateLayer(sel.id) { (it as TextLayer).copy(text = v) } },
                textStyle = TextStyle(color = TextMain, fontSize = 15.sp),
                cursorBrush = SolidColor(Gold),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(10.dp))
        ChipRow(fonts.map { it.label }, fonts.indexOf(sel.font)) { i ->
            state.updateLayer(sel.id) { (it as TextLayer).copy(font = fonts[i]) }
        }
        Spacer(Modifier.height(8.dp))
        ChipRow(AlignKind.values().map { it.label }, AlignKind.values().indexOf(sel.align)) { i ->
            state.updateLayer(sel.id) { (it as TextLayer).copy(align = AlignKind.values()[i]) }
        }
        Spacer(Modifier.height(10.dp))
        ColorRow(sel.color) { c ->
            state.textColor = c
            state.updateLayer(sel.id) { (it as TextLayer).copy(color = c) }
        }
        Spacer(Modifier.height(10.dp))
        SliderRow("الحجم", sel.size, 0.02f..0.3f, { state.pushUndo() }) {
            state.updateLayer(sel.id) { l -> (l as TextLayer).copy(size = it) }
        }
        SliderRow("الدوران", sel.rotation, -180f..180f, { state.pushUndo() }) {
            state.updateLayer(sel.id) { l -> (l as TextLayer).copy(rotation = it) }
        }
        SliderRow("الشفافية", sel.opacity, 0.1f..1f, { state.pushUndo() }) {
            state.updateLayer(sel.id) { l -> (l as TextLayer).copy(opacity = it) }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton(if (sel.bold) "عريض ✓" else "عريض") {
                state.updateLayer(sel.id) { (it as TextLayer).copy(bold = !sel.bold) }
            }
            SmallButton(if (sel.italic) "مائل ✓" else "مائل") {
                state.updateLayer(sel.id) { (it as TextLayer).copy(italic = !sel.italic) }
            }
            SmallButton(if (sel.shadow) "ظل ✓" else "ظل") {
                state.updateLayer(sel.id) { (it as TextLayer).copy(shadow = !sel.shadow) }
            }
            SmallButton(if (sel.background) "خلفية ✓" else "خلفية") {
                state.updateLayer(sel.id) { (it as TextLayer).copy(background = !sel.background) }
            }
        }
    }
}

@Composable
fun StickerPanel(state: EditorState) {
    val sel = state.selected as? StickerLayer
    PanelShell("ستيكرز") {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            emojis.forEach { e ->
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Surface3)
                        .clickable {
                            state.addLayer(StickerLayer(emoji = e, scale = 0.2f))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(e, fontSize = 20.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (sel == null) {
            Text("دوس على ستيكر يضاف على الصورة، وبعدها اسحبه بإصبعك.", color = TextMuted, fontSize = 12.sp)
        } else {
            SliderRow("الحجم", sel.scale, 0.05f..0.9f, { state.pushUndo() }) {
                state.updateLayer(sel.id) { l -> (l as StickerLayer).copy(scale = it) }
            }
            SliderRow("الدوران", sel.rotation, -180f..180f, { state.pushUndo() }) {
                state.updateLayer(sel.id) { l -> (l as StickerLayer).copy(rotation = it) }
            }
            SliderRow("الشفافية", sel.opacity, 0.1f..1f, { state.pushUndo() }) {
                state.updateLayer(sel.id) { l -> (l as StickerLayer).copy(opacity = it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton("حذف") { state.removeLayer(sel.id) }
                SmallButton("فوق") { state.moveLayer(sel.id, true) }
                SmallButton("تحت") { state.moveLayer(sel.id, false) }
            }
        }
    }
}

@Composable
fun ShapePanel(state: EditorState) {
    val sel = state.selected as? ShapeLayer
    val kinds = ShapeKind.values().toList()
    PanelShell("أشكال") {
        ChipRow(kinds.map { it.label }, if (sel == null) 0 else kinds.indexOf(sel.kind)) { i ->
            if (sel == null) {
                state.addLayer(ShapeLayer(kind = kinds[i], color = state.shapeColor))
            } else {
                state.updateLayer(sel.id) { (it as ShapeLayer).copy(kind = kinds[i]) }
            }
        }
        Spacer(Modifier.height(10.dp))
        ColorRow(if (sel == null) state.shapeColor else sel.color) { c ->
            state.shapeColor = c
            if (sel != null) state.updateLayer(sel.id) { (it as ShapeLayer).copy(color = c) }
        }
        Spacer(Modifier.height(10.dp))
        if (sel == null) {
            Text("اختار شكل يضاف على الصورة.", color = TextMuted, fontSize = 12.sp)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton(if (sel.filled) "ممتلي ✓" else "ممتلي") {
                    state.updateLayer(sel.id) { (it as ShapeLayer).copy(filled = !sel.filled) }
                }
                SmallButton("حذف") { state.removeLayer(sel.id) }
                SmallButton("فوق") { state.moveLayer(sel.id, true) }
                SmallButton("تحت") { state.moveLayer(sel.id, false) }
            }
            Spacer(Modifier.height(6.dp))
            SliderRow("الحجم", sel.scale, 0.05f..1.2f, { state.pushUndo() }) {
                state.updateLayer(sel.id) { l -> (l as ShapeLayer).copy(scale = it) }
            }
            SliderRow("سُمك الحد", sel.strokeWidth, 0.002f..0.05f, { state.pushUndo() }) {
                state.updateLayer(sel.id) { l -> (l as ShapeLayer).copy(strokeWidth = it) }
            }
            SliderRow("الدوران", sel.rotation, -180f..180f, { state.pushUndo() }) {
                state.updateLayer(sel.id) { l -> (l as ShapeLayer).copy(rotation = it) }
            }
        }
    }
}

@Composable
fun DrawPanel(state: EditorState) {
    PanelShell("رسم") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton(if (state.erasing) "ممحاة ✓" else "ممحاة") { state.erasing = !state.erasing }
            SmallButton("تراجع خطوة") { state.undoStroke() }
            SmallButton("امسح الكل") {
                state.layers.filterIsInstance<DrawLayer>().forEach { state.removeLayer(it.id) }
            }
        }
        Spacer(Modifier.height(10.dp))
        ColorRow(state.drawColor) { state.drawColor = it }
        Spacer(Modifier.height(10.dp))
        SliderRow("سُمك القلم", state.drawWidth, 0.003f..0.06f, { }) {
            state.drawWidth = it
        }
        Text(
            if (state.erasing) "الممحاة بتشيل الرسم بس، مش الصورة." else "ارسم بإصبعك على الصورة.",
            color = TextMuted,
            fontSize = 11.sp
        )
    }
}

@Composable
fun CutoutPanel(state: EditorState) {
    val scope = rememberCoroutineScope()
    PanelShell("إزالة الخلفية") {
        Text(
            "بتشتغل على تليفونك من غير إنترنت ولا حساب. بتحدد الجسم الأساسي في الصورة وتشيل اللي وراه.",
            color = TextMuted,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton(if (state.cutout) "اتشالت ✓" else "شيل الخلفية", primary = true, enabled = state.busy == null) {
                scope.launch { state.removeBackground() }
            }
            SmallButton("رجّع الخلفية", enabled = state.cutout) { state.restoreBackground() }
        }
        if (state.cutout) {
            Spacer(Modifier.height(8.dp))
            Text("الخلفية اتشالت. تقدر تضيف خلفية لون من لوحة فاضية أو تحفظ الصورة بخلفية شفافة.", color = TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
fun LayersPanel(state: EditorState) {
    PanelShell("الطبقات") {
        if (state.layers.isEmpty()) {
            Text("مفيش طبقات لسه. ضيف نص أو ستيكر أو شكل.", color = TextMuted, fontSize = 12.sp)
        } else {
            state.layers.asReversed().forEach { l ->
                val label = when (l) {
                    is TextLayer -> "نص: " + l.text.take(18)
                    is StickerLayer -> "ستيكر " + l.emoji
                    is ShapeLayer -> "شكل: " + l.kind.label
                    is DrawLayer -> "رسم (" + l.strokes.size + " خطوة)"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (l.id == state.selectedId) Surface3 else Color.Transparent)
                        .clickable { state.selectedId = l.id }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, color = TextMain, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (l.visible) Gold else Surface2)
                            .clickable {
                                when (l) {
                                    is TextLayer -> state.updateLayer(l.id) { (it as TextLayer).copy(visible = !l.visible) }
                                    is StickerLayer -> state.updateLayer(l.id) { (it as StickerLayer).copy(visible = !l.visible) }
                                    is ShapeLayer -> state.updateLayer(l.id) { (it as ShapeLayer).copy(visible = !l.visible) }
                                    is DrawLayer -> state.updateLayer(l.id) { (it as DrawLayer).copy(visible = !l.visible) }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (l.visible) "👁" else "—", fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Surface2)
                            .clickable { state.removeLayer(l.id) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", color = Danger, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
