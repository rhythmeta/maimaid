package org.rhythmeta.maimaid.core.chart.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.roundToInt
import org.rhythmeta.maimaid.core.chart.ChartConstants

/** Drawn inside the inline stage or at the screen edge in fullscreen. */
internal class TempoPainter {
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    /** BPM readout plus the measure/beat/divisor line. */
    fun draw(
        canvas: Canvas,
        radius: Float,
        padding: Float,
        currentBpm: Double,
        currentBeats: Double,
        divisor: Double,
        keysPerSecond: Int = 0,
        bpmFlashColor: Int? = null,
    ) {
        val fontSize = (22 * radius / 300f).roundToInt().toFloat()
        val smallFontSize = (16 * radius / 300f).roundToInt().toFloat()
        val lineGap = (4 * radius / 300f).roundToInt().toFloat()
        val shadowOffset = 2 * radius / 300f

        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = fontSize
        textPaint.color = ChartConstants.Colors.WHITE
        val bpmText = "BPM: ${kotlin.math.floor(currentBpm).toInt()}"
        val metrics = textPaint.fontMetrics
        val baseline = padding - metrics.ascent

        // A tempo change flashes the readout (red up, green down) and fades back to white.
        textPaint.color = 0xBF000000.toInt()
        canvas.drawText(bpmText, padding + shadowOffset, baseline + shadowOffset, textPaint)
        textPaint.color = bpmFlashColor ?: ChartConstants.Colors.WHITE
        canvas.drawText(bpmText, padding, baseline, textPaint)

        val measure = kotlin.math.floor(currentBeats / 4).toInt()
        val beatInMeasure = currentBeats - measure * 4
        val beat = kotlin.math.floor(beatInMeasure).toInt() + 1
        val fraction = beatInMeasure - kotlin.math.floor(beatInMeasure)
        val currentY = padding + fontSize + lineGap
        textPaint.textSize = smallFontSize
        val fractionText = kotlin.math.floor(fraction * 100).toInt().toString().padStart(2, '0')
        val beatText = "$measure:$beat.$fractionText [1/${formatDivisor(divisor)}]"
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = ChartConstants.Colors.HUD_MUTED
        canvas.drawText(beatText, padding, currentY - textPaint.fontMetrics.ascent, textPaint)

        // Key density sits under the measure readout: presses inside the trailing second.
        val kpsY = currentY + smallFontSize + lineGap
        canvas.drawText("KPS: $keysPerSecond", padding, kpsY - textPaint.fontMetrics.ascent, textPaint)
    }

    private fun formatDivisor(divisor: Double): String =
        if (divisor == kotlin.math.floor(divisor)) divisor.toInt().toString() else divisor.toString()
}
