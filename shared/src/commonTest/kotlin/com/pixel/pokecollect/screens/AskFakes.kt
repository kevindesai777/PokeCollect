package com.pixel.pokecollect.screens

import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.model.ModelUnavailableException
import com.pixel.pokecollect.query.RulesOnlyModel
import com.pixel.pokecollect.voice.SpeechToText
import com.pixel.pokecollect.voice.SpeechUnavailableException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlin.concurrent.Volatile

/** The person's voice, in a test's hands. */
class FakeSpeech : SpeechToText {
    override val displayName = "a test's voice"

    @Volatile
    private var words: SendChannel<String>? = null

    /** Stopped, with the last words still being recognized. */
    @Volatile
    private var finishing: SendChannel<String>? = null

    /** Whether the microphone is on. */
    val listening get() = words != null

    /** The last words take until [finish], as they can on a phone. Else they're there right away. */
    var slowToFinish = false

    fun reset() {
        words = null
        finishing = null
        slowToFinish = false
    }

    override fun listen(phrases: List<String>) = callbackFlow {
        words = channel
        awaitClose { if (words === channel) words = null }
    }

    /** The whole transcript so far, as a recognizer gives it. */
    fun hear(transcript: String) {
        checkNotNull(words) { "the microphone is off" }.trySend(transcript)
    }

    fun fail(reason: String) {
        words?.close(SpeechUnavailableException(reason))
    }

    override fun stop() {
        finishing = words ?: return
        words = null
        if (!slowToFinish) finish()
    }

    fun finish() {
        finishing?.close()
        finishing = null
    }
}

/** Answers like [RulesOnlyModel], except about [fire]. */
class FakeModel : LocalModel {
    enum class Fire { Answers, Waits, Nonsense }

    private val rules = RulesOnlyModel()
    override val displayName get() = rules.displayName
    var fire = Fire.Answers

    /** What [Fire.Waits] waits for. */
    var done = CompletableDeferred<Unit>()
        private set

    /** Why it can't be used, as an iPhone says with Apple Intelligence off. */
    var unavailable: String? = null

    fun reset() {
        unavailable = null
        fire = Fire.Answers
        done = CompletableDeferred()
    }

    override suspend fun load() {
        unavailable?.let { throw ModelUnavailableException(it) }
    }

    override suspend fun generateJson(instructions: String, input: String, jsonSchema: String): String {
        load()
        if ("fire" in input) {
            when (fire) {
                Fire.Answers -> Unit
                Fire.Waits -> done.await()
                Fire.Nonsense -> return "fire!"
            }
        }
        return rules.generateJson(instructions, input, jsonSchema)
    }
}
