package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.pixel.pokecollect.model.DeliveryState
import com.pixel.pokecollect.model.DownloadProblem
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.voice.MicrophoneAnswer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import org.koin.core.Koin
import org.koin.dsl.module

/**
 * What Ask can be showing, against the ways in and out of it (Kevin, 2026-12-22: "one pass", after one bug at a time).
 * Each test is one way, tried from every one of the [states], and says which of them went wrong. Whatever was on screen,
 * afterwards a question can be asked and is answered: Ask never gets stuck. A new state belongs in the list.
 *
 * On the JVM only: it's shared code, and the iOS simulator takes more than a minute for it. [AskInAndOutTest] has what's
 * worth running there too.
 */
@OptIn(ExperimentalTestApi::class)
class AskStatesTest : ScreenTest() {
    override val speech = FakeSpeech()
    override val delivery = FakeDelivery()
    private val model = FakeModel()
    private val microphone = MicrophoneAnswer(granted = true)

    private class AskState(
        val name: String,
        /** What only this state has on screen. */
        val sign: String?,
        /** What's there after going back and opening Ask with nothing typed, once the model is done. */
        val remembered: String?,
        /** Thinking or listening: a new question has to wait, or come from the list. */
        val busy: Boolean = false,
        /** What's in the field: text that must outlive the app. Null while there's nothing, or it isn't there yet. */
        val field: String? = null,
        /** What's there after the app was away for a while, if that's not [sign]. */
        val afterAway: String? = sign,
        /** Before the app starts. */
        val setUp: Koin.() -> Unit = {},
        /** What Ask was waiting for happens: the last words, the model's answer, or the model itself. */
        val meanwhile: () -> Unit = {},
        /** From the Dex Challenge's list to this state. */
        val reach: ComposeUiTest.() -> Unit,
    )

    private val states = listOf(
        AskState("nothing asked", sign = null, remembered = null) { openAsk() },
        AskState("thinking", Thinking, remembered = FireAnswer, busy = true, field = Fire, meanwhile = { model.done.complete(Unit) }) {
            model.fire = FakeModel.Fire.Waits
            openAsk()
            ask(Fire)
        },
        AskState("thinking about what was said", Thinking, FireAnswer, busy = true, field = Fire, meanwhile = { model.done.complete(Unit) }) {
            model.fire = FakeModel.Fire.Waits
            openAsk()
            onNodeWithContentDescription("Speak").performClick()
            say(Fire)
        },
        AskState("listening, nothing said yet", Listening, remembered = null, busy = true, afterAway = NothingHeard) { openWithTheMic() },
        AskState("listening, cards said", Listening, remembered = null, busy = true, afterAway = MarkTwo) {
            openWithTheMic()
            speech.hear(Cards)
            waitFor(Cards)
        },
        AskState("done talking, the last words still coming", Listening, FireAnswer, busy = true, meanwhile = { speech.finish() }) {
            openWithTheMic()
            speech.slowToFinish = true
            say(Fire)
            waitUntil("the microphone off", Patience) { !speech.listening }
            speech.slowToFinish = false
        },
        AskState("answered", FireAnswer, FireAnswer, field = Fire) {
            openAsk()
            ask(Fire)
        },
        AskState("answered with a list", FireAnswer, FireAnswer, field = "show me the fire cards") {
            openAsk()
            ask("show me the fire cards")
        },
        AskState("cards to mark", MarkTwo, MarkTwo, field = Cards) {
            openAsk()
            ask(Cards)
        },
        AskState("cards marked", Marked, Marked, field = Cards) {
            openAsk()
            ask(Cards)
            waitFor(MarkTwo)
            onNodeWithText(MarkTwo).performClick()
        },
        AskState("not understood", NotUnderstood, NotUnderstood, field = Fire) {
            model.fire = FakeModel.Fire.Nonsense
            openAsk()
            ask(Fire)
        },
        AskState("nothing heard", NothingHeard, NothingHeard) {
            openWithTheMic()
            speech.stop()
        },
        AskState("the recognizer failed", MicBroke, MicBroke, field = Cards) {
            openWithTheMic()
            speech.hear(Cards)
            waitFor(Cards)
            speech.fail(MicBroke)
        },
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
        AskState(
            "the store not answering",
            NeedsTheModel,
            remembered = null,
            field = Fire,
            setUp = {
                delivery.state.value = DeliveryState.Checking
                loadModules(listOf(module { single<LocalModel> { LateGemma(delivery) } }))
            },
            meanwhile = { delivery.state.value = DeliveryState.Delivered },
        ) {
            val before = delivery.requests
            openAsk()
            waitUntil("the store asked", Patience) { delivery.requests > before }
            delivery.state.value = DeliveryState.Failed("Google Play isn't answering.", DownloadProblem.NoAnswer)
            ask(Fire)
        },
        AskState("microphone refused", MicDenied, MicDenied) {
            microphone.granted = false
            openAsk()
            onNodeWithContentDescription("Speak").performClick()
        },
        AskState("microphone refused, over an answer", MicDenied, MicDenied) {
            microphone.granted = false
            openAsk()
            ask(Fire)
            waitFor(FireAnswer)
            onNodeWithContentDescription("Speak").performClick()
        },
    )

    @Test
    fun aNewQuestionFromTheList() = fromEveryState { state ->
        backToTheList()
        openAskFromTheList(Water)
        waitForNothingFromBefore()
        assertField(Water)
        state.meanwhile()
        assertNothingFromBefore(late = state.busy)
        onNodeWithContentDescription("Ask").performClick()
        waitFor(WaterAnswer)
        assertField(Water)
    }

    @Test
    fun theMicFromTheList() = fromEveryState { state ->
        backToTheList()
        microphone.granted = true // in the phone's Settings
        onNodeWithContentDescription("Say your cards").performClick()
        waitFor(Listening)
        waitForNothingFromBefore(except = Listening)
        state.meanwhile()
        assertNothingFromBefore(except = Listening, late = state.busy)
        say(Water)
        waitFor(WaterAnswer)
        assertField(Water)
    }

    @Test
    fun backAndInAgainWithNothingTyped() = fromEveryState { state ->
        backToTheList()
        assertEquals(false, speech.listening, "the microphone, after leaving")
        state.meanwhile()
        openAsk()
        if (state.remembered != null) waitFor(state.remembered) else waitForNothingFromBefore()
        stillWorks(state)
    }

    @Test
    fun turningThePhone() = fromEveryState { state ->
        val listening = speech.listening
        turnThePhone()
        state.sign?.let { waitFor(it) }
        if (listening) {
            // Longer than the microphone stays on when nobody sees the app.
            val turned = TimeSource.Monotonic.markNow()
            waitUntil("a while after turning", Patience) {
                assertTrue(speech.listening, "the microphone, after turning")
                turned.elapsedNow() > 2_500.milliseconds
            }
            say(Water)
            waitFor(WaterAnswer)
        } else if (state.busy) {
            state.meanwhile()
            waitFor(state.remembered!!)
        }
        stillWorks(state, state.field)
    }

    @Test
    fun awayFromTheAppAndBack() = fromEveryState { state ->
        leaveTheApp()
        // Not right away, which would be while the phone turns too.
        waitUntil("the microphone off", Patience) { !speech.listening }
        comeBack()
        state.afterAway?.let { waitFor(it) }
        state.meanwhile()
        if (state.busy) state.remembered?.let { waitFor(it) }
        stillWorks(state, state.field)
    }

    @Test
    fun theAppEndedWhileAway() = fromEveryState { state ->
        endTheApp()
        state.meanwhile()
        waitForNothingFromBefore()
        stillWorks(state, state.field)
    }

    @Test
    fun anotherQuestionRightHere() = fromEveryState(states.filter { !it.busy }) { state ->
        state.meanwhile()
        ask(Water)
        waitFor(WaterAnswer)
        assertNothingFromBefore()
    }

    @Test
    fun theMicRightHere() = fromEveryState(states.filter { !it.busy }) { state ->
        state.meanwhile()
        microphone.granted = true
        onNodeWithContentDescription("Speak").performClick()
        waitFor(Listening)
        assertNothingFromBefore(except = Listening)
        say(Water)
        waitFor(WaterAnswer)
        assertNothingFromBefore()
    }

    /** Runs [way] from each of [from], in a fresh app each time, and fails with every state it went wrong from. */
    private fun fromEveryState(from: List<AskState> = states, way: ComposeUiTest.(AskState) -> Unit) {
        val problems = from.mapNotNull { state ->
            runCatching {
                model.reset()
                speech.reset()
                delivery.state.value = DeliveryState.Delivered
                microphone.granted = true
                runAppTest(
                    given = {
                        loadModules(listOf(module { single<LocalModel> { this@AskStatesTest.model }; single { microphone } }))
                        state.setUp(this)
                        catchBulbasaur()
                    },
                ) {
                    waitForText("Bulbasaur")
                    state.reach(this)
                    state.sign?.let { waitFor(it) }
                    waitForIdle()
                    assertEquals(emptyList(), leftOver(except = state.sign), "on screen together with it")
                    way(state)
                }
            }.exceptionOrNull()?.let { "- ${state.name}: ${it.message?.lines()?.take(2)?.joinToString(" ")}" }
        }
        if (problems.isNotEmpty()) fail("Went wrong from ${problems.size} of ${from.size}:\n${problems.joinToString("\n")}")
    }

    private fun ComposeUiTest.openAsk() {
        waitForText("Bulbasaur")
        onNodeWithText("Ask").performClick()
        waitForDescription("Speak")
        waitForIdle()
    }

    private fun ComposeUiTest.openWithTheMic() {
        onNodeWithContentDescription("Say your cards").performClick()
        waitFor(Listening)
        waitUntil("the microphone on", Patience) { speech.listening } // it reads the cards' names first
    }

    private fun ComposeUiTest.ask(question: String) {
        onNode(hasSetTextAction()).performTextReplacement(question)
        onNodeWithContentDescription("Ask").performClick()
    }

    /** Says it, then taps Done. */
    private fun ComposeUiTest.say(words: String) {
        waitUntil("the microphone on", Patience) { speech.listening }
        speech.hear(words)
        waitFor(words)
        onNodeWithContentDescription("Done").performClick()
    }

    private fun ComposeUiTest.backToTheList() {
        onNodeWithContentDescription("Back").performClick()
        waitForDescription("Say your cards")
        waitForIdle()
    }

    /** Whatever was on screen, once it's done a question is answered. Until then [field] is what's in the field. */
    private fun ComposeUiTest.stillWorks(state: AskState, field: String? = null) {
        state.meanwhile()
        waitUntil("Ask can be used", Patience) { shown(Thinking) == 0 && shown(Listening) == 0 }
        field?.let { assertField(it) }
        waitForIdle()
        ask(Water)
        waitFor(WaterAnswer)
    }

    private fun ComposeUiTest.assertField(text: String) {
        waitForIdle()
        onNode(hasSetTextAction()).assert(hasText(text))
    }

    private fun ComposeUiTest.shown(part: String) = onAllNodesWithText(part, substring = true).fetchSemanticsNodes().size

    private fun ComposeUiTest.waitFor(part: String) = waitOrSay("“$part” on screen", Patience) { shown(part) > 0 }

    private fun ComposeUiTest.leftOver(except: String?) = (AllSigns - except).filterNotNull().filter { shown(it) > 0 }

    private fun ComposeUiTest.waitForNothingFromBefore(except: String? = null) {
        waitForDescription(if (except == Listening) "Done" else "Speak")
        waitOrSay("nothing from before", Patience) { leftOver(except).isEmpty() }
    }

    /** Not in a moment either, for a [late] answer: it's read from the database first. */
    private fun ComposeUiTest.assertNothingFromBefore(except: String? = null, late: Boolean = false) {
        val start = TimeSource.Monotonic.markNow()
        waitUntil("a moment", Patience) {
            assertEquals(emptyList(), leftOver(except), "still on screen")
            !late || start.elapsedNow() > 500.milliseconds
        }
    }

    private companion object {
        const val Patience = 4_000L
        const val Fire = "how many fire cards do I have"
        const val Water = "how many water cards do I have"
        const val Cards = "pikachu, charizard"

        const val FireAnswer = "Fire-type cards"
        const val WaterAnswer = "Water-type cards"
        const val Thinking = "is thinking…"
        const val Listening = "LISTENING"
        const val MarkTwo = "Mark 2 caught"
        const val Marked = "2 cards added to your collection."
        const val NotUnderstood = "Model output is not a valid query"
        const val NothingHeard = "Didn't hear anything."
        const val MicBroke = "The microphone isn't working."
        const val NeedsTheModel = "Your question needs"
        const val MicDenied = "PokeCollect needs the microphone to hear you."
        val AllSigns = listOf(FireAnswer, Thinking, Listening, MarkTwo, Marked, NotUnderstood, NothingHeard, MicBroke, NeedsTheModel, MicDenied)
    }
}
