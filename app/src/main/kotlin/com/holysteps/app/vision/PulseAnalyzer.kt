package com.holysteps.app.vision

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.holysteps.app.data.CalmSignal

/**
 * Reads a fingertip over the back camera and flash: for each frame, the mean brightness (Y) and redness (Cr, from
 * the V plane) of the middle of the image. Nothing is stored or sent; only the two numbers per frame leave this class.
 */
class PulseAnalyzer(private val onFrame: (tMs: Long, luma: Double, red: Double) -> Unit) : ImageAnalysis.Analyzer {
    override fun analyze(image: ImageProxy) {
        try {
            val w = image.width; val h = image.height
            val planes = image.planes
            if (planes.size < 3) return
            val y = planes[0]; val v = planes[2]
            val x0 = w / 4; val x1 = w * 3 / 4; val y0 = h / 4; val y1 = h * 3 / 4
            var ySum = 0L; var yN = 0
            val yBuf = y.buffer
            for (row in y0 until y1 step 4) for (col in x0 until x1 step 4) {
                val i = row * y.rowStride + col * y.pixelStride
                if (i < yBuf.limit()) { ySum += yBuf.get(i).toInt() and 0xff; yN++ }
            }
            var vSum = 0L; var vN = 0
            val vBuf = v.buffer
            for (row in y0 / 2 until y1 / 2 step 2) for (col in x0 / 2 until x1 / 2 step 2) {
                val i = row * v.rowStride + col * v.pixelStride
                if (i < vBuf.limit()) { vSum += vBuf.get(i).toInt() and 0xff; vN++ }
            }
            if (yN == 0 || vN == 0) return
            val luma = ySum.toDouble() / yN
            val cr = vSum.toDouble() / vN - 128.0
            // Red ≈ Y + 1.402·Cr: the channel the pulse shows up in most.
            onFrame(image.imageInfo.timestamp / 1_000_000L, luma, luma + 1.402 * cr)
        } catch (_: Exception) {
        } finally {
            image.close()
        }
    }

    companion object {
        fun redness(luma: Double, red: Double): Double = red - luma
        fun fingerOn(luma: Double, red: Double): Boolean = CalmSignal.fingerOn(luma, redness(luma, red))
    }
}
