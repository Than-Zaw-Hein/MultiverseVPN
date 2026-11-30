package com.multiversevpn.app

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform

@Composable
fun GlobeArtComposable(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val size = this.size.minDimension
        if (size <= 0f) return@Canvas

        withTransform({
            translate(left = this@Canvas.size.width - size * 0.49f, top = size * 0.48f)
            scale(scaleX = size / 140f, scaleY = size / 140f, pivot = Offset.Zero)
            rotate(degrees = -22f, pivot = Offset.Zero)
        }) {
            val bgPaint = Color(0xFF224A50)
            drawCircle(color = bgPaint, radius = 52f, center = Offset.Zero, style = Fill)

            val diskPath = Path().apply {
                addOval(Rect(center = Offset.Zero, radius = 52f))
            }

            clipPath(diskPath) {
                val strokeColor = Color(0xFF44787A)
                for (w in intArrayOf(14, 33, 46, 52)) {
                    val ovalRect = Rect(-w.toFloat(), -52f, w.toFloat(), 52f)
                    drawOval(color = strokeColor, topLeft = ovalRect.topLeft, size = ovalRect.size, style = Stroke(width = 0.8f))
                }
                var y = -48
                while (y < 60) {
                    val arcRect = Rect(-56f, (y - 10).toFloat(), 56f, (y + 10).toFloat())
                    drawArc(
                        color = strokeColor,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = arcRect.topLeft,
                        size = arcRect.size,
                        style = Stroke(width = 0.8f)
                    )
                    y += 16
                }
            }

            val midColor = Color(0xFF6B9896)
            drawCircle(color = midColor, radius = 52f, center = Offset.Zero, style = Stroke(width = 0.8f))

            val lightColor = Color(0xFFA5D3BF)
            val arcRect2 = Rect(-67f, -19f, 67f, 19f)
            drawArc(
                color = lightColor,
                startAngle = -35f,
                sweepAngle = 243f,
                useCenter = false,
                topLeft = arcRect2.topLeft,
                size = arcRect2.size,
                style = Stroke(width = 0.8f)
            )

            val highlightColor = Color(0xFFC5F2A7)
            drawCircle(color = highlightColor, radius = 2.6f, center = Offset(32f, 16.6f), style = Fill)
        }
    }
}
