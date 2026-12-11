package com.moamen.edit

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

fun fitRect(container: IntSize, aspect: Float): Rect {
    if (container.width <= 0 || container.height <= 0 || aspect <= 0f) return Rect.Zero
    val cw = container.width.toFloat()
    val ch = container.height.toFloat()
    var w = cw
    var h = cw / aspect
    if (h > ch) {
        h = ch
        w = ch * aspect
    }
    val left = (cw - w) / 2f
    val top = (ch - h) / 2f
    return Rect(left, top, left + w, top + h)
}

fun layerCx(l: Layer): Float = when (l) {
    is TextLayer -> l.cx
    is StickerLayer -> l.cx
    is ShapeLayer -> l.cx
    is DrawLayer -> 0.5f
}

fun layerCy(l: Layer): Float = when (l) {
    is TextLayer -> l.cy
    is StickerLayer -> l.cy
    is ShapeLayer -> l.cy
    is DrawLayer -> 0.5f
}

fun moveLayerBy(l: Layer, dx: Float, dy: Float, zoom: Float, rot: Float): Layer = when (l) {
    is TextLayer -> l.copy(
        cx = (l.cx + dx).coerceIn(-0.2f, 1.2f),
        cy = (l.cy + dy).coerceIn(-0.2f, 1.2f),
        size = (l.size * zoom).coerceIn(0.012f, 0.6f),
        rotation = l.rotation + rot
    )
    is StickerLayer -> l.copy(
        cx = (l.cx + dx).coerceIn(-0.2f, 1.2f),
        cy = (l.cy + dy).coerceIn(-0.2f, 1.2f),
        scale = (l.scale * zoom).coerceIn(0.03f, 1.4f),
        rotation = l.rotation + rot
    )
    is ShapeLayer -> l.copy(
        cx = (l.cx + dx).coerceIn(-0.2f, 1.2f),
        cy = (l.cy + dy).coerceIn(-0.2f, 1.2f),
        scale = (l.scale * zoom).coerceIn(0.03f, 1.6f),
        rotation = l.rotation + rot
    )
    is DrawLayer -> l
}

fun hitTest(layers: List<Layer>, nx: Float, ny: Float): Layer? {
    for (l in layers.asReversed()) {
        if (!l.visible) continue
        val hw: Float
        val hh: Float
        when (l) {
            is TextLayer -> {
                hw = min(0.95f, max(0.14f, l.text.length * l.size * 0.30f)) / 2f
                hh = l.size * 0.8f
            }
            is StickerLayer -> {
                hw = l.scale * 0.5f
                hh = l.scale * 0.5f
            }
            is ShapeLayer -> {
                hw = l.scale * 0.5f
                hh = l.scale * 0.5f
            }
            is DrawLayer -> {
                hw = 0f
                hh = 0f
            }
        }
        if (hw <= 0f) continue
        val cx = layerCx(l)
        val cy = layerCy(l)
        if (nx >= cx - hw && nx <= cx + hw && ny >= cy - hh && ny <= cy + hh) return l
    }
    return null
}

@Composable
fun EditorScreen(
    state: EditorState,
    version: String,
    demo: String?,
    onBack: () -> Unit,
    onProjectChanged: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showExport by remember { mutableStateOf(demo == "export") }
    var exportBusy by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }

    LaunchedEffect(state.revision, state.compare) {
        val bmp = state.bitmap ?: return@LaunchedEffect
        if (state.compare) {
            state.preview = bmp
            return@LaunchedEffect
        }
        delay(35)
        val rendered = withContext(Dispatchers.Default) {
            runCatching {
                Engine.render(
                    bmp,
                    state.straighten,
                    state.crop,
                    state.adjust,
                    state.filter,
                    state.filterIntensity,
                    state.layers,
                    state.previewSize()
                )
            }.getOrNull()
        }
        if (rendered != null) state.preview = rendered
    }

    LaunchedEffect(state.revision) {
        delay(1400)
        state.saveProject()
        onProjectChanged()
    }

    val msg = state.message
    if (msg != null) {
        Dialog(onDismissRequest = { state.message = null }) {
            Column(
                modifier = Modifier
                    .background(Surface1, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Text(msg, color = TextMain, fontSize = 15.sp)
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { state.message = null },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF2A1A00))
                ) { Text("تمام") }
            }
        }
    }

    if (confirmExit) {
        Dialog(onDismissRequest = { confirmExit = false }) {
            Column(
                modifier = Modifier
                    .background(Surface1, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Text("تخرج من المحرر؟", color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("شغلك محفوظ كمسودة، تقدر ترجع له من الرئيسية.", color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            confirmExit = false
                            scope.launch {
                                state.saveProject()
                                onProjectChanged()
                                onBack()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF2A1A00))
                    ) { Text("اطلع") }
                    Button(
                        onClick = { confirmExit = false },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Surface2, contentColor = TextMain)
                    ) { Text("كمّل") }
                }
            }
        }
    }

    if (showExport) {
        ExportDialog(
            busy = exportBusy,
            onDismiss = { showExport = false },
            onSave = {
                scope.launch {
                    exportBusy = true
                    val bmp = state.exportFull()
                    exportBusy = false
                    if (bmp == null) {
                        Toast.makeText(ctx, "مش قادر أجهز الصورة", Toast.LENGTH_LONG).show()
                    } else {
                        val png = state.cutout
                        val uri = withContext(Dispatchers.IO) { Engine.saveToGallery(ctx, bmp, png = png) }
                        Toast.makeText(
                            ctx,
                            when {
                                uri == null -> "مش قادر أكتب في الجاليري"
                                png -> "اتحفظت PNG بخلفية شفافة"
                                else -> "اتحفظت في الجاليري"
                            },
                            Toast.LENGTH_LONG
                        ).show()
                        showExport = false
                    }
                }
            },
            onShare = {
                scope.launch {
                    exportBusy = true
                    val bmp = state.exportFull()
                    exportBusy = false
                    if (bmp != null) {
                        runCatching {
                            val png = state.cutout
                            val f = withContext(Dispatchers.IO) { Engine.saveToCache(ctx, bmp, png = png) }
                            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = if (png) "image/png" else "image/jpeg"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            ctx.startActivity(Intent.createChooser(intent, "مشاركة الصورة"))
                            showExport = false
                        }.onFailure {
                            Toast.makeText(ctx, "مش قادر أشارك الصورة", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(Bg)) {
        EditorTopBar(
            state = state,
            onBack = { confirmExit = true },
            onSave = { showExport = true }
        )
        CanvasArea(state, Modifier.weight(1f).fillMaxWidth())
        if (state.tool != Tool.NONE) {
            PanelHost(state)
        }
        ToolRow(state)
    }
}

@Composable
private fun EditorTopBar(state: EditorState, onBack: () -> Unit, onSave: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface1)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onBack) { Text("رجوع", color = TextMain, fontSize = 14.sp) }
        TextButton(onClick = { state.undo() }, enabled = state.canUndo) {
            Text("تراجع", color = if (state.canUndo) TextMain else TextMuted.copy(alpha = 0.4f), fontSize = 14.sp)
        }
        TextButton(onClick = { state.redo() }, enabled = state.canRedo) {
            Text("إعادة", color = if (state.canRedo) TextMain else TextMuted.copy(alpha = 0.4f), fontSize = 14.sp)
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            state.compare = true
                            tryAwaitRelease()
                            state.compare = false
                        }
                    )
                }
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(if (state.compare) "الأصل" else "قبل / بعد", color = Gold, fontSize = 13.sp)
        }
        Button(
            onClick = onSave,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF2A1A00)),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        ) { Text("حفظ", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
    }
}

@Composable
private fun CanvasArea(state: EditorState, modifier: Modifier) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val preview = state.preview
    val live = remember { mutableStateListOf<Float>() }
    val aspect = if (preview != null && preview.height > 0) preview.width.toFloat() / preview.height else 1f
    val rect = fitRect(boxSize, aspect)

    Box(
        modifier = modifier
            .background(Color(0xFF07060B))
            .onSizeChanged { boxSize = it }
    ) {
        if (preview == null) {
            Text(
                "جاري التجهيز…",
                color = TextMuted,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            Image(
                bitmap = preview.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(6.dp),
                contentScale = ContentScale.Fit
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(state.tool, rect) {
                    if (state.tool == Tool.DRAW) {
                        var drawing = false
                        detectDragGestures(
                            onDragStart = { off ->
                                drawing = rect.contains(off)
                                if (drawing) {
                                    live.clear()
                                    live.add(((off.x - rect.left) / rect.width).coerceIn(0f, 1f))
                                    live.add(((off.y - rect.top) / rect.height).coerceIn(0f, 1f))
                                }
                            },
                            onDrag = { change, _ ->
                                if (drawing) {
                                    change.consume()
                                    live.add(((change.position.x - rect.left) / rect.width).coerceIn(0f, 1f))
                                    live.add(((change.position.y - rect.top) / rect.height).coerceIn(0f, 1f))
                                }
                            },
                            onDragEnd = {
                                if (live.size >= 4) {
                                    state.addStroke(
                                        BrushStroke(live.toFloatArray(), state.drawColor, state.drawWidth, state.erasing)
                                    )
                                }
                                live.clear()
                                drawing = false
                            },
                            onDragCancel = {
                                live.clear()
                                drawing = false
                            }
                        )
                    } else {
                        detectTransformGestures { _, pan, zoom, rotation ->
                            val sel = state.selected ?: return@detectTransformGestures
                            if (sel is DrawLayer) return@detectTransformGestures
                            if (System.currentTimeMillis() - lastGesture > 700) state.pushUndo()
                            lastGesture = System.currentTimeMillis()
                            val dx = pan.x / max(1f, rect.width)
                            val dy = pan.y / max(1f, rect.height)
                            state.updateLayer(sel.id) { l -> moveLayerBy(l, dx, dy, zoom, rotation) }
                        }
                    }
                }
                .pointerInput(state.tool, rect) {
                    if (state.tool != Tool.DRAW && state.tool != Tool.CROP) {
                        detectTapGestures { off ->
                            if (!rect.contains(off)) return@detectTapGestures
                            val nx = (off.x - rect.left) / rect.width
                            val ny = (off.y - rect.top) / rect.height
                            val hit = hitTest(state.layers, nx, ny)
                            state.selectedId = hit?.id
                        }
                    }
                }
        )

        if (state.tool == Tool.DRAW && live.size >= 4) {
            Canvas(Modifier.fillMaxSize()) {
                val p = Path()
                p.moveTo(rect.left + live[0] * rect.width, rect.top + live[1] * rect.height)
                var i = 2
                while (i + 1 < live.size) {
                    p.lineTo(rect.left + live[i] * rect.width, rect.top + live[i + 1] * rect.height)
                    i += 2
                }
                drawPath(
                    p,
                    color = if (state.erasing) Color(0x66FFFFFF) else Color(state.drawColor),
                    style = Stroke(
                        width = max(2f, state.drawWidth * min(rect.width, rect.height)),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        if (state.tool == Tool.CROP && preview != null) {
            CropOverlay(state, rect)
        }

        val sel = state.selected
        if (sel != null && state.tool != Tool.CROP) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = rect.left + layerCx(sel) * rect.width
                val cy = rect.top + layerCy(sel) * rect.height
                val r = when (sel) {
                    is TextLayer -> max(rect.width * 0.12f, sel.size * min(rect.width, rect.height))
                    is StickerLayer -> sel.scale * min(rect.width, rect.height) * 0.6f
                    is ShapeLayer -> sel.scale * min(rect.width, rect.height) * 0.6f
                    is DrawLayer -> 0f
                }
                if (r > 0f) {
                    drawCircle(color = Gold.copy(alpha = 0.9f), radius = r, center = Offset(cx, cy), style = Stroke(width = 1.5f))
                }
            }
        }

        if (state.busy != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.busy ?: "", color = TextMain, fontSize = 15.sp)
                }
            }
        }
    }
}

private var lastGesture = 0L

@Composable
private fun CropOverlay(state: EditorState, rect: Rect) {
    var handle by remember { mutableStateOf(-1) }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(rect) {
                detectDragGestures(
                    onDragStart = { off ->
                        val c = state.crop
                        val x0 = rect.left + c.left * rect.width
                        val y0 = rect.top + c.top * rect.height
                        val x1 = rect.left + c.right * rect.width
                        val y1 = rect.top + c.bottom * rect.height
                        val pts = listOf(
                            Offset(x0, y0), Offset(x1, y0), Offset(x0, y1), Offset(x1, y1)
                        )
                        var best = -1
                        var bestD = 90f
                        pts.forEachIndexed { i, p ->
                            val d = (p - off).getDistance()
                            if (d < bestD) {
                                bestD = d
                                best = i
                            }
                        }
                        if (best < 0 && off.x in x0..x1 && off.y in y0..y1) best = 4
                        handle = best
                        if (best >= 0) state.pushUndo()
                    },
                    onDrag = { change, drag ->
                        change.consume()
                        if (handle < 0) return@detectDragGestures
                        val dx = drag.x / max(1f, rect.width)
                        val dy = drag.y / max(1f, rect.height)
                        val c = state.crop
                        var l = c.left
                        var t = c.top
                        var r = c.right
                        var b = c.bottom
                        when (handle) {
                            0 -> { l += dx; t += dy }
                            1 -> { r += dx; t += dy }
                            2 -> { l += dx; b += dy }
                            3 -> { r += dx; b += dy }
                            4 -> {
                                val w = r - l
                                val h = b - t
                                l = (l + dx).coerceIn(0f, 1f - w)
                                t = (t + dy).coerceIn(0f, 1f - h)
                                r = l + w
                                b = t + h
                            }
                        }
                        if (handle != 4) {
                            l = l.coerceIn(0f, 0.98f)
                            t = t.coerceIn(0f, 0.98f)
                            r = r.coerceIn(0.02f, 1f)
                            b = b.coerceIn(0.02f, 1f)
                            if (r - l < 0.06f) r = min(1f, l + 0.06f)
                            if (b - t < 0.06f) b = min(1f, t + 0.06f)
                            val asp = state.cropAspect
                            if (asp != null) {
                                val wantH = (r - l) * rect.width / asp / max(1f, rect.height)
                                if (handle == 0 || handle == 1) {
                                    t = b - wantH * 1f
                                    if (t < 0f) {
                                        t = 0f
                                        b = t + wantH
                                    }
                                } else {
                                    b = t + wantH
                                    if (b > 1f) {
                                        b = 1f
                                        t = b - wantH
                                    }
                                }
                            }
                        }
                        state.crop = android.graphics.RectF(l, t, r, b)
                        state.bump()
                    },
                    onDragEnd = { handle = -1 },
                    onDragCancel = { handle = -1 }
                )
            }
    ) {
        val c = state.crop
        val x0 = rect.left + c.left * rect.width
        val y0 = rect.top + c.top * rect.height
        val x1 = rect.left + c.right * rect.width
        val y1 = rect.top + c.bottom * rect.height
        val dim = Color(0xB3000000)
        drawRect(dim, topLeft = Offset(rect.left, rect.top), size = Size(rect.width, y0 - rect.top))
        drawRect(dim, topLeft = Offset(rect.left, y1), size = Size(rect.width, rect.bottom - y1))
        drawRect(dim, topLeft = Offset(rect.left, y0), size = Size(x0 - rect.left, y1 - y0))
        drawRect(dim, topLeft = Offset(x1, y0), size = Size(rect.right - x1, y1 - y0))
        drawRect(
            color = Color.White,
            topLeft = Offset(x0, y0),
            size = Size(x1 - x0, y1 - y0),
            style = Stroke(width = 2f)
        )
        for (i in 1..2) {
            val fx = x0 + (x1 - x0) * i / 3f
            val fy = y0 + (y1 - y0) * i / 3f
            drawLine(Color(0x55FFFFFF), Offset(fx, y0), Offset(fx, y1), strokeWidth = 1f)
            drawLine(Color(0x55FFFFFF), Offset(x0, fy), Offset(x1, fy), strokeWidth = 1f)
        }
        listOf(Offset(x0, y0), Offset(x1, y0), Offset(x0, y1), Offset(x1, y1)).forEach { p ->
            drawCircle(Color.White, radius = 9f, center = p)
            drawCircle(Gold, radius = 5f, center = p)
        }
    }
}

@Composable
private fun ToolRow(state: EditorState) {
    val tools = listOf(
        Tool.CROP to "قص",
        Tool.ADJUST to "ضبط",
        Tool.FILTER to "فلاتر",
        Tool.TEXT to "نص",
        Tool.STICKER to "ستيكر",
        Tool.SHAPE to "شكل",
        Tool.DRAW to "رسم",
        Tool.CUTOUT to "خلفية",
        Tool.LAYERS to "طبقات"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface1)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tools.forEach { (tool, label) ->
            val on = state.tool == tool
            Button(
                onClick = {
                    state.tool = if (on) Tool.NONE else tool
                    state.bump()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (on) Gold else Surface2,
                    contentColor = if (on) Color(0xFF2A1A00) else TextMain
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(label, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun ExportDialog(busy: Boolean, onDismiss: () -> Unit, onSave: () -> Unit, onShare: () -> Unit) {
    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Column(
            modifier = Modifier
                .background(Surface1, RoundedCornerShape(22.dp))
                .padding(20.dp)
        ) {
            Text("حفظ الصورة", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "هتتحفظ بأعلى دقة متاحة على تليفونك، وبتقدر تشاركها على طول.",
                color = TextMuted,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onSave,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF2A1A00))
            ) { Text(if (busy) "بيجهز…" else "حفظ في الجاليري", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onShare,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Surface2, contentColor = TextMain)
            ) { Text("مشاركة") }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { if (!busy) onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                Text("إغلاق", color = TextMuted)
            }
        }
    }
}
