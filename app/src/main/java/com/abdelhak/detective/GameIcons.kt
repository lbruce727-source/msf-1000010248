package com.abdelhak.detective

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun NoirNavIcon(type: String, tint: Color, size: Dp = 22.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (type) {
            "board" -> {
                drawRoundRect(tint, Offset(w * 0.12f, h * 0.16f), Size(w * 0.76f, h * 0.68f), CornerRadius(w * 0.1f, w * 0.1f), style = st)
                drawLine(Color(0xFFE03E4A), Offset(w * 0.3f, h * 0.36f), Offset(w * 0.7f, h * 0.62f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
                drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.3f, h * 0.36f))
                drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.7f, h * 0.62f))
                drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.68f, h * 0.32f))
            }
            "cases" -> {
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.28f)
                    lineTo(w * 0.42f, h * 0.28f)
                    lineTo(w * 0.50f, h * 0.38f)
                    lineTo(w * 0.88f, h * 0.38f)
                    lineTo(w * 0.88f, h * 0.80f)
                    lineTo(w * 0.12f, h * 0.80f)
                    close()
                }
                drawPath(p, tint, style = st)
                drawLine(tint, Offset(w * 0.24f, h * 0.56f), Offset(w * 0.72f, h * 0.56f), strokeWidth = sw * 0.75f, cap = StrokeCap.Round)
            }
            "lab" -> {
                drawLine(tint, Offset(w * 0.36f, h * 0.16f), Offset(w * 0.64f, h * 0.16f), strokeWidth = sw, cap = StrokeCap.Round)
                val p = Path().apply {
                    moveTo(w * 0.42f, h * 0.16f)
                    lineTo(w * 0.42f, h * 0.44f)
                    lineTo(w * 0.18f, h * 0.82f)
                    lineTo(w * 0.82f, h * 0.82f)
                    lineTo(w * 0.58f, h * 0.44f)
                    lineTo(w * 0.58f, h * 0.16f)
                }
                drawPath(p, tint, style = st)
                drawLine(Color(0xFF10D98D), Offset(w * 0.28f, h * 0.66f), Offset(w * 0.72f, h * 0.66f), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
            }
            "shop" -> {
                drawCircle(tint, radius = w * 0.28f, center = Offset(w * 0.5f, h * 0.52f), style = st)
                drawLine(tint, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.5f, h * 0.36f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.62f, h * 0.58f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.40f, h * 0.18f), Offset(w * 0.60f, h * 0.18f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            "profile" -> {
                // Detective fedora + shoulders
                drawLine(tint, Offset(w * 0.16f, h * 0.42f), Offset(w * 0.84f, h * 0.42f), strokeWidth = sw, cap = StrokeCap.Round)
                val hat = Path().apply {
                    moveTo(w * 0.28f, h * 0.42f)
                    lineTo(w * 0.36f, h * 0.18f)
                    lineTo(w * 0.64f, h * 0.18f)
                    lineTo(w * 0.72f, h * 0.42f)
                }
                drawPath(hat, tint, style = st)
                drawCircle(tint, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.58f), style = st)
                val sh = Path().apply {
                    moveTo(w * 0.20f, h * 0.88f)
                    quadraticTo(w * 0.5f, h * 0.68f, w * 0.80f, h * 0.88f)
                }
                drawPath(sh, tint, style = st)
            }
            "search" -> {
                drawCircle(tint, radius = w * 0.26f, center = Offset(w * 0.44f, h * 0.44f), style = st)
                drawLine(tint, Offset(w * 0.64f, h * 0.64f), Offset(w * 0.84f, h * 0.84f), strokeWidth = sw * 1.1f, cap = StrokeCap.Round)
            }
            "shield" -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.12f)
                    lineTo(w * 0.84f, h * 0.26f)
                    lineTo(w * 0.76f, h * 0.62f)
                    lineTo(w * 0.5f, h * 0.88f)
                    lineTo(w * 0.24f, h * 0.62f)
                    lineTo(w * 0.16f, h * 0.26f)
                    close()
                }
                drawPath(p, tint, style = st)
            }
            "phone" -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.18f)
                    lineTo(w * 0.42f, h * 0.22f)
                    lineTo(w * 0.40f, h * 0.38f)
                    lineTo(w * 0.33f, h * 0.44f)
                    cubicTo(w * 0.40f, h * 0.56f, w * 0.46f, h * 0.62f, w * 0.57f, h * 0.68f)
                    lineTo(w * 0.64f, h * 0.61f)
                    lineTo(w * 0.80f, h * 0.60f)
                    lineTo(w * 0.84f, h * 0.75f)
                    cubicTo(w * 0.82f, h * 0.84f, w * 0.70f, h * 0.86f, w * 0.60f, h * 0.82f)
                    cubicTo(w * 0.38f, h * 0.73f, w * 0.25f, h * 0.59f, w * 0.18f, h * 0.38f)
                    cubicTo(w * 0.15f, h * 0.28f, w * 0.18f, h * 0.19f, w * 0.28f, h * 0.18f)
                    close()
                }
                drawPath(p, tint, style = st)
            }
            else -> {
                drawCircle(tint, radius = w * 0.30f, center = Offset(w * 0.5f, h * 0.5f), style = st)
            }
        }
    }
}

@Composable
fun DeveloperLogoMark(size: Dp = 44.dp, gold: Color = Color(0xFFF5B942)) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.065f
        val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Outer brass shield
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.9f, h * 0.22f)
            lineTo(w * 0.82f, h * 0.68f)
            lineTo(w * 0.5f, h * 0.94f)
            lineTo(w * 0.18f, h * 0.68f)
            lineTo(w * 0.1f, h * 0.22f)
            close()
        }
        drawPath(shield, Color(0xFF1A140C))
        drawPath(shield, gold, style = st)
        // Stylized 'A' monogram
        val aPath = Path().apply {
            moveTo(w * 0.32f, h * 0.70f)
            lineTo(w * 0.5f, h * 0.24f)
            lineTo(w * 0.68f, h * 0.70f)
        }
        drawPath(aPath, gold, style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(Color(0xFFFF3B5C), Offset(w * 0.38f, h * 0.54f), Offset(w * 0.62f, h * 0.54f), strokeWidth = w * 0.065f, cap = StrokeCap.Round)
    }
}
