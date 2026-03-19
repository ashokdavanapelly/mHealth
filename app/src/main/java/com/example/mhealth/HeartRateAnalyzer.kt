package com.example.mhealth

import android.annotation.SuppressLint
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import java.nio.ByteBuffer
import java.util.LinkedList
import kotlin.math.sqrt

interface HeartRateDataListener {
    fun onFrameAnalyzed(greenValue: Double, bpm: Int, spo2: Int)
}

data class PulsePoint(val timestamp: Long, val greenValue: Double)

class HeartRateAnalyzer(private val listener: HeartRateDataListener) : ImageAnalysis.Analyzer {

    // --- Finger Detection Constants ---
    private val minFingerRed = 100.0
    private val maxFingerVariance = 20000.0
    private val minRedGreenRatio = 1.5

    // --- Signal Processing ---
    private val greenSignalWindow = LinkedList<PulsePoint>()
    private val windowSize = 150 // Approx 5 seconds at 30fps
    
    // Moving Average Filter Size
    private val smoothingWindowSize = 10

    // Windows for SpO2 (Using Red and Green)
    private val redWindow = LinkedList<Double>()
    private val greenWindow = LinkedList<Double>()

    // --- Timing & BPM Results ---
    private var startTime: Long = 0
    private var lastPeakTime: Long = 0
    private val rrIntervals = LinkedList<Long>()
    private val maxRRIntervals = 10
    
    private var currentDisplayBpm: Int = 0
    private var currentDisplaySpo2: Int = 0
    
    private var reportedBpm: Int = 0
    private var lastReportTime: Long = 0

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(image: ImageProxy) {
        val yBuffer = image.planes[0].buffer
        val uBuffer = image.planes[1].buffer
        val vBuffer = image.planes[2].buffer

        // 1. Frame Processing: Extracting the RGB Signals
        val stats = calculateColorStats(yBuffer, uBuffer, vBuffer)
        val avgRed = stats.red
        val avgGreen = stats.green
        val variance = stats.variance

        // 2. Finger Detection Logic (Keep it robust)
        val ratio = if (avgGreen < 1.0) 99.0 else avgRed / avgGreen
        
        // Removed Spike Rejection (ignore sudden impacts) as requested.
        // We now rely entirely on the Moving Average Filter for smoothing.

        if (avgRed < minFingerRed || ratio < minRedGreenRatio || variance > maxFingerVariance) {
            resetAnalysis()
            listener.onFrameAnalyzed(0.0, -1, 0)
            image.close()
            return
        }

        val currentTime = System.currentTimeMillis()
        if (startTime == 0L) startTime = currentTime

        // Store Signals for BPM and SpO2
        greenSignalWindow.add(PulsePoint(currentTime, avgGreen))
        redWindow.add(avgRed)
        greenWindow.add(avgGreen)

        if (greenSignalWindow.size > windowSize) {
            greenSignalWindow.removeFirst()
            redWindow.removeFirst()
            greenWindow.removeFirst()
        }

        // 3. Signal Filtering & Beat Detection (Time-Domain)
        processBpm()

        val timeSinceStart = currentTime - startTime
        if (timeSinceStart < 15000) {
            // CALIBRATING PHASE
            listener.onFrameAnalyzed(avgGreen, 0, 0)
        } else {
            // MEASUREMENT PHASE
            // Update the reported values only every 5 seconds
            if (currentTime - lastReportTime >= 5000) { 
                currentDisplaySpo2 = calculateSpo2()
                reportedBpm = currentDisplayBpm 
                lastReportTime = currentTime
            }
            
            // If we have a calculated BPM but reportedBpm is still 0 (first update after calibration)
            if (reportedBpm == 0 && currentDisplayBpm != 0) {
                reportedBpm = currentDisplayBpm
                currentDisplaySpo2 = calculateSpo2()
                lastReportTime = currentTime
            }
            
            listener.onFrameAnalyzed(avgGreen, reportedBpm, currentDisplaySpo2)
        }

        image.close()
    }

    private fun processBpm() {
        if (greenSignalWindow.size < 30) return

        // Step 1: Smoothing (Moving Average Filter Technique)
        // This averages out sudden spikes and noise instead of rejecting frames.
        val smoothedSignal = ArrayList<Double>()
        for (i in smoothingWindowSize until greenSignalWindow.size) {
            val sum = greenSignalWindow.subList(i - smoothingWindowSize, i).sumOf { it.greenValue }
            smoothedSignal.add(sum / smoothingWindowSize)
        }

        if (smoothedSignal.size < 10) return
        
        // Calculate dynamic threshold (average of the signal)
        val avgSignal = smoothedSignal.average()
        
        // Step 2: Peak Detection (Time-Domain)
        val lastIdx = smoothedSignal.size - 3
        if (lastIdx < 2) return

        val p1 = smoothedSignal[lastIdx - 2]
        val p2 = smoothedSignal[lastIdx - 1]
        val p3 = smoothedSignal[lastIdx] 
        val p4 = smoothedSignal[lastIdx + 1]
        val p5 = smoothedSignal[lastIdx + 2]

        // Look for VALLEYS (intensity decreases during heartbeat)
        // Using smoothed signal to avoid noise being caught as false beats.
        if (p3 < p1 && p3 < p2 && p3 < p4 && p3 < p5 && p3 < avgSignal) {
            val peakTime = greenSignalWindow[lastIdx + smoothingWindowSize].timestamp
            val diff = peakTime - lastPeakTime
            
            // Lockout period to prevent double counting beats.
            if (diff in 450..1500) {
                rrIntervals.add(diff)
                if (rrIntervals.size > maxRRIntervals) rrIntervals.removeFirst()
                val avgRR = rrIntervals.average()
                currentDisplayBpm = (60000 / avgRR).toInt()
                lastPeakTime = peakTime
            } else if (diff > 1500) {
                lastPeakTime = peakTime
            }
        }
    }

    private fun resetAnalysis() {
        startTime = 0L
        lastPeakTime = 0L
        greenSignalWindow.clear()
        redWindow.clear()
        greenWindow.clear()
        rrIntervals.clear()
        currentDisplayBpm = 0
        reportedBpm = 0
        lastReportTime = 0
    }

    private fun calculateSpo2(): Int {
        if (redWindow.size < windowSize) return 0
        
        val redMean = redWindow.average()
        val redStDev = sqrt(redWindow.map { (it - redMean) * (it - redMean) }.average())
        
        val greenMean = greenWindow.average()
        val greenStDev = sqrt(greenWindow.map { (it - greenMean) * (it - greenMean) }.average())

        if (redMean < 1.0 || greenMean < 1.0 || greenStDev < 0.1) return 98
        
        val r = (redStDev / redMean) / (greenStDev / greenMean)
        var spo2 = (110 - 20 * r).toInt()
        
        return spo2.coerceIn(90, 100)
    }

    private fun calculateColorStats(yBuffer: ByteBuffer, uBuffer: ByteBuffer, vBuffer: ByteBuffer): ColorStats {
        var sumRed: Long = 0
        var sumGreen: Long = 0
        var sumBlue: Long = 0
        var sumRedSq: Long = 0
        var count: Long = 0

        val ySize = yBuffer.remaining()
        val step = 1 

        for (i in 0 until ySize step step) {
            val y = (yBuffer[i].toInt() and 0xFF)
            val uvIndex = i / 2
            val u = if (uvIndex < uBuffer.remaining()) (uBuffer[uvIndex].toInt() and 0xFF) - 128 else 0
            val v = if (uvIndex < vBuffer.remaining()) (vBuffer[uvIndex].toInt() and 0xFF) - 128 else 0

            // Convert to RGB
            var r = (y + 1.370705 * v).coerceIn(0.0, 255.0)
            var g = (y - 0.337633 * u - 0.698001 * v).coerceIn(0.0, 255.0)
            var b = (y + 1.732446 * u).coerceIn(0.0, 255.0)

            sumRed += r.toLong()
            sumGreen += g.toLong()
            sumBlue += b.toLong()
            sumRedSq += (r * r).toLong()
            count++
        }

        if (count == 0L) return ColorStats(0.0, 0.0, 0.0, 0.0)
        val avgRed = sumRed.toDouble() / count
        val avgGreen = sumGreen.toDouble() / count
        val avgBlue = sumBlue.toDouble() / count
        val variance = (sumRedSq.toDouble() / count) - (avgRed * avgRed)

        return ColorStats(avgRed, avgGreen, avgBlue, variance)
    }

    data class ColorStats(val red: Double, val green: Double, val blue: Double, val variance: Double)
}
