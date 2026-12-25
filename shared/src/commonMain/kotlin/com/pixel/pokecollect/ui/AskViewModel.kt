package com.pixel.pokecollect.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.CatchSource
import com.pixel.pokecollect.analytics.DownloadStep
import com.pixel.pokecollect.analytics.InputMethod
import com.pixel.pokecollect.analytics.QuestionResult
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.CollectionRepository
import com.pixel.pokecollect.data.PokemonWithCollection
import com.pixel.pokecollect.model.DeliveryState
import com.pixel.pokecollect.model.DownloadProblem
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.model.ModelDelivery
import com.pixel.pokecollect.model.ModelUnavailableException
import com.pixel.pokecollect.query.CollectionQuery
import com.pixel.pokecollect.query.InvalidQueryException
import com.pixel.pokecollect.query.PlannedQuery
import com.pixel.pokecollect.query.QueryPlanner
import com.pixel.pokecollect.query.RequestKind
import com.pixel.pokecollect.query.RequestRouter
import com.pixel.pokecollect.settings.SettingsRepository
import com.pixel.pokecollect.voice.CardMatcher
import com.pixel.pokecollect.voice.CardName
import com.pixel.pokecollect.voice.CardResolver
import com.pixel.pokecollect.voice.HeardCard
import com.pixel.pokecollect.voice.PickedBy
import com.pixel.pokecollect.voice.SpeechToText
import com.pixel.pokecollect.voice.VoiceResolution
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

sealed interface ModelStatus {
    data object Loading : ModelStatus
    data object Ready : ModelStatus
    data class Unavailable(val reason: String) : ModelStatus
}

data class AskAnswer(
    val planned: PlannedQuery,
    val results: List<PokemonWithCollection>,
    /** Sentence built by Kotlin from SQL counts. The model never produces a number. */
    val summary: String,
)

data class AskFailure(val question: String, val message: String, val rawOutput: String?)

/** One name in a list of cards: the card it became, what was heard or typed, and the person's choice. */
data class HeardItem(
    val heard: String,
    /** Null when nothing fit; the person can pick one of the [alternatives]. */
    val entry: PokemonWithCollection?,
    val alternatives: List<PokemonWithCollection>,
    val pickedBy: PickedBy,
    val needsCheck: Boolean,
    val selected: Boolean,
)

/** Cards found in the input, waiting for "Mark N caught". */
data class HeardCards(
    val items: List<HeardItem>,
    /** Null when every name was clear by spelling and the model wasn't asked. */
    val modelLatency: Duration?,
    val rawOutput: String?,
    val modelError: String?,
) {
    val selectedCount: Int get() = items.count { it.selected && it.entry != null }
}

data class AskUiState(
    val modelName: String,
    /** Android: the model is still on its way from Google Play until this is [DeliveryState.Delivered]. */
    val delivery: DeliveryState = DeliveryState.Checking,
    /** The download's own button was tapped: the store is being asked, or its question didn't open. */
    val storeQuestion: StoreQuestion = StoreQuestion.None,
    val modelStatus: ModelStatus = ModelStatus.Loading,
    /** The live transcript while the microphone is on; null when it's off. */
    val listening: String? = null,
    val recognizerName: String = "",
    /**
     * What was last typed or said, or came from the list's search bar and isn't sent until the person sends it. The text
     * field shows it, so a misheard word can be fixed and sent again.
     */
    val input: String = "",
    val thinking: Boolean = false,
    val answer: AskAnswer? = null,
    val cards: HeardCards? = null,
    /** How many cards the last "Mark caught" saved. */
    val marked: Int? = null,
    val failure: AskFailure? = null,
    /** Asked before the model was here: [input] needs it. The download stays on screen, and the question in the field. */
    val needsModel: Boolean = false,
) {
    /** Android: the model is still coming from Google Play. */
    val gettingModel: Boolean get() = delivery != DeliveryState.Delivered && modelStatus == ModelStatus.Loading

    /** What was asked or said has something to show: an answer, cards, or why there's neither. */
    val hasResult: Boolean get() = answer != null || cards != null || failure != null || marked != null

    /** This state once [AskViewModel.startOver] has happened: the same model and download, and nothing asked yet. */
    fun startedOver(draft: String) = copy(
        listening = null,
        input = draft,
        thinking = false,
        answer = null,
        cards = null,
        marked = null,
        failure = null,
        needsModel = false,
    )
}

/** A heard name and what the person has made of it so far. */
private data class Pick(val heard: HeardCard, val card: CardName?, val selected: Boolean)

private data class CardsFound(val resolution: VoiceResolution, val picks: List<Pick>, val input: InputMethod)

internal fun DownloadConfirmation.step(): DownloadStep = when (this) {
    DownloadConfirmation.Accepted -> DownloadStep.DialogAccepted
    DownloadConfirmation.Declined -> DownloadStep.DialogDeclined
    DownloadConfirmation.NotShown -> DownloadStep.DialogNotShown
}

/** Everything on screen except the answer, which follows the database live. */
private data class Session(
    val listening: String? = null,
    val input: String = "",
    val thinking: Boolean = false,
    val cards: CardsFound? = null,
    val marked: Int? = null,
    val failure: AskFailure? = null,
    val needsModel: Boolean = false,
)

/**
 * One screen for questions and for adding cards, typed or said. [RequestRouter] decides which: a
 * question goes to [QueryPlanner] and SQLite; a list of names goes to [CardResolver] and waits for
 * the person to confirm.
 */
class AskViewModel(
    private val planner: QueryPlanner,
    private val resolver: CardResolver,
    private val repository: CollectionRepository,
    private val model: LocalModel,
    private val delivery: ModelDelivery,
    private val speech: SpeechToText,
    private val analytics: Analytics,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val modelStatus = MutableStateFlow<ModelStatus>(ModelStatus.Loading)
    private val storeQuestion = MutableStateFlow(StoreQuestion.None)
    private val session = MutableStateFlow(Session())
    private val planned = MutableStateFlow<PlannedQuery?>(null)
    private var listeningJob: Job? = null

    /** The recognizer's part of [listeningJob]: without it, what was said so far is all there is. */
    private var hearing: Job? = null

    /** The stop button was tapped: the last words are still being recognized, and then it's handled. */
    private var doneTalking = false

    /** The request on screen. One that was still running at [startOver] isn't, so what it comes to isn't shown. */
    private var current: Any? = null

    /** While nobody sees the screen: since when, and the wait before the microphone goes off. */
    private var unseen: Pair<TimeMark, Job>? = null
    private var loading: Job? = null
    private var cardNames: List<CardName>? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val answer = planned.flatMapLatest { p ->
        if (p == null) {
            flowOf(null)
        } else {
            // Two live SQL queries: the matches, and the same scope ignoring caught (for "of N").
            combine(
                repository.observeMatching(p.query),
                repository.observeMatching(p.query.copy(caught = null)),
            ) { matches, scope -> AskAnswer(p, matches, summarize(p.query, matches.size, scope.size)) }
        }
    }

    val uiState: StateFlow<AskUiState> =
        combine(
            combine(delivery.state, storeQuestion, ::Pair),
            modelStatus,
            session,
            answer,
            repository.observeCollection(),
        ) { (delivered, question), status, s, currentAnswer, collection ->
            AskUiState(
                modelName = model.displayName,
                delivery = delivered,
                storeQuestion = question,
                modelStatus = status,
                listening = s.listening,
                recognizerName = speech.displayName,
                input = s.input,
                thinking = s.thinking,
                answer = currentAnswer,
                cards = s.cards?.toUi(collection),
                marked = s.marked,
                failure = s.failure,
                needsModel = s.needsModel,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AskUiState(model.displayName))

    init {
        viewModelScope.launch {
            // "Didn't open" is about the wait it was tapped in: not a later one, once the download has moved on.
            delivery.state.distinctUntilChangedBy { it::class }.drop(1).collect {
                storeQuestion.compareAndSet(StoreQuestion.DidNotOpen, StoreQuestion.None)
            }
        }
        loading = viewModelScope.launch {
            delivery.request()
            delivery.state.first { it == DeliveryState.Delivered }
            loadModel()
        }
        // After asking, which clears a failure that an earlier ViewModel has reported.
        trackDelivery()
    }

    private suspend fun loadModel() {
        modelStatus.value = try {
            model.load()
            // Ready means fast: on Android this creates and primes the conversation the first question uses.
            prepareForQuestions()
            ModelStatus.Ready
        } catch (e: ModelUnavailableException) {
            ModelStatus.Unavailable(e.message ?: "Model unavailable")
        }
    }

    /** The screen is there to be seen: just opened, or back from another app. */
    fun seen() {
        unseen?.let { (since, wait) ->
            // iOS can suspend the app before the wait is over. Then it's over now.
            if (wait.isActive && since.elapsedNow() > OUT_OF_SIGHT) stopListening()
            wait.cancel()
        }
        unseen = null
        // They may be back from turning Apple Intelligence on, as the reason on screen asks.
        val status = modelStatus.value
        if (status is ModelStatus.Unavailable && loading?.isActive != true) {
            loading = viewModelScope.launch {
                loadModel()
                if (modelStatus.value == ModelStatus.Ready) {
                    // The question that got the reason for an answer can be asked again.
                    session.update { if (it.failure?.message == status.reason) it.copy(failure = null, needsModel = true) else it }
                }
            }
        }
    }

    /**
     * Nobody sees the screen. The microphone doesn't stay on for that, but what was said so far is kept and handled, as if
     * they'd tapped the stop button. Not right away: while the phone turns, there's no screen for a moment either.
     */
    fun unseen() {
        if (listeningJob?.isActive != true) return
        unseen = TimeSource.Monotonic.markNow() to viewModelScope.launch {
            delay(OUT_OF_SIGHT)
            stopListening()
        }
    }

    /** After a failed download: ask Google Play again. */
    fun retryDownload() = delivery.request()

    /**
     * The download's own button was tapped: "Download now", or "Continue" ("Try again" when the question didn't open).
     * False when there's nothing to open: the store is being asked already (a quick second tap), or the download moved on.
     */
    fun downloadConfirmTapped(): Boolean {
        if (storeQuestion.value == StoreQuestion.Asking) return false
        // What's on screen, not where the download has got to since: that's the button they tapped.
        val step = when (uiState.value.delivery) {
            is DeliveryState.WaitingForWifi -> DownloadStep.MobileDataTapped
            DeliveryState.NeedsConfirmation -> DownloadStep.ContinueTapped
            else -> return false
        }
        storeQuestion.value = StoreQuestion.Asking
        analytics.track(AnalyticsEvent.ModelDownload(step))
        return true
    }

    /** What became of the store's dialog after that tap. */
    fun downloadConfirmed(result: DownloadConfirmation) {
        val waiting = delivery.state.value.let { it is DeliveryState.WaitingForWifi || it == DeliveryState.NeedsConfirmation }
        // While the store was asked again, the download went on by itself (Wi-Fi came back) or failed, which says why.
        val movedOn = result == DownloadConfirmation.NotShown && !waiting
        storeQuestion.value = if (result == DownloadConfirmation.NotShown && waiting) StoreQuestion.DidNotOpen else StoreQuestion.None
        if (!movedOn) analytics.track(AnalyticsEvent.ModelDownload(result.step()))
    }

    /** The screen that was asking the store is gone, so nothing may come of it. A dialog that's already open still answers. */
    fun storeQuestionGone() {
        storeQuestion.compareAndSet(StoreQuestion.Asking, StoreQuestion.None)
    }

    /** Typed, tapped (a suggestion) or said: the same words are handled the same way. */
    fun ask(text: String) {
        val input = text.trim()
        if (input.isEmpty() || session.value.thinking || listeningJob?.isActive == true) return
        viewModelScope.launch { handle(input, InputMethod.Typed) }
    }

    fun startListening() {
        if (listeningJob?.isActive == true || session.value.thinking) return
        planned.value = null
        session.value = Session(listening = "")
        doneTalking = false
        listeningJob = viewModelScope.launch {
            var transcript = ""
            try {
                val phrases = cardNames().flatMap { CardMatcher.spokenForms(it.name) }.distinct()
                coroutineScope {
                    hearing = launch {
                        speech.listen(phrases).collect {
                            transcript = it
                            session.update { s -> s.copy(listening = it) }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                session.value = Session(input = transcript, failure = AskFailure(transcript, e.message ?: e::class.simpleName.orEmpty(), null))
                return@launch
            }
            if (transcript.isBlank()) {
                session.value = Session(failure = AskFailure("", "Didn't hear anything. Tap the mic and try again.", null))
            } else {
                listeningJob = null // done talking: from here on it's like a typed one, which leaving doesn't stop
                handle(transcript, InputMethod.Voice)
            }
        }
    }

    /** Done talking: what was just said is still recognized, then it's handled like typed input. */
    fun stopListening() {
        doneTalking = true
        speech.stop()
        val job = listeningJob ?: return
        viewModelScope.launch {
            delay(LAST_WORDS)
            // The recognizer never said it was done. What it heard until now is handled, rather than listening forever.
            if (listeningJob === job) hearing?.cancel()
        }
    }

    /** Leaving the screen: the microphone goes off, and what was being said isn't handled, unless they were done talking. */
    fun leave() {
        if (!doneTalking) {
            listeningJob?.cancel()
            session.update { it.copy(listening = null) }
        }
        session.update { it.copy(needsModel = false) }
        storeQuestion.value = StoreQuestion.None
    }

    /**
     * Opened with a new question, the [draft] (empty when it's about to be said): the last one and its answer go. If it's
     * still being answered, that goes on by itself (Gemma can't stop halfway, and gets the next conversation ready when
     * it's done), but nothing of it is shown.
     */
    fun startOver(draft: String) {
        listeningJob?.cancel()
        listeningJob = null
        current = null
        planned.value = null
        session.value = Session(input = draft)
    }

    fun microphoneDenied() {
        startOver("")
        session.value = Session(failure = AskFailure("", "PokeCollect needs the microphone to hear you. Allow it in Settings, then try again.", null))
    }

    fun toggleCard(index: Int) = updatePick(index) { it.copy(selected = !it.selected) }

    /** The person picked a different card for a heard name. */
    fun chooseCard(index: Int, cardId: Int) = updatePick(index) { pick ->
        pick.copy(card = pick.heard.alternatives.first { it.id == cardId }, selected = true)
    }

    fun markCaught() {
        val found = session.value.cards ?: return
        val ids = found.picks.filter { it.selected }.mapNotNull { it.card?.id }.distinct()
        // Right away, so a second tap finds nothing left to mark.
        session.update { it.copy(cards = null, marked = ids.size) }
        viewModelScope.launch { repository.markCaught(ids) }
        if (ids.isNotEmpty()) {
            analytics.track(
                AnalyticsEvent.CardsCaught(
                    ChallengeKind.Dex,
                    source = if (found.input == InputMethod.Voice) CatchSource.Voice else CatchSource.Typed,
                    count = ids.size,
                    changed = found.picks.count { it.selected && it.card != it.heard.card },
                    dropped = found.picks.count { !it.selected && it.heard.card != null },
                ),
            )
        }
    }

    fun setCaught(pokemonId: Int, caught: Boolean) {
        viewModelScope.launch { repository.setCaught(pokemonId, caught) }
        if (caught) analytics.track(AnalyticsEvent.CardsCaught(ChallengeKind.Dex, CatchSource.Answer, count = 1))
    }

    private suspend fun handle(input: String, method: InputMethod) {
        val request = Any()
        current = request
        fun show(change: (Session) -> Session) {
            if (current === request) session.update(change)
        }
        planned.value = null
        session.value = Session(input = input, thinking = true)
        var asking = false
        try {
            val cards = cardNames()
            val catalog = repository.catalog()
            when (RequestRouter.kind(input, resolver.mentions(input, cards), catalog)) {
                RequestKind.QUESTION -> {
                    asking = true
                    val plan = planner.plan(input, catalog)
                    if (current === request) planned.value = plan
                    analytics.track(
                        AnalyticsEvent.QuestionAsked(method, QuestionResult.Answered, plan.usedModel, plan.latency.inWholeMilliseconds),
                    )
                }
                RequestKind.CARDS -> {
                    val resolution = resolver.resolve(input, cards)
                    log(resolution)
                    analytics.track(resolution.heardEvent(method))
                    show {
                        it.copy(cards = CardsFound(resolution, resolution.cards.map { h -> Pick(h, h.card, selected = h.card != null) }, method))
                    }
                    // On Android the model just answered under the names prompt; get the question prompt ready again.
                    if (resolution.rawOutput != null) viewModelScope.launch { prepareForQuestions() }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidQueryException) {
            if (asking) analytics.track(AnalyticsEvent.QuestionAsked(method, QuestionResult.NotUnderstood))
            show { it.copy(failure = AskFailure(input, e.message ?: "Invalid query", e.rawOutput)) }
        } catch (e: Exception) {
            // A model that never loaded (iOS without Apple Intelligence) explains itself better than its generate error.
            val unavailable = modelStatus.value as? ModelStatus.Unavailable
            if (asking) {
                // Not loaded (still on its way, or the download failed) counts as unavailable too.
                val result = if (modelStatus.value != ModelStatus.Ready) QuestionResult.ModelUnavailable else QuestionResult.Failed
                analytics.track(AnalyticsEvent.QuestionAsked(method, result))
            }
            if (e is ModelUnavailableException && modelStatus.value == ModelStatus.Loading) {
                // Still on its way, so nothing failed: an error here would hide the download and its button.
                show { it.copy(needsModel = true) }
            } else {
                val reason = unavailable?.reason ?: e.message ?: e::class.simpleName.orEmpty()
                show { it.copy(failure = AskFailure(input, reason, null)) }
            }
        } finally {
            show { it.copy(thinking = false) }
        }
    }

    /**
     * Android's model download, from the first step that needs one: a model already on the phone sends
     * nothing, unless it arrived while the app was closed, which the next Ask reports. iOS delivers
     * nothing, so it never sends this.
     */
    private fun trackDelivery() = viewModelScope.launch {
        var requested = false
        var unanswered = false
        // One failure after another is news when the reason is: the store hadn't answered, and then it had.
        delivery.state.distinctUntilChangedBy { (it as? DeliveryState.Failed)?.problem ?: it::class }.collect { state ->
            if (state == DeliveryState.Checking) return@collect
            if (state == DeliveryState.Delivered) {
                if (settings.modelDownloadPending) {
                    settings.modelDownloadPending = false
                    analytics.track(AnalyticsEvent.ModelDownload(DownloadStep.Delivered))
                }
                return@collect
            }
            if (!requested) {
                requested = true
                analytics.track(AnalyticsEvent.ModelDownload(DownloadStep.Requested))
                // Not while usage stats are off: no request was recorded, so there's no delivery to report later.
                if (settings.shareUsage.value) settings.modelDownloadPending = true
            }
            val step = when (state) {
                is DeliveryState.WaitingForWifi -> DownloadStep.WaitingForWifi
                DeliveryState.NeedsConfirmation -> DownloadStep.NeedsConfirmation
                is DeliveryState.Failed -> DownloadStep.Failed
                // Otherwise silent, but this tells a store that was only slow from one that never answered.
                is DeliveryState.Downloading if unanswered -> DownloadStep.Answered
                else -> null
            }
            unanswered = (state as? DeliveryState.Failed)?.problem == DownloadProblem.NoAnswer
            step?.let { analytics.track(AnalyticsEvent.ModelDownload(it, (state as? DeliveryState.Failed)?.problem)) }
        }
    }

    private suspend fun prepareForQuestions() {
        try {
            planner.prepare(repository.catalog())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not fatal: the next question sets up its own conversation instead.
        }
    }

    private suspend fun cardNames(): List<CardName> = cardNames ?: repository.cardNames().also { cardNames = it }

    private fun updatePick(index: Int, change: (Pick) -> Pick) {
        session.update { s ->
            val found = s.cards ?: return@update s
            s.copy(cards = found.copy(picks = found.picks.mapIndexed { i, p -> if (i == index) change(p) else p }))
        }
    }

    private fun CardsFound.toUi(collection: List<PokemonWithCollection>): HeardCards {
        val byId = collection.associateBy { it.pokemon.id }
        return HeardCards(
            items = picks.map { pick ->
                HeardItem(
                    heard = pick.heard.heard,
                    entry = pick.card?.let { byId[it.id] },
                    alternatives = pick.heard.alternatives.take(ALTERNATIVES).mapNotNull { byId[it.id] },
                    pickedBy = pick.heard.pickedBy,
                    needsCheck = pick.heard.needsCheck && pick.card == pick.heard.card,
                    selected = pick.selected,
                )
            },
            modelLatency = resolution.latency.takeIf { resolution.rawOutput != null || resolution.modelError != null },
            rawOutput = resolution.rawOutput,
            modelError = resolution.modelError,
        )
    }

    /** One line per list of cards in logcat / the Xcode console, for checking runs on the phones. */
    private fun log(resolution: VoiceResolution) = println(
        "PokeCollect.Voice \"${resolution.transcript}\" -> " +
            resolution.cards.joinToString { "${it.heard}=${it.card?.name}${if (it.needsCheck) "?" else ""}" } +
            (resolution.rawOutput?.let { " | model ${resolution.latency.inWholeMilliseconds} ms: $it" } ?: "") +
            (resolution.modelError?.let { " | model error: $it" } ?: ""),
    )

    private companion object {
        const val ALTERNATIVES = 4

        /** Longer than it takes to make the screen again when the phone turns. */
        val OUT_OF_SIGHT = 2.seconds

        /** Longer than a recognizer needs for the last words: the iPhone's gives up after 3 s by itself. */
        val LAST_WORDS = 4.seconds
    }
}

/** Counts only: what was heard stays on the phone. */
private fun VoiceResolution.heardEvent(method: InputMethod) = AnalyticsEvent.CardsHeard(
    input = method,
    names = cards.size,
    matched = cards.count { it.card != null },
    unclear = cards.count { it.needsCheck },
    sentToModel = cards.count { it.pickedBy == PickedBy.MODEL },
    modelFailed = modelError != null,
)

/** "3", "3 and 6", "3, 4 and 6"; a run of three or more reads as a range, "3–6". */
internal fun generationList(generations: List<Int>): String = when {
    generations.size >= 3 && generations.zipWithNext().all { (a, b) -> b == a + 1 } ->
        "${generations.first()}–${generations.last()}"
    generations.size == 1 -> generations.single().toString()
    else -> generations.dropLast(1).joinToString(", ") + " and " + generations.last()
}

internal fun summarize(query: CollectionQuery, matching: Int, inScope: Int): String {
    val scope = listOfNotNull(
        query.generations.takeIf { it.isNotEmpty() }?.let { "Gen ${generationList(it)}" },
        query.type?.let { it.replaceFirstChar(Char::uppercaseChar) + "-type" },
    ).joinToString(" ")
    fun cards(n: Int) = (if (scope.isEmpty()) "" else "$scope ") + if (n == 1) "card" else "cards"
    return when (query.caught) {
        false -> "You're missing $matching of $inScope ${cards(inScope)}"
        true -> "You have $matching of $inScope ${cards(inScope)}"
        null -> "There ${if (matching == 1) "is" else "are"} $matching ${cards(matching)}"
    }
}
