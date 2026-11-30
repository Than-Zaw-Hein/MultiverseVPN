package com.multiversevpn.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Decorative globe on the connection card. All geometry scales with the view. */
internal class GlobeArt(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val disk = Path()
    private val oval = RectF()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val size = width.coerceAtMost(height).toFloat()
        if (size == 0f) return
        canvas.save()
        canvas.translate(width - size * .49f, size * .48f)
        canvas.scale(size / 140f, size / 140f)
        canvas.rotate(-22f)
        paint.style = Paint.Style.FILL
        paint.color = 0xff224a50.toInt()
        canvas.drawCircle(0f, 0f, 52f, paint)
        disk.reset()
        disk.addCircle(0f, 0f, 52f, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(disk)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .8f
        paint.color = 0xff44787a.toInt()
        for (w in intArrayOf(14, 33, 46, 52)) {
            oval.set(-w.toFloat(), -52f, w.toFloat(), 52f)
            canvas.drawOval(oval, paint)
        }
        var y = -48
        while (y < 60) {
            oval.set(-56f, (y - 10).toFloat(), 56f, (y + 10).toFloat())
            canvas.drawArc(oval, 0f, 180f, false, paint)
            y += 16
        }
        canvas.restore()
        paint.color = 0xff6b9896.toInt()
        canvas.drawCircle(0f, 0f, 52f, paint)
        paint.color = 0xffa5d3bf.toInt()
        oval.set(-67f, -19f, 67f, 19f)
        canvas.drawArc(oval, -35f, 243f, false, paint)
        paint.style = Paint.Style.FILL
        paint.color = 0xffc5f2a7.toInt()
        canvas.drawCircle(32f, 16.6f, 2.6f, paint)
        canvas.restore()
    }
}
