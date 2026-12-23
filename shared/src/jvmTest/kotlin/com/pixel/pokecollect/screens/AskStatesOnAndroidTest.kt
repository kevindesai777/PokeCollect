package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.pixel.pokecollect.model.DeliveryState
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.voice.MicrophoneAnswer
import org.koin.core.Koin
import org.koin.dsl.module

/** [AskStatesTest]'s ways in and out, from what only Android has: a model still on its way, and its own microphone question. */
@OptIn(ExperimentalTestApi::class)
class AskStatesOnAndroidTest : AskStatesTest() {
    override val delivery = FakeDelivery()
    private val microphone = MicrophoneAnswer(granted = true)

    override val states = listOf(
        AskState(
            "waiting for the model",
            NeedsTheModel,
            remembered = null,
            field = Fire,
            setUp = {
                delivery.state.value = DeliveryState.WaitingForWifi(totalBytes = 584_417_280)
                loadModules(listOf(module { single<LocalModel> { LateGemma(delivery) } }))
            },
            meanwhile = { delivery.state.value = DeliveryState.Delivered },
        ) {
            openAsk()
            ask(Fire)
        },
        AskState("microphone refused", MicDenied, MicDenied, setUp = { refuse() }) {
            openAsk()
            onNodeWithContentDescription("Speak").performClick()
        },
        AskState("microphone refused, over an answer", MicDenied, MicDenied, setUp = { refuse() }) {
            openAsk()
            ask(Fire)
            waitFor(FireAnswer)
            onNodeWithContentDescription("Speak").performClick()
        },
    )

    override fun allowTheMicrophone() {
        microphone.granted = true
    }

    private fun Koin.refuse() {
        delivery.state.value = DeliveryState.Delivered
        microphone.granted = false
        loadModules(listOf(module { single { microphone } }))
    }
}
