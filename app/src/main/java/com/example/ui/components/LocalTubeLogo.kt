package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalStyleConfig
import com.example.ui.theme.SpaceGroteskFontFamily

/**
 * Original localTube emblem: a circular personal library ring paired with a sleek play triangle.
 * Supports 3 customizable logo variants.
 */
@Composable
fun LocalTubeMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    variant: String = LocalStyleConfig.current.logoVariant
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val strokeW = w * 0.11f
        val radius = (w - strokeW) / 2f

        val gradient = Brush.sweepGradient(
            colors = listOf(primary, secondary, tertiary, primary),
            center = Offset(cx, cy)
        )

        when (variant) {
            "pulse_disc" -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.28f), primary.copy(alpha = 0.04f)),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius
                )
                drawCircle(
                    brush = gradient,
                    radius = radius,
                    style = Stroke(width = strokeW * 0.9f)
                )
                drawCircle(
                    color = secondary.copy(alpha = 0.45f),
                    radius = radius * 0.72f,
                    style = Stroke(width = strokeW * 0.35f)
                )
            }
            "prism_play" -> {
                drawArc(
                    brush = gradient,
                    startAngle = -55f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                drawCircle(
                    color = primary,
                    radius = strokeW * 0.55f,
                    center = Offset(cx + radius * 0.85f, cy - radius * 0.42f)
                )
            }
            else -> {
                // Default "ring_play": double arc circular library + luminous play mark
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(primary, secondary),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    ),
                    startAngle = -140f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                drawArc(
                    color = tertiary.copy(alpha = 0.85f),
                    startAngle = 128f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokeW * 0.65f, cap = StrokeCap.Round)
                )
            }
        }

        // Sleek geometric play triangle
        val triSize = w * 0.36f
        val leftX = cx - triSize * 0.38f
        val rightX = cx + triSize * 0.64f
        val path = Path().apply {
            moveTo(leftX, cy - triSize * 0.52f)
            lineTo(rightX, cy)
            lineTo(leftX, cy + triSize * 0.52f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(Color.White, secondary),
                start = Offset(leftX, cy - triSize * 0.5f),
                end = Offset(rightX, cy + triSize * 0.5f)
            )
        )
    }
}

@Composable
fun LocalTubeWordmark(
    modifier: Modifier = Modifier,
    logoSize: Dp = 30.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val onBg = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        LocalTubeMark(size = logoSize)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = onBg.copy(alpha = 0.88f), fontWeight = FontWeight.Medium)) {
                    append("local")
                }
                withStyle(SpanStyle(color = primary, fontWeight = FontWeight.Bold)) {
                    append("Tube")
                }
            },
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 21.sp,
            letterSpacing = (-0.5).sp
        )
    }
}
