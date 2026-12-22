package com.pixel.pokecollect.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.theme.PokeCollectTheme
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.github.takahirom.roborazzi.RoborazziOptions
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Pictures of the catalogue's component pages, in light and dark: every component's sizes, styles and states side by
 * side, as on the page reviewers open, in a narrower column than a laptop's (docs/research/testing/strategy.md, L2).
 * Disabled looking like Secondary and the dark-mode rings were found by eye on these pages; a change to any component
 * now shows here.
 *
 * Record again with `./gradlew :catalog:jvmTest -Pscreenshots=record` and look at the changed pictures before
 * committing. The Foundations pages (their tokens show on every component) and the Animations pages (they move) aren't
 * pictured.
 */
@OptIn(ExperimentalTestApi::class)
class ComponentPagesScreenshotTest {

    @Test fun buttons() = shoot(Page.Buttons)

    @Test fun iconButtons() = shoot(Page.IconButtons)

    @Test fun tags() = shoot(Page.Tags)

    @Test fun cards() = shoot(Page.Cards)

    @Test fun textFields() = shoot(Page.TextFields)

    @Test fun selection() = shoot(Page.Selection)

    @Test fun overlays() = shoot(Page.Overlays)

    @Test fun progress() = shoot(Page.Progress)

    @Test fun cardImage() = shoot(Page.CardImage)

    @Test fun versionSleeves() = shoot(Page.VersionSleeves)

    @Test fun cardRow() = shoot(Page.CardRow)

    /** [page] at a desktop browser's column width, in light then dark, the whole page at once. */
    private fun shoot(page: Page) {
        for (dark in listOf(false, true)) {
            // A pixel a dp, saved as drawn: a page is mostly prose, and twice the pixels was 4.4 MB for the 22 pictures.
            val density = Density(1f)
            val window = with(density) { Size(Width.toPx(), Tallest.toPx()) }
            runSkikoComposeUiTest(size = window, density = density) {
                setContent {
                    PokeCollectTheme(dark = dark) {
                        Box(Modifier.fillMaxSize().background(PokeColors.Background), contentAlignment = Alignment.TopStart) {
                            Column(
                                Modifier.testTag("page").width(Width).wrapContentHeight()
                                    .background(PokeColors.Background).padding(16.dp),
                            ) { PageContent(page) }
                        }
                    }
                }
                waitForIdle()
                val shown = onNodeWithTag("page")
                val height = shown.fetchSemanticsNode().size.height
                assertTrue(height < window.height, "${page.title} is taller than the test window: make Tallest taller")
                shown.captureRoboImage("${page.slug}-${if (dark) "dark" else "light"}.png", FullSize)
            }
        }
    }

    private companion object {
        /** The catalogue's column on a laptop is up to 1,040 dp; this keeps the pictures smaller. */
        val Width = 720.dp
        val Tallest = 5000.dp

        /** Not halved like the app's screens (gradle.properties): drawn at a pixel a dp already. */
        val FullSize = RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(resizeScale = 1.0))
    }
}
