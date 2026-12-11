package com.moamen.edit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
fun BrandTile(size: Int = 104) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.235f).dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF3B2278), Color(0xFF140A2E)),
                    start = Offset(0f, 0f),
                    end = Offset(size.toFloat(), size.toFloat())
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size((size * 0.74f).dp)) {
            val k = this.size.minDimension / 108f
            drawPath(
                markPath(k),
                brush = Brush.linearGradient(
                    listOf(Color(0xFFFFE3A8), Color(0xFFEF9F1C)),
                    start = Offset(0f, 0f),
                    end = Offset(0f, this.size.height)
                ),
                style = Stroke(width = 8.2f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(sparklePath(k), color = Color.White)
        }
    }
}

@Composable
fun HomeScreen(
    version: String,
    hasProject: Boolean,
    update: Updater.Info?,
    updateBusy: String?,
    onPick: () -> Unit,
    onCamera: () -> Unit,
    onBlank: () -> Unit,
    onBlankSize: (Int, Int, Int) -> Unit,
    onResume: () -> Unit,
    onUpdate: () -> Unit
) {
    var blankDialog by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(18.dp))
        BrandTile(104)
        Spacer(Modifier.height(18.dp))
        Text("Moamen Edit", color = TextMain, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "محرر صور كامل على جهازك",
            color = TextMuted,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(26.dp))

        if (update != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Surface2)
                    .padding(16.dp)
            ) {
                Text("تحديث جديد متاح v${update.version}", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (update.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(update.notes.take(160), color = TextMuted, fontSize = 12.sp, maxLines = 3)
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onUpdate,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF2A1A00))
                ) {
                    Text(if (updateBusy != null) updateBusy else "تحديث الآن", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        BigButton("اختار صورة من الجاليري", true, onPick)
        Spacer(Modifier.height(12.dp))
        BigButton("صوّر صورة جديدة", false, onCamera)
        Spacer(Modifier.height(12.dp))
        BigButton("لوحة فاضية", false) { blankDialog = true }
        if (hasProject) {
            Spacer(Modifier.height(12.dp))
            BigButton("استكمال المشروع اللي شغال عليه", false, onResume)
        }

        Spacer(Modifier.height(26.dp))
        Text(
            "كل حاجة بتشتغل على تليفونك. مفيش صور بتترفع لأي سيرفر، ومفيش حساب ولا اشتراك.",
            color = TextMuted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text("الإصدار $version", color = TextMuted.copy(alpha = 0.7f), fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
    }

    if (blankDialog) {
        BlankDialog(onDismiss = { blankDialog = false }, onCreate = { w, h, c ->
            blankDialog = false
            onBlankSize(w, h, c)
        })
    }
}

@Composable
fun BigButton(label: String, primary: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) Gold else Surface2,
            contentColor = if (primary) Color(0xFF2A1A00) else TextMain
        )
    ) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

data class CanvasPreset(val label: String, val w: Int, val h: Int)

val presets = listOf(
    CanvasPreset("مربع 1080", 1080, 1080),
    CanvasPreset("ستوري 1080×1920", 1080, 1920),
    CanvasPreset("بوست 1080×1350", 1080, 1350),
    CanvasPreset("عرضي 1920×1080", 1920, 1080),
    CanvasPreset("كبير 2048×2048", 2048, 2048)
)

@Composable
fun BlankDialog(onDismiss: () -> Unit, onCreate: (Int, Int, Int) -> Unit) {
    var sel by remember { mutableStateOf(0) }
    var dark by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Surface1)
                .padding(20.dp)
        ) {
            Text("لوحة فاضية", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            presets.forEachIndexed { i, p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (i == sel) Surface3 else Color.Transparent)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { sel = i }) {
                        Text(p.label, color = if (i == sel) Gold else TextMuted, fontSize = 15.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { dark = false },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!dark) Surface3 else Surface2,
                        contentColor = TextMain
                    )
                ) { Text("خلفية بيضا") }
                Button(
                    onClick = { dark = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (dark) Surface3 else Surface2,
                        contentColor = TextMain
                    )
                ) { Text("خلفية سودا") }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val p = presets[sel]
                    onCreate(p.w, p.h, if (dark) 0xFF101014.toInt() else 0xFFFFFFFF.toInt())
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF2A1A00))
            ) { Text("ابدأ", fontWeight = FontWeight.Bold) }
        }
    }
}
