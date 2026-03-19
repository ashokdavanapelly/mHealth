package com.example.mhealth

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import java.util.LinkedList

class HeartWaveView(context: Context, attrs: AttributeSet) : View(context, attrs) {

    private val paint = Paint().apply {
        color = 0xFF00897B.toInt() // Teal Color
        strokeWidth = 5f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val path = Path()
    private val dataPoints = LinkedList<Float>()
    private val maxDataPoints = 100 // How many points to show on screen

    private var minVal = Float.MAX_VALUE
    private var maxVal = Float.MIN_VALUE

    fun addPoint(newValue: Float) {
        dataPoints.add(newValue)

        if (dataPoints.size > maxDataPoints) {
            dataPoints.removeFirst()
        }

        minVal = dataPoints.minOrNull() ?: 0f
        maxVal = dataPoints.maxOrNull() ?: 0f

        invalidate()
    }

    fun clear() {
        dataPoints.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (dataPoints.size < 2) return

        path.reset()
        
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        
        val xStep = viewWidth / (maxDataPoints - 1)
        val range = maxVal - minVal
        val scaleY = if (range == 0f) 1f else (viewHeight * 0.8f) / range

        for (i in dataPoints.indices) {
            val x = i * xStep
            val normalizedY = (dataPoints[i] - minVal) * scaleY
            val y = viewHeight - (normalizedY + (viewHeight * 0.1f))

            if (i == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }

        canvas.drawPath(path, paint)
    }
}