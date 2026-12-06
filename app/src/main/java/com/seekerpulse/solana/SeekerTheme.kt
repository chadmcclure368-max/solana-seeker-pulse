package com.seekerpulse.solana

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object SeekerColors {
    val TitaniumBg = Color(0xFF090C10)
    val SurfaceCard = Color(0xFF121820)
    val SurfaceRaised = Color(0xFF19222D)
    val BorderHairline = Color(0xFF233040)
    val InkPrimary = Color(0xFFF2F6FA)
    val InkMuted = Color(0xFF8A99AC)
    val SeekerMint = Color(0xFF14F195)
    val SolanaIris = Color(0xFF9945FF)
    val Vermilion = Color(0xFFFF4D6D)
    val Amber = Color(0xFFF5B731)
}

private val SeekerDarkScheme = darkColorScheme(
    primary = SeekerColors.SeekerMint,
    secondary = SeekerColors.SolanaIris,
    background = SeekerColors.TitaniumBg,
    surface = SeekerColors.SurfaceCard,
    onPrimary = Color(0xFF06160E),
    onSecondary = Color.White,
    onBackground = SeekerColors.InkPrimary,
    onSurface = SeekerColors.InkPrimary,
)

@Composable
fun SeekerPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SeekerDarkScheme,
        content = content,
    )
}

@Composable
fun NativeSparkline(
    points: List<Double>,
    positive: Boolean,
    height: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val lineColor = if (positive) SeekerColors.SeekerMint else SeekerColors.Vermilion
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        if (points.size < 3) return@Canvas
        val step = (points.size / 44).coerceAtLeast(1)
        val sampled = points.filterIndexed { idx, _ -> idx % step == 0 || idx == points.lastIndex }
        val minV = sampled.minOrNull() ?: return@Canvas
        val maxV = sampled.maxOrNull() ?: return@Canvas
        val span = (maxV - minV).coerceAtLeast(maxV * 0.002).coerceAtLeast(1e-12)

        val padY = 4.dp.toPx()
        val plotH = (size.height - padY * 2).coerceAtLeast(1f)
        val linePath = Path()
        val fillPath = Path()

        sampled.forEachIndexed { i, v ->
            val x = (i.toFloat() / (sampled.size - 1).coerceAtLeast(1)) * size.width
            val y = padY + plotH - (((v - minV) / span).toFloat() * plotH)
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent),
                startY = 0f,
                endY = size.height,
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        // Subtle live endpoint dot
        val lastY = padY + plotH - (((sampled.last() - minV) / span).toFloat() * plotH)
        drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(size.width - 2.dp.toPx(), lastY))
    }
}
