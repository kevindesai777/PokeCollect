package com.pixel.pokecollect.designsystem.components

import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VersionSleeveTest {
    private val medium = SleeveSize.Medium.spec
    private val sleeve = Size(medium.width.value, medium.height.value)
    private val step = medium.step.value

    @Test
    fun aCardsMostVersionsFitOnOneLineOnA360DpPhone() {
        // The catalogue's most versions on one card: 4 (211 cards in Prismatic Evolutions).
        val mostVersions = 4
        val screenGutters = 2 * 16f
        val textColumn = 360f - screenGutters - 2 * RowPadding.value - CardImageSize.Thumbnail.spec.width.value - RowGap.value
        val sleeves = mostVersions * medium.column.value + (mostVersions - 1) * SleeveGap.value
        assertEquals(228f, textColumn)
        assertEquals(202f, sleeves)
        assertTrue(sleeves <= textColumn)
    }

    @Test
    fun sleevesAreCardShaped() {
        for (size in SleeveSize.entries) {
            val spec = size.spec
            assertEquals(CardAspect, spec.width.value / spec.height.value, absoluteTolerance = 0.02f, size.name)
        }
    }

    @Test
    fun aMediumSleevesColumnLeavesRoomForItsShadow() {
        assertTrue(medium.column.value >= medium.width.value + 2 * medium.shadow.value)
    }

    @Test
    fun plainDrawsNothingAndEveryOtherFoilDrawsItsOwnPattern() {
        assertEquals(emptyList(), foilMarks(SleeveFoil.Plain, sleeve, step))
        val patterns = SleeveFoil.entries.filter { it != SleeveFoil.Plain }.associateWith { foilMarks(it, sleeve, step) }
        for ((foil, marks) in patterns) assertTrue(marks.isNotEmpty(), foil.name)
        assertEquals(patterns.size, patterns.values.toSet().size, "two foils draw the same pattern")
    }

    @Test
    fun theReverseStripesRunAt135DegreesAStepApart() {
        val lines = foilMarks(SleeveFoil.Reverse, sleeve, step).map { it as FoilMark.Line }
        for (line in lines) {
            // Down and to the right in screen coordinates: 135° from the x axis, measured upward.
            assertEquals(line.to.x - line.from.x, line.to.y - line.from.y, absoluteTolerance = 0.001f)
        }
        val gap = abs(lines[1].from.x - lines[0].from.x) / sqrt(2f)
        assertEquals(step, gap, absoluteTolerance = 0.001f)
        assertEquals(6f, step) // 2 dp lines (step / 3) every 6 dp
    }

    @Test
    fun theMasterBallCrossHatchesBothWays() {
        val lines = foilMarks(SleeveFoil.MasterBall, sleeve, step).map { it as FoilMark.Line }
        assertTrue(lines.any { it.to.y > it.from.y } && lines.any { it.to.y < it.from.y })
    }
}
