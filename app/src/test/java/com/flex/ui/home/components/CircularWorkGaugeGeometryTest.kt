package com.flex.ui.home.components

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.hypot

class CircularWorkGaugeGeometryTest {

    @Test
    fun `constants match reference gauge specification`() {
        assertThat(CircularWorkGaugeGeometry.STROKE_DP).isEqualTo(24f)
        assertThat(CircularWorkGaugeGeometry.BAND_RATIO).isEqualTo(0.6f)
        assertThat(CircularWorkGaugeGeometry.OUTLINE_DP).isEqualTo(3f)
        assertThat(CircularWorkGaugeGeometry.REFERENCE_SIZE_DP).isEqualTo(152f)
        assertThat(CircularWorkGaugeGeometry.OVERTIME_TEXT_DP).isEqualTo(10.5f)
        assertThat(CircularWorkGaugeGeometry.OVERTIME_VISIBILITY_THRESHOLD).isEqualTo(0.005f)
    }

    @Test
    fun `isOvertimeVisible requires either progress above threshold or positive overtime minutes`() {
        assertThat(CircularWorkGaugeGeometry.isOvertimeVisible(0f, 0)).isFalse()
        assertThat(CircularWorkGaugeGeometry.isOvertimeVisible(0.005f, 0)).isFalse()
        assertThat(CircularWorkGaugeGeometry.isOvertimeVisible(0.006f, 0)).isTrue()
        assertThat(CircularWorkGaugeGeometry.isOvertimeVisible(0f, 1)).isTrue()
        assertThat(CircularWorkGaugeGeometry.isOvertimeVisible(0.005f, 5)).isTrue()
    }

    @Test
    fun `overtime geometry clamps sweep between 42 and 360 degrees`() {
        val tiny = CircularWorkGaugeGeometry.computeOvertimeGeometry(
            centerX = 100f,
            centerY = 100f,
            diameter = 128f,
            strokeWidth = 24f,
            outlineWidth = 3f,
            overtimeProgress = 0.01f
        )
        assertThat(tiny.sweep).isWithin(0.001f).of(42f)

        val half = CircularWorkGaugeGeometry.computeOvertimeGeometry(
            centerX = 100f,
            centerY = 100f,
            diameter = 128f,
            strokeWidth = 24f,
            outlineWidth = 3f,
            overtimeProgress = 0.5f
        )
        assertThat(half.sweep).isWithin(0.001f).of(180f)

        val overFull = CircularWorkGaugeGeometry.computeOvertimeGeometry(
            centerX = 100f,
            centerY = 100f,
            diameter = 128f,
            strokeWidth = 24f,
            outlineWidth = 3f,
            overtimeProgress = 1.5f
        )
        assertThat(overFull.sweep).isWithin(0.001f).of(360f)
    }

    @Test
    fun `round-cap compensation shortens drawn arc by capSweep on both ends`() {
        val diameter = 128f
        val strokeWidth = 24f
        val geometry = CircularWorkGaugeGeometry.computeOvertimeGeometry(
            centerX = 100f,
            centerY = 100f,
            diameter = diameter,
            strokeWidth = strokeWidth,
            outlineWidth = 3f,
            overtimeProgress = 0.25f
        )

        val bandWidth = strokeWidth * CircularWorkGaugeGeometry.BAND_RATIO
        val bandCenterRadius = diameter / 2f
        val expectedCapSweep = ((bandWidth / 2f / bandCenterRadius) * (180.0 / PI)).toFloat()

        assertThat(geometry.bandWidth).isWithin(0.001f).of(bandWidth)
        assertThat(geometry.capSweep).isWithin(0.001f).of(expectedCapSweep)
        assertThat(geometry.drawStart).isWithin(0.001f).of(-90f + expectedCapSweep)
        assertThat(geometry.drawSweep).isWithin(0.001f).of(90f - 2f * expectedCapSweep)
    }

    @Test
    fun `tapered outer outline produces 120-step closed polygon growing from 0_1px to outlineWidth`() {
        val outlineWidth = 6f
        val geometry = CircularWorkGaugeGeometry.computeOvertimeGeometry(
            centerX = 150f,
            centerY = 150f,
            diameter = 200f,
            strokeWidth = 40f,
            outlineWidth = outlineWidth,
            overtimeProgress = 0.5f
        )

        val points = geometry.taperOutlinePoints
        // 0..120 outer + 120..0 inner = 242 points
        assertThat(points).hasSize(242)

        // At t = 0: first point (outer[0]) and last point (inner[0]) are separated by 0.1f px
        val startWidth = hypot(
            (points.first().x - points.last().x).toDouble(),
            (points.first().y - points.last().y).toDouble()
        ).toFloat()
        assertThat(startWidth).isWithin(0.01f).of(0.1f)

        // At t = 1: points[120] (outer[120]) and points[121] (inner[120]) are separated by outlineWidth
        val tipWidth = hypot(
            (points[120].x - points[121].x).toDouble(),
            (points[120].y - points[121].y).toDouble()
        ).toFloat()
        assertThat(tipWidth).isWithin(0.01f).of(outlineWidth)
    }

    @Test
    fun `tip cap and inner circle outline radii match ring geometry`() {
        val centerX = 100f
        val centerY = 100f
        val diameter = 128f
        val strokeWidth = 24f

        val geometry = CircularWorkGaugeGeometry.computeOvertimeGeometry(
            centerX = centerX,
            centerY = centerY,
            diameter = diameter,
            strokeWidth = strokeWidth,
            outlineWidth = 3f,
            overtimeProgress = 0.25f // sweep = 90°, tipAngle = 0° (3 o'clock)
        )

        val ringHalf = strokeWidth / 2f
        val bandCenterRadius = diameter / 2f
        assertThat(geometry.innerOutlineRadius).isWithin(0.001f).of(bandCenterRadius - ringHalf)
        assertThat(geometry.tipAngle).isWithin(0.001f).of(0f)
        assertThat(geometry.tipX).isWithin(0.01f).of(centerX + bandCenterRadius)
        assertThat(geometry.tipY).isWithin(0.01f).of(centerY)
        assertThat(geometry.tipCapLeft).isWithin(0.01f).of(geometry.tipX - ringHalf)
        assertThat(geometry.tipCapTop).isWithin(0.01f).of(geometry.tipY - ringHalf)
        assertThat(geometry.tipCapRight).isWithin(0.01f).of(geometry.tipX + ringHalf)
        assertThat(geometry.tipCapBottom).isWithin(0.01f).of(geometry.tipY + ringHalf)
    }

    @Test
    fun `overtime label reads clockwise in top half and counter-clockwise in bottom half`() {
        val diameter = 128f

        // Top half: overtimeProgress = 0.20 -> sweep = 72°, bandMiddle = -54° (sin < 0 -> clockwise)
        val topHalf = CircularWorkGaugeGeometry.computeOvertimeLabelMetrics(
            diameter = diameter,
            sweep = 72f,
            textWidth = 30f,
            ascent = -10f,
            descent = 2f
        )
        assertThat(topHalf.readsClockwise).isTrue()
        assertThat(topHalf.textArcStartAngle).isWithin(0.001f).of(-54f - 45f)
        assertThat(topHalf.textArcSweepAngle).isWithin(0.001f).of(90f)
        val expectedArcLen = (90f / 360f) * (PI.toFloat() * diameter)
        assertThat(topHalf.arcLen).isWithin(0.001f).of(expectedArcLen)
        assertThat(topHalf.hOffset).isWithin(0.001f).of((expectedArcLen - 30f) / 2f)
        assertThat(topHalf.vOffset).isWithin(0.001f).of(-(-10f + 2f) / 2f)

        // Bottom half: overtimeProgress = 0.60 -> sweep = 216°, bandMiddle = 18° (sin > 0 -> counter-clockwise)
        val bottomHalf = CircularWorkGaugeGeometry.computeOvertimeLabelMetrics(
            diameter = diameter,
            sweep = 216f,
            textWidth = 30f,
            ascent = -10f,
            descent = 2f
        )
        assertThat(bottomHalf.readsClockwise).isFalse()
        assertThat(bottomHalf.textArcStartAngle).isWithin(0.001f).of(18f + 45f)
        assertThat(bottomHalf.textArcSweepAngle).isWithin(0.001f).of(-90f)
    }

    @Test
    fun `computeOvertimeGeometry guards zero and negative diameter without NaN or negative radii`() {
        listOf(0f, -12f).forEach { badDiameter ->
            val geometry = CircularWorkGaugeGeometry.computeOvertimeGeometry(
                centerX = 100f,
                centerY = 100f,
                diameter = badDiameter,
                strokeWidth = 24f,
                outlineWidth = 3f,
                overtimeProgress = 0.25f
            )

            assertThat(geometry.bandCenterRadius).isEqualTo(0f)
            assertThat(geometry.capSweep).isEqualTo(0f)
            assertThat(geometry.drawSweep).isAtLeast(0f)
            assertThat(geometry.innerOutlineRadius).isEqualTo(0f)
            assertThat(geometry.drawStart.isFinite()).isTrue()
            assertThat(geometry.tipX.isFinite()).isTrue()
            assertThat(geometry.tipY.isFinite()).isTrue()
            assertThat(geometry.taperOutlinePoints.all { it.x.isFinite() && it.y.isFinite() }).isTrue()
        }
    }

    @Test
    fun `computeOvertimeGeometry clamps drawSweep to zero when capSweep exceeds half sweep`() {
        val geometry = CircularWorkGaugeGeometry.computeOvertimeGeometry(
            centerX = 100f,
            centerY = 100f,
            diameter = 16f,
            strokeWidth = 24f,
            outlineWidth = 3f,
            overtimeProgress = 0.01f
        )

        assertThat(geometry.capSweep * 2f).isGreaterThan(geometry.sweep)
        assertThat(geometry.drawSweep).isEqualTo(0f)
    }
}
