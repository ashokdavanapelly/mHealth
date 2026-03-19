package com.example.mhealth

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.graphics.PathParser
import kotlin.math.roundToInt

class WaterHeartView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#00887a") // Dark Teal
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#dff7f9") // Light Cyan for the background
    }

    private val heartPath = Path()
    private val wavePath = Path()

    private var progress = 0f
    private var progressAnimator: ValueAnimator? = null
    private var waveAnimator: ValueAnimator? = null
    private var waveOffset = 0f

    init {
        // Use software rendering to ensure complex clipping paths work correctly
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)

        waveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1500
            repeatMode = ValueAnimator.RESTART
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                waveOffset = it.animatedFraction
                invalidate()
            }
            start() // Let the wave animator run continuously
        }
    }

    fun setProgress(newProgress: Int) {
        val clampedProgress = newProgress.coerceIn(0, 100)
        val newProgressFloat = clampedProgress.toFloat()

        if (progress.roundToInt() == clampedProgress) return

        progressAnimator?.cancel()

        // Instantly snap to 100 to avoid the final "float"
        if (clampedProgress == 100) {
            progress = 100f
            invalidate()
            return
        }

        val isDraining = newProgressFloat < progress
        val animationDuration = if (isDraining) 300L else 200L

        progressAnimator = ValueAnimator.ofFloat(progress, newProgressFloat).apply {
            duration = animationDuration
            interpolator = LinearInterpolator() // Reverted to linear for a constant speed
            addUpdateListener { valueAnimator ->
                progress = valueAnimator.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        createHeartPath(w.toFloat(), h.toFloat())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 1. Save and clip to the heart's path.
        canvas.save()
        canvas.clipPath(heartPath)

        // 2. Draw the background color inside the heart.
        canvas.drawPath(heartPath, bgPaint)

        // 3. Draw the filling wave on top of the background.
        val heartBounds = RectF()
        heartPath.computeBounds(heartBounds, true)
        val waterLevel = heartBounds.top + heartBounds.height() * (1f - progress / 100f)

        val roundedProgress = progress.roundToInt()
        if (roundedProgress == 0 || roundedProgress == 100) {
            // When full or empty, draw a simple rectangle for a perfectly still surface.
            canvas.drawRect(heartBounds.left, waterLevel, heartBounds.right, heartBounds.bottom, wavePaint)
        } else {
            // When filling or draining, draw the animated wave.
            val waveLength = width * 1.5f
            val waveAmplitude = 10f

            wavePath.reset()
            wavePath.moveTo(-waveLength + waveOffset * waveLength, waterLevel)

            var i = -waveLength.toInt()
            while (i < width + waveLength) {
                wavePath.rQuadTo(waveLength / 4, -waveAmplitude, waveLength / 2, 0f)
                wavePath.rQuadTo(waveLength / 4, waveAmplitude, waveLength / 2, 0f)
                i += waveLength.toInt()
            }

            wavePath.lineTo(width.toFloat(), height.toFloat())
            wavePath.lineTo(0f, height.toFloat())
            wavePath.close()

            canvas.drawPath(wavePath, wavePaint)
        }

        // 4. Restore the canvas.
        canvas.restore()
    }

    private fun createHeartPath(viewWidth: Float, viewHeight: Float) {
        heartPath.reset()

        val pathData = "M12,21.35l-1.45,-1.32C5.4,15.36 2,12.28 2,8.5 2,5.42 4.42,3 7.5,3c1.74,0 3.41,0.81 4.5,2.09C13.09,3.81 14.76,3 16.5,3 19.58,3 22,5.42 22,8.5c0,3.78 -3.4,6.86 -8.55,11.54L12,21.35z"
        val originalPath = PathParser.createPathFromPathData(pathData) ?: return

        val srcBounds = RectF()
        originalPath.computeBounds(srcBounds, true)

        val desiredSize = Math.min(viewWidth, viewHeight) * 0.25f
        val aspectRatio = srcBounds.width() / srcBounds.height()
        val finalWidth = desiredSize * aspectRatio
        val finalHeight = desiredSize

        val xOffset = (viewWidth - finalWidth) / 2f
        val yOffset = (viewHeight - finalHeight) / 2f
        val destBounds = RectF(xOffset, yOffset, xOffset + finalWidth, yOffset + finalHeight)

        val matrix = Matrix()
        matrix.setRectToRect(srcBounds, destBounds, Matrix.ScaleToFit.CENTER)

        originalPath.transform(matrix, heartPath)
    }


    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        waveAnimator?.cancel()
        progressAnimator?.cancel()
    }
}
