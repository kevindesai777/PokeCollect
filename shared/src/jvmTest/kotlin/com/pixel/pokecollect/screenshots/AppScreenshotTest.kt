package com.pixel.pokecollect.screenshots

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.screens.FixtureCatalogue
import com.pixel.pokecollect.screens.Landscape
import com.pixel.pokecollect.screens.LargePhone
import com.pixel.pokecollect.screens.Phone
import com.pixel.pokecollect.screens.ScreenTest
import com.pixel.pokecollect.screens.SmallPhone
import com.pixel.pokecollect.screens.Tablet
import com.pixel.pokecollect.screens.TestScreen
import com.pixel.pokecollect.screens.catchBulbasaur
import com.pixel.pokecollect.screens.challenges
import com.pixel.pokecollect.screens.openMenuItem
import com.pixel.pokecollect.screens.trackExpedition
import com.pixel.pokecollect.screens.waitForDescription
import com.pixel.pokecollect.screens.waitForText
import com.pixel.pokecollect.settings.Appearance
import org.koin.core.Koin
import kotlin.test.Test

/**
 * Pictures of the app's screens, in light and dark, on the invented catalogue with placeholders for every image
 * (docs/research/testing/strategy.md, L2), and what a screen reader goes through on each. Five screens also at other
 * sizes and at 200 % text (L5; [TestScreen.withText] says how it's scaled): light only, since the dark pictures
 * already cover the colours.
 *
 * A picture changes whenever the look does: record again with `./gradlew :shared:jvmTest -Pscreenshots=record` and
 * look at the changed pictures in the diff before committing.
 */
@OptIn(ExperimentalTestApi::class)
class AppScreenshotTest : ScreenTest() {

    @Test
    fun firstQuestion() = shoot("first-question") { waitForText("What do you want to track?") }

    @Test
    fun home() = shoot("home", given = { trackExpedition(); catchBulbasaur() }, sizes = Matrix) { atHome() }

    @Test
    fun dexChallenge() = shoot("dex-challenge", given = { catchBulbasaur() }, sizes = Matrix) { waitForText("Bulbasaur") }

    @Test
    fun setAtSetLevel() = shoot("set", given = { trackExpedition() }) { waitForText("Already collecting this set?") }

    @Test
    fun setAtMaster() = shoot("set-master", given = { trackExpedition(ChallengeLevel.Master) }, sizes = Matrix) {
        waitForText("Already collecting this set?")
    }

    @Test
    fun cardPage() = shoot("card-page", given = { trackExpedition(ChallengeLevel.Master) }) {
        waitForText("Bulbasaur")
        // On the name, as a person would: the middle of a Master row is inside the reverse sleeve's 48 dp touch area.
        onNodeWithText("Bulbasaur", useUnmergedTree = true).performClick()
        waitForText("Illustrated by Ada Fixture")
    }

    @Test
    fun setPicker() = shoot("set-picker") { openSetPicker() }

    @Test
    fun levelStep() = shoot("level-step", sizes = Matrix) { openLevelStep() }

    @Test
    fun setPreview() = shoot("set-preview") {
        openLevelStep()
        onNodeWithText("Preview the set").performScrollTo().performClick()
        waitForText("Main set · 10")
    }

    @Test
    fun tickInBulk() = shoot("tick-in-bulk", given = { trackExpedition() }, sizes = Matrix) {
        waitForText("Already collecting this set?")
        onNodeWithText("Tick in bulk").performClick()
        waitForText("What do you already have?")
    }

    @Test
    fun illustratorPicker() = shoot("illustrator-picker") {
        waitForText("An illustrator")
        onNodeWithText("An illustrator").performClick()
        waitForText("Cy Sample")
    }

    @Test
    fun ask() = shoot("ask", given = { catchBulbasaur() }) {
        waitForText("Bulbasaur")
        onNode(hasSetTextAction()).performTextInput("how many fire cards do I have")
        onNodeWithText("Ask").performClick()
        // Asked, and answered by the rules-only model: the answer, not the empty screen.
        waitForText("how many fire cards do I have")
        onNodeWithContentDescription("Ask").performClick()
        waitForText("0 ms")
    }

    @Test
    fun about() = shoot("about") {
        waitForText("What do you want to track?")
        onNodeWithContentDescription("About").performClick()
        waitForText("Appearance")
    }

    @Test
    fun challengeMenu() = shoot("challenge-menu", given = { trackExpedition() }) {
        waitForText("Already collecting this set?")
        openMenuItem("Start fresh")
    }

    @Test
    fun startFreshDialog() = shoot("start-fresh-dialog", given = { catchBulbasaur() }) {
        waitForText("Bulbasaur")
        openMenuItem("Start fresh").performClick()
        waitForText("Start the Dex Challenge fresh?")
    }

    /**
     * The Undo message over an empty Dex Challenge, after removing a set from home: the Undo once covered "Add a card by
     * name" there (581d678).
     */
    @Test
    fun removedFromHome() = shoot("removed-from-home", given = { challenges().startDexChallenge(); trackExpedition() }) {
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        onNodeWithText(FixtureCatalogue.EXPEDITION_NAME).performClick()
        waitForDescription("More")
        openMenuItem("Remove from home").performClick()
        waitForText("${FixtureCatalogue.EXPEDITION_NAME} removed from home. Your progress stays.")
        waitForText("Add a card by name") // the screen under it, whose data arrives on Room's threads
    }

    /** A set just after a bulk tick: the note, the ticked rows and the Undo message, all at once. */
    @Test
    fun afterTickInBulk() = shoot("after-tick-in-bulk", given = { trackExpedition() }) {
        waitForText("Already collecting this set?")
        onNodeWithText("Tick in bulk").performClick()
        waitForText("What do you already have?")
        onNodeWithText("Commons").performClick()
        onNodeWithText("Tick 5 cards").performClick()
        waitForText("Untick any you don't have")
        waitForText("Ticked 5 cards")
    }

    private fun ComposeUiTest.atHome() {
        waitForText("Dex Challenge")
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
    }

    private fun ComposeUiTest.openSetPicker() {
        waitForText("A set")
        onNodeWithText("A set").performClick()
        waitForText("Modern Fixtures")
    }

    private fun ComposeUiTest.openLevelStep() {
        openSetPicker()
        onNodeWithText("Modern Fixtures").performClick()
        waitForText(FixtureCatalogue.EXPEDITION_NAME)
        onNodeWithText(FixtureCatalogue.EXPEDITION_NAME).performClick()
        waitForText("How do you want to collect it?")
    }

    /**
     * Pictures the screen [goTo] reaches, from the data [given] sets up: on the phone in light and dark, then on
     * each of [sizes] in light. Each picture is a fresh run of the app.
     */
    private fun shoot(
        name: String,
        given: suspend Koin.() -> Unit = {},
        sizes: List<TestScreen> = emptyList(),
        goTo: suspend ComposeUiTest.() -> Unit,
    ) {
        val runs = listOf(Phone to Appearance.Light, Phone to Appearance.Dark) + sizes.map { it to Appearance.Light }
        for ((screen, appearance) in runs) {
            runAppTest(screen = screen, appearance = appearance, given = given) {
                goTo()
                val size = screen.name.takeIf { screen != Phone }
                screenshot(listOfNotNull(name, size, appearance.name.lowercase()).joinToString("-"))
                // What a screen reader hears doesn't change with the theme or the size: once, on the phone.
                if (screen == Phone && appearance == Appearance.Light) screenReaderGolden(name)
            }
        }
    }

    private companion object {
        /** The other sizes and the largest text, for the screens most people see most. */
        val Matrix = listOf(SmallPhone, LargePhone, Landscape, Tablet, Phone.withText(200))
    }
}
