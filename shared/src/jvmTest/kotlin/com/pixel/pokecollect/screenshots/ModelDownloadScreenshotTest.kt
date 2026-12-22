package com.pixel.pokecollect.screenshots

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pixel.pokecollect.model.DeliveryState
import com.pixel.pokecollect.screens.FakeDelivery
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

    private fun shoot(name: String, goTo: ComposeUiTest.() -> Unit) {
        for (appearance in listOf(Appearance.Light, Appearance.Dark)) {
            runAppTest(
                appearance = appearance,
                given = {
                    delivery.state.value = DeliveryState.WaitingForWifi(totalBytes = 584_417_280)
                    loadModules(listOf(module { single { StoreAnswer(DownloadConfirmation.NotShown) } }))
                    catchBulbasaur()
                },
            ) {
                openAskFromTheList()
                goTo()
                screenshot("$name-${appearance.name.lowercase()}")
                if (appearance == Appearance.Light) screenReaderGolden(name)
            }
        }
    }
}
