package com.flex.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.flex.ui.home.components.CircularWorkGaugeGeometry

/**
 * Colours of the gauge as ARGB ints. The caller resolves them from the theme (GlanceTheme),
 * mirroring the roles used in CircularWorkGauge (Compose).
 */
data class GaugeColors(
    val ring: Int,
    val overtimeBand: Int,
    val center: Int,
    val track: Int,
    val text: Int,
    val outline: Int,
    val overtimeText: Int,
)

/**
 * Renders the work gauge as a bitmap for the home widget.
 * Mirrors CircularWorkGauge (Compose) via [CircularWorkGaugeGeometry]: light ring, overtime band from 12 o'clock clockwise,
 * outline on the outer edge (tapering from 0.1 px to full width) with a rounded tip,
 * a full inner circle outline, and the overtime label on the band.
 * isDark, isClockRunning and dailyGoalReached are kept for the existing call sites; the design does not use them.
 */
object CircularWorkGaugeBitmapRenderer {

    @Suppress("UNUSED_PARAMETER")
    fun renderGauge(
        netTimeText: String,
        targetText: String,
        prognosisText: String?,
        progress: Float,
        overtimeProgress: Float,
        isClockRunning: Boolean,
        dailyGoalReached: Boolean,
        isDark: Boolean,
        sizePx: Int = 280,
        overtimeText: String? = null,
        colors: GaugeColors
    ): Bitmap {
        val ringColor = colors.ring
        val overtimeBandColor = colors.overtimeBand
        val centerColor = colors.center
        val trackColor = colors.track
        val textColor = colors.text
        val outlineColor = colors.outline
        val overtimeTextColor = colors.overtimeText

        val dpScale = sizePx / CircularWorkGaugeGeometry.REFERENCE_SIZE_DP
        val strokeWidth = CircularWorkGaugeGeometry.STROKE_DP * dpScale
        val outlineWidth = CircularWorkGaugeGeometry.OUTLINE_DP * dpScale
        // Padding for the outer outline, which sits half outside the ring's outer edge.
        // Without it the outline is cut off at the bitmap edge.
        val pad = outlineWidth / 2f + 1f
        val bitmapSizePx = sizePx + (pad * 2f).toInt()
        val bitmap = Bitmap.createBitmap(bitmapSizePx, bitmapSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val centerX = bitmapSizePx / 2f
        val centerY = bitmapSizePx / 2f
        // Ring keeps the same size as before; the bitmap grows by the outline padding around it
        val diameter = sizePx - strokeWidth
        val radius = diameter / 2f
        val bounds = RectF(centerX - radius, centerY - radius, centerX + radius, centerY + radius)

        // 1. Inner dark green centre
        canvas.drawCircle(centerX, centerY, radius - strokeWidth / 2f - 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = centerColor
        })

        // 2. Track ring
        canvas.drawArc(bounds, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = trackColor
        })

        // 3. Base progress arc from 12 o'clock
        val clampedProgress = progress.coerceIn(0f, 1f)
        if (clampedProgress > CircularWorkGaugeGeometry.OVERTIME_VISIBILITY_THRESHOLD) {
            canvas.drawArc(
                bounds,
                CircularWorkGaugeGeometry.START_ANGLE,
                clampedProgress * 360f,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    color = ringColor
                }
            )
        }

        // 4. Overtime band and outlines, unified draw order with CircularWorkGauge (Compose)
        val clampedOvertime = overtimeProgress.coerceIn(0f, 1f)
        if (CircularWorkGaugeGeometry.isOvertimeVisible(
                overtimeProgress = clampedOvertime,
                overtimeMinutes = if (overtimeText != null) 1 else 0
            )
        ) {
            val geometry = CircularWorkGaugeGeometry.computeOvertimeGeometry(
                centerX = centerX,
                centerY = centerY,
                diameter = diameter,
                strokeWidth = strokeWidth,
                outlineWidth = outlineWidth,
                overtimeProgress = clampedOvertime
            )

            // 4a. Outer outline: width grows linearly from 0.1 px at 12 o'clock to full outline width at tip
            val taperPath = Path()
            geometry.taperOutlinePoints.forEachIndexed { index, point ->
                if (index == 0) taperPath.moveTo(point.x, point.y) else taperPath.lineTo(point.x, point.y)
            }
            taperPath.close()
            canvas.drawPath(taperPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = outlineColor
            })

            // 4b. Rounded tip cap of the outline at the clockwise end, full outline width
            canvas.drawArc(
                RectF(
                    geometry.tipCapLeft,
                    geometry.tipCapTop,
                    geometry.tipCapRight,
                    geometry.tipCapBottom
                ),
                geometry.tipAngle,
                180f,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = outlineWidth
                    strokeCap = Paint.Cap.BUTT
                    color = outlineColor
                }
            )

            // 4c. Full inner circle outline
            canvas.drawCircle(centerX, centerY, geometry.innerOutlineRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = outlineWidth
                color = outlineColor
            })

            // 4d. Overtime band arc
            canvas.drawArc(
                bounds,
                geometry.drawStart,
                geometry.drawSweep,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    this.strokeWidth = geometry.bandWidth
                    strokeCap = Paint.Cap.ROUND
                    color = overtimeBandColor
                }
            )

            // 4e. Overtime label on the band's centreline, same placement as the in-app gauge
            if (overtimeText != null) {
                val otPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = overtimeTextColor
                    textSize = CircularWorkGaugeGeometry.OVERTIME_TEXT_DP * dpScale
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                val fm = otPaint.fontMetrics
                val labelMetrics = CircularWorkGaugeGeometry.computeOvertimeLabelMetrics(
                    diameter = diameter,
                    sweep = geometry.sweep,
                    textWidth = otPaint.measureText(overtimeText),
                    ascent = fm.ascent,
                    descent = fm.descent
                )
                val textPath = Path().apply {
                    addArc(
                        bounds.left,
                        bounds.top,
                        bounds.right,
                        bounds.bottom,
                        labelMetrics.textArcStartAngle,
                        labelMetrics.textArcSweepAngle
                    )
                }
                canvas.drawTextOnPath(overtimeText, textPath, labelMetrics.hOffset, labelMetrics.vOffset, otPaint)
            }
        }

        // 8. Centre typography, fixed light text on the dark green centre
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textAlign = Paint.Align.CENTER
            textSize = sizePx * 0.17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val timeY = if (prognosisText != null) centerY - sizePx * 0.04f else centerY + sizePx * 0.04f
        canvas.drawText(netTimeText, centerX, timeY, timePaint)

        val targetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            alpha = 200
            textAlign = Paint.Align.CENTER
            textSize = sizePx * 0.095f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText(targetText, centerX, timeY + sizePx * 0.13f, targetPaint)

        // 9. Pill badge (prognosis or percentage)
        if (prognosisText != null) {
            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ringColor
                textAlign = Paint.Align.CENTER
                textSize = sizePx * 0.08f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val pillHeight = sizePx * 0.11f
            val pillWidth = pillTextPaint.measureText(prognosisText) + sizePx * 0.10f
            val pillY = timeY + sizePx * 0.23f
            val pillRect = RectF(
                centerX - pillWidth / 2f,
                pillY - pillHeight / 2f,
                centerX + pillWidth / 2f,
                pillY + pillHeight / 2f
            )
            canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = (ringColor and 0x00FFFFFF) or (35 shl 24)
            })
            val fontMetrics = pillTextPaint.fontMetrics
            val textBaselineY = pillRect.centerY() - (fontMetrics.ascent + fontMetrics.descent) / 2f
            canvas.drawText(prognosisText, centerX, textBaselineY, pillTextPaint)
        }

        return bitmap
    }
}
