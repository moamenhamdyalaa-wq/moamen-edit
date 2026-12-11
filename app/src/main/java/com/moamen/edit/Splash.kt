package com.moamen.edit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha

/** The Moamen Edit mark, drawn on the 108 grid so it matches the icon exactly. */
fun markPath(k: Float): Path = Path().apply {
    moveTo(30f * k, 77f * k)
    lineTo(30f * k, 33f * k)
    lineTo(51f * k, 58f * k)
    lineTo(72f * k, 33f * k)
    lineTo(72f * k, 77f * k)
}

fun sparklePath(k: Float): Path {
    val cx = 79f * k
    val cy = 26f * k
    val r = 4.8f * k
    val w = r * 0.20f
    return Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + w, cy - w)
        lineTo(cx + r, cy)
        lineTo(cx + w, cy + w)
        lineTo(cx, cy + r)
        lineTo(cx - w, cy + w)
        lineTo(cx - r, cy)
        lineTo(cx - w, cy - w)
        close()
    }
}

/**
 * Animated brand splash: the M draws itself stroke by stroke, the sparkle pops,
 * then the name settles underneath, then the whole thing fades out.
 */
@Composable
fun SplashScreen(hold: Boolean = false, onDone: () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        // Animation drives the visuals; a plain timer guarantees we hand over even
        // if the frame clock stalls (seen on software-rendered emulators).
        launch { p.animateTo(1f, tween(durationMillis = 1250, easing = LinearEasing)) }
        delay(1700)
        if (!hold) onDone()
    }
    val v = p.value
    val drawT = (v / 0.5f).coerceIn(0f, 1f)
    val sparkT = ((v - 0.40f) / 0.22f).coerceIn(0f, 1f)
    val nameT = ((v - 0.48f) / 0.30f).coerceIn(0f, 1f)
    val fadeOut = ((v - 0.88f) / 0.12f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF2A1A5E), Color(0xFF140A2E)),
                    center = Offset(0.5f, 0.42f),
                    radius = 1400f
                )
            )
            .alpha(if (hold) 1f else 1f - fadeOut),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Canvas(modifier = Modifier.size(190.dp)) {
                val k = size.minDimension / 108f
                val full = markPath(k)
                val pm = PathMeasure()
                pm.setPath(full, false)
                val dst = Path()
                pm.getSegment(0f, pm.length * drawT, dst, true)
                drawPath(
                    dst,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFFE3A8), Color(0xFFEF9F1C)),
                        start = Offset(0f, 0f),
                        end = Offset(0f, size.height)
                    ),
                    style = Stroke(width = 8.2f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                if (sparkT > 0f) {
                    val s = sparkT
                    val sc = 0.6f + 0.4f * s
                    drawPath(
                        sparklePath(k),
                        color = Color.White.copy(alpha = s),
                        style = Stroke(width = 0.01f * k, cap = StrokeCap.Round)
                    )
                    drawPath(sparklePath(k * sc), color = Color.White.copy(alpha = s))
                }
            }
            Box(Modifier.height(18.dp))
            Text(
                text = "Moamen Edit",
                color = Color(0xFFF3EFFF),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .alpha(nameT)
                    .graphicsLayer { translationY = (1f - nameT) * 26f }
            )
            Box(Modifier.height(6.dp))
            Text(
                text = "محرر الصور",
                color = Color(0xFFA79FC4),
                fontSize = 14.sp,
                modifier = Modifier.alpha(nameT * 0.9f)
            )
        }
    }
}
