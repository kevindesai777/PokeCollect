package com.pixel.pokecollect.designsystem.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.isSpecified
import com.pixel.pokecollect.designsystem.theme.DarkPalette
import com.pixel.pokecollect.designsystem.theme.LightPalette
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.typeFill
import com.pixel.pokecollect.designsystem.theme.typeFillNames
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardImageTest {
    @Test
    fun aThumbnailIsAsWideAsTheDexCircleAndCardShaped() {
        val width = CardImageSize.Thumbnail.spec.width.value
        assertEquals(56f, width) // the Dex row's circle, so both rows' text starts at the same place
        assertEquals(78.2f, width / CardAspect, absoluteTolerance = 0.1f) // 63 × 88 mm
    }

    @Test
    fun tilesAndLargeImagesTakeTheWidthTheyAreGiven() {
        assertFalse(CardImageSize.Tile.spec.width.isSpecified)
        assertFalse(CardImageSize.Large.spec.width.isSpecified)
    }

    @Test
    fun aCardWithoutATypeGetsNormalsColour() {
        assertEquals(typeFill("normal"), placeholderFill(type = null, missing = false, LightPalette.surface)) // a Trainer
    }

    @Test
    fun theCardGamesTypeNamesAreNotTheDesignSystems() {
        // TCGdex says "Lightning", "Darkness", "Metal", "Colorless": the app maps them to the
        // design system's names first, or every such card shows Normal's colour.
        for (type in listOf("Lightning", "Darkness", "Metal")) {
            assertEquals(typeFill("normal"), placeholderFill(type, missing = false, LightPalette.surface), type)
        }
        assertEquals(typeFill("electric"), placeholderFill("electric", missing = false, LightPalette.surface))
    }

    @Test
    fun aMissingCardFadesTowardTheSurfaceInBothThemes() {
        for (palette in listOf(LightPalette, DarkPalette)) {
            for (type in typeFillNames) {
                val have = placeholderFill(type, missing = false, palette.surface)
                val missing = placeholderFill(type, missing = true, palette.surface)
                assertTrue(distance(missing, palette.surface) < distance(have, palette.surface), type)
            }
        }
    }

    @Test
    fun everyPlaceholderNumberClearsFourAndAHalfToOne() {
        for (palette in listOf(LightPalette, DarkPalette)) {
            for (type in typeFillNames + null) {
                for (missing in listOf(false, true)) {
                    val fill = placeholderFill(type, missing, palette.surface)
                    val ink = placeholderInk(missing, palette.onSurface)
                    val ratio = contrast(ink, fill)
                    assertTrue(ratio >= 4.5f, "$type, missing $missing, ${if (palette == DarkPalette) "dark" else "light"}: $ratio")
                }
            }
        }
    }

    @Test
    fun aTickedVersionChipReadsAtFourAndAHalfToOne() {
        for (palette in listOf(LightPalette, DarkPalette)) {
            assertEquals(PokeColors.Tertiary, versionChipFill(ticked = true, palette.surface))
            assertTrue(contrast(PokeColors.Ink, versionChipFill(ticked = true, palette.surface)) >= 4.5f)
            assertEquals(palette.surface, versionChipFill(ticked = false, palette.surface))
            assertTrue(contrast(palette.onSurface, versionChipFill(ticked = false, palette.surface)) >= 4.5f)
        }
    }

    private fun distance(a: Color, b: Color) = abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue)

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }
}
