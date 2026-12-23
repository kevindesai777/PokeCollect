package com.pixel.pokecollect.screenshots

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pixel.pokecollect.model.DeliveryState
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.screens.FakeDelivery
import com.pixel.pokecollect.screens.LateGemma
import com.pixel.pokecollect.screens.ScreenTest
import com.pixel.pokecollect.screens.catchBulbasaur
import com.pixel.pokecollect.screens.openAskFromTheList
import com.pixel.pokecollect.screens.waitForText
import com.pixel.pokecollect.settings.Appearance
import com.pixel.pokecollect.ui.DownloadConfirmation
import com.pixel.pokecollect.ui.StoreAnswer
import org.koin.dsl.module
import kotlin.test.Test

/** Ask on Android while Google Play holds the model's download for Wi-Fi (see [AppScreenshotTest] for the pictures). */
@OptIn(ExperimentalTestApi::class)
class ModelDownloadScreenshotTest : ScreenTest() {
    override val delivery = FakeDelivery()

    @Test
    fun waitingForWifi() = shoot("ask-waiting-for-wifi") { waitForText("Download now") }

    @Test
    fun theQuestionDidNotOpen() = shoot("ask-question-did-not-open") {
        waitForText("Download now")
        onNodeWithText("Download now").performClick()
        waitForText("Try again")
    }

    /** A question before the model: the download stays, and says what it's for. */
    @Test
    fun theQuestionNeedsTheModel() = shoot("ask-question-needs-the-model", "Which Gen 3 cards am I still missing?") {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText("Your question needs Gemma 3 1B first.")
    }

    @Test
    fun answeredBeforeTheModel() = shoot("ask-answered-before-the-model", "how many cards are in gen 8") {
        waitForText("Download now")
        onNodeWithContentDescription("Ask").performClick()
        waitForText("no model needed")
        waitForText("Download now")
    }

    private fun shoot(name: String, question: String = "how many fire cards do I have", goTo: ComposeUiTest.() -> Unit) {
        for (appearance in listOf(Appearance.Light, Appearance.Dark)) {
            runAppTest(
                appearance = appearance,
                given = {
                    delivery.state.value = DeliveryState.WaitingForWifi(totalBytes = 584_417_280)
                    loadModules(
                        listOf(
                            module {
                                single { StoreAnswer(DownloadConfirmation.NotShown) }
                                single<LocalModel> { LateGemma(delivery) }
                            },
                        ),
                    )
                    catchBulbasaur()
                },
            ) {
                openAskFromTheList(question)
                goTo()
                screenshot("$name-${appearance.name.lowercase()}")
                if (appearance == Appearance.Light) screenReaderGolden(name)
            }
        }
    }
}
