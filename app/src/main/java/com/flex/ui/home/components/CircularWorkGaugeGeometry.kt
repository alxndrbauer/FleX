package com.flex.ui.home.components

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin geometry calculations shared between [CircularWorkGauge] (Compose)
 * and [com.flex.widget.CircularWorkGaugeBitmapRenderer] (widget bitmap).
 */
object CircularWorkGaugeGeometry {

    /** Stroke width of the work ring in dp at the reference size. */
    const val STROKE_DP = 24f

    /** Width of the overtime band as a share of the ring width; centred on the ring. */
    const val BAND_RATIO = 0.6f

    /** Outline width on both edges of the ring over the overtime section in dp. */
    const val OUTLINE_DP = 3f

    /** Reference gauge diameter in dp (default [CircularWorkGauge] size). */
    const val REFERENCE_SIZE_DP = 152f

    /** Overtime label text size in sp/dp at the reference size. */
    const val OVERTIME_TEXT_DP = 10.5f

    /** Minimum progress threshold above which the overtime arc becomes visible. */
    const val OVERTIME_VISIBILITY_THRESHOLD = 0.005f

    /** 12 o'clock angle in Canvas coordinates (degrees). */
    const val START_ANGLE = -90f

    private const val MIN_OVERTIME_SWEEP = 42f
    private const val MAX_OVERTIME_SWEEP = 360f
    private const val TAPER_STEPS = 120
    private const val TAPER_START_WIDTH_PX = 0.1f
    private const val TEXT_ARC_SWEEP = 90f

    data class Point(val x: Float, val y: Float)

    data class OvertimeGeometry(
        val startAngle: Float,
        val sweep: Float,
        val bandWidth: Float,
        val bandCenterRadius: Float,
        val capSweep: Float,
        val drawStart: Float,
        val drawSweep: Float,
        val innerOutlineRadius: Float,
        val tipAngle: Float,
        val tipX: Float,
        val tipY: Float,
        val tipCapLeft: Float,
        val tipCapTop: Float,
        val tipCapRight: Float,
        val tipCapBottom: Float,
        val taperOutlinePoints: List<Point>
    )

    data class OvertimeLabelMetrics(
        val readsClockwise: Boolean,
        val textArcStartAngle: Float,
        val textArcSweepAngle: Float,
        val arcLen: Float,
        val hOffset: Float,
        val vOffset: Float
    )

    fun isOvertimeVisible(overtimeProgress: Float, overtimeMinutes: Int): Boolean =
        overtimeProgress > OVERTIME_VISIBILITY_THRESHOLD || overtimeMinutes > 0

    fun computeOvertimeGeometry(
        centerX: Float,
        centerY: Float,
        diameter: Float,
        strokeWidth: Float,
        outlineWidth: Float,
        overtimeProgress: Float
    ): OvertimeGeometry {
        val clampedProgress = overtimeProgress.coerceIn(0f, 1f)
        val sweep = (clampedProgress * 360f).coerceIn(MIN_OVERTIME_SWEEP, MAX_OVERTIME_SWEEP)
        val bandWidth = strokeWidth * BAND_RATIO
        val bandCenterRadius = (diameter / 2f).coerceAtLeast(0f)

        // Round caps extend half the band width past each end; shorten the drawn arc so the rounded ends
        // sit on the nominal start and end angles.
        val capSweep = if (bandCenterRadius > 0f) {
            Math.toDegrees((bandWidth / 2f / bandCenterRadius).toDouble()).toFloat()
        } else {
            0f
        }
        val drawStart = START_ANGLE + capSweep
        val drawSweep = (sweep - 2f * capSweep).coerceAtLeast(0f)

        val ringHalf = strokeWidth / 2f
        val outerRadius = bandCenterRadius + ringHalf
        val innerOutlineRadius = (bandCenterRadius - ringHalf).coerceAtLeast(0f)

        // Tapered outer edge: width grows linearly from 0.1 px at 12 o'clock to full outlineWidth at the tip.
        // The band is centred on the outer ring edge, spanning outerRadius +/- w / 2.
        val taperPoints = ArrayList<Point>((TAPER_STEPS + 1) * 2)
        for (i in 0..TAPER_STEPS) {
            val t = i / TAPER_STEPS.toFloat()
            val w = (outlineWidth * t).coerceAtLeast(TAPER_START_WIDTH_PX)
            val rad = Math.toRadians((START_ANGLE + sweep * t).toDouble())
            val cosVal = cos(rad).toFloat()
            val sinVal = sin(rad).toFloat()
            taperPoints.add(
                Point(
                    x = centerX + (outerRadius + w / 2f) * cosVal,
                    y = centerY + (outerRadius + w / 2f) * sinVal
                )
            )
        }
        for (i in TAPER_STEPS downTo 0) {
            val t = i / TAPER_STEPS.toFloat()
            val w = (outlineWidth * t).coerceAtLeast(TAPER_START_WIDTH_PX)
            val rad = Math.toRadians((START_ANGLE + sweep * t).toDouble())
            val cosVal = cos(rad).toFloat()
            val sinVal = sin(rad).toFloat()
            taperPoints.add(
                Point(
                    x = centerX + (outerRadius - w / 2f) * cosVal,
                    y = centerY + (outerRadius - w / 2f) * sinVal
                )
            )
        }

        val tipAngle = START_ANGLE + sweep
        val tipRad = Math.toRadians(tipAngle.toDouble())
        val tipX = centerX + bandCenterRadius * cos(tipRad).toFloat()
        val tipY = centerY + bandCenterRadius * sin(tipRad).toFloat()

        return OvertimeGeometry(
            startAngle = START_ANGLE,
            sweep = sweep,
            bandWidth = bandWidth,
            bandCenterRadius = bandCenterRadius,
            capSweep = capSweep,
            drawStart = drawStart,
            drawSweep = drawSweep,
            innerOutlineRadius = innerOutlineRadius,
            tipAngle = tipAngle,
            tipX = tipX,
            tipY = tipY,
            tipCapLeft = tipX - ringHalf,
            tipCapTop = tipY - ringHalf,
            tipCapRight = tipX + ringHalf,
            tipCapBottom = tipY + ringHalf,
            taperOutlinePoints = taperPoints
        )
    }

    fun computeOvertimeLabelMetrics(
        diameter: Float,
        sweep: Float,
        textWidth: Float,
        ascent: Float,
        descent: Float
    ): OvertimeLabelMetrics {
        // Text reads upright only if its path runs clockwise in the top half and counter-clockwise in the bottom half.
        val bandMiddle = START_ANGLE + sweep / 2f
        val readsClockwise = sin(Math.toRadians(bandMiddle.toDouble())) < 0.0
        val halfArc = TEXT_ARC_SWEEP / 2f
        val textArcStartAngle = if (readsClockwise) bandMiddle - halfArc else bandMiddle + halfArc
        val textArcSweepAngle = if (readsClockwise) TEXT_ARC_SWEEP else -TEXT_ARC_SWEEP
        val arcLen = (TEXT_ARC_SWEEP / 360f) * (PI.toFloat() * diameter)
        val hOffset = (arcLen - textWidth) / 2f
        val vOffset = -(ascent + descent) / 2f

        return OvertimeLabelMetrics(
            readsClockwise = readsClockwise,
            textArcStartAngle = textArcStartAngle,
            textArcSweepAngle = textArcSweepAngle,
            arcLen = arcLen,
            hOffset = hOffset,
            vOffset = vOffset
        )
    }
}
