package com.pixel.pokecollect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.model.DeliveryState
import com.pixel.pokecollect.query.QueryIntent
import com.pixel.pokecollect.designsystem.components.ProgressBarSize
import com.pixel.pokecollect.designsystem.components.PokeCollectSpinner
import com.pixel.pokecollect.designsystem.components.PokeCollectProgressBar
import com.pixel.pokecollect.designsystem.components.PokeCollectSuggestionChip
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.IconButtonStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.FieldAction
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectTextField
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import com.pixel.pokecollect.voice.rememberMicrophonePermission

private val Suggestions = listOf(
    "Which Gen 3 cards am I still missing?",
    "How many fire types do I have?",
    "Show me the water cards from Gen 1",
)

/** Ask a question or name the cards you got, typed or said. */
@Composable
fun AskScreen(
    state: AskUiState,
    /** Opened from the mic button: start listening right away. */
    listenOnOpen: Boolean,
    onListenOnOpenHandled: () -> Unit,
    onAsk: (String) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onMicrophoneDenied: () -> Unit,
    onToggleCard: (index: Int) -> Unit,
    onChooseCard: (index: Int, cardId: Int) -> Unit,
    onMarkCaught: () -> Unit,
    onCaughtChange: (pokemonId: Int, caught: Boolean) -> Unit,
    onRetryDownload: () -> Unit,
    /** False when there's nothing to open: see [AskViewModel.downloadConfirmTapped]. */
    onDownloadConfirmTapped: () -> Boolean,
    onDownloadConfirmed: (DownloadConfirmation) -> Unit,
    onBack: () -> Unit,
) {
    var question by rememberSaveable { mutableStateOf(state.input) }
    // What was said (or last sent) lands in the field, so a misheard word can be fixed and sent again. Only when it's
    // new: opening the screen again, or turning the phone, must not put it over what was typed since.
    var landed by rememberSaveable { mutableStateOf(state.input) }
    LaunchedEffect(state.input) {
        if (state.input != landed) {
            landed = state.input
            if (state.input.isNotEmpty()) question = state.input
        }
    }
    val focus = LocalFocusManager.current
    val submit = { text: String ->
        question = text
        focus.clearFocus()
        onAsk(text)
    }
    val listen = rememberMicrophonePermission { granted -> if (granted) onStartListening() else onMicrophoneDenied() }
    val openConfirmation = rememberDownloadConfirmation(onDownloadConfirmed)
    val confirmDownload = { if (onDownloadConfirmTapped()) openConfirmation() }
    LaunchedEffect(listenOnOpen) {
        if (listenOnOpen) {
            listen()
            onListenOnOpenHandled()
        }
    }
    val listening = state.listening != null
    val busy = state.thinking || listening
    val cards = state.cards

    // Reading out a stack of cards takes longer than the phone's screen stays on without a touch, and that ends listening.
    val awake = if (listening) Modifier.keepScreenOn() else Modifier
    Box(awake.fillMaxSize().background(PokeColors.Background).safeDrawingPadding()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 16.dp, bottom = if (cards != null) 120.dp else 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { TopBar("Ask", onBack) }
            item {
                QuestionField(
                    value = question,
                    onValueChange = { question = it },
                    enabled = !busy,
                    listening = listening,
                    onSubmit = { submit(question) },
                    onMic = {
                        if (listening) {
                            onStopListening()
                        } else {
                            focus.clearFocus()
                            listen()
                        }
                    },
                )
            }
            if (!state.hasResult && !busy) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Suggestions.forEach { s -> PokeCollectSuggestionChip(s, { submit(s) }) }
                    }
                }
            }
            item { ModelCard(state, onRetryDownload = onRetryDownload, onConfirmDownload = confirmDownload) }

            // With something else in the model's card, the download has its own, below what they asked for.
            val downloadCard = @Composable { DownloadCard(state, onRetryDownload, confirmDownload) }
            val showDownload = state.gettingModel && state.hasResult && !busy
            val answer = state.answer
            if (showDownload && answer == null && cards == null) item { downloadCard() }
            if (answer != null && !busy) {
                item {
                    Text(answer.summary, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                }
                // Only a count can be answered before the model is here (QuestionCues), so no list follows.
                if (showDownload) item { downloadCard() }
                if (answer.planned.query.intent == QueryIntent.LIST) {
                    items(answer.results, key = { it.pokemon.id }) { entry ->
                        PokemonRow(entry, onCaughtChange = { onCaughtChange(entry.pokemon.id, it) })
                    }
                }
            }
            if (cards != null && !busy) {
                item { HeardCardsSummary(cards) }
                itemsIndexed(cards.items) { index, item ->
                    HeardRow(item, onToggle = { onToggleCard(index) }, onChoose = { onChooseCard(index, it) })
                }
                if (showDownload) item { downloadCard() }
            }
        }
        if (cards != null && !busy && cards.items.isNotEmpty()) {
            MarkCaughtButton(
                cards.selectedCount,
                onMarkCaught,
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 20.dp),
            )
        }
    }
}

/** Back button, screen title and the "On-device AI" badge: the model runs on the phone. */
@Composable
internal fun TopBar(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PokeCollectIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, size = IconButtonSize.Small)
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        PokeCollectTag("On-device AI", style = TagStyle.Positive, icon = Icons.Default.Memory)
    }
}

@Composable
private fun QuestionField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    listening: Boolean,
    onSubmit: () -> Unit,
    onMic: () -> Unit,
) {
    PokeCollectTextField(
        value,
        onValueChange,
        "Ask, or name the cards you got",
        enabled = enabled,
        onSubmit = onSubmit,
        actions = listOf(
            // The mic turns into a stop button while listening: tap again when done.
            FieldAction.Icon(
                if (listening) Icons.Default.Stop else Icons.Default.Mic,
                if (listening) "Done" else "Speak",
                onMic,
                style = if (listening) IconButtonStyle.Stop else IconButtonStyle.Secondary,
                enabled = enabled || listening,
            ),
            FieldAction.Icon(Icons.Default.ArrowUpward, "Ask", onSubmit, IconButtonStyle.Primary, enabled = enabled && value.isNotBlank()),
        ),
    )
}

/** The dark block under the question: what was heard, what the model understood, or why it couldn't. */
@Composable
private fun ModelCard(state: AskUiState, onRetryDownload: () -> Unit, onConfirmDownload: () -> Unit) {
    var showRaw by rememberSaveable { mutableStateOf(false) }
    val failure = state.failure
    val answer = state.answer
    val cards = state.cards
    val rawOutput = answer?.planned?.rawOutput ?: cards?.rawOutput ?: failure?.rawOutput
    // Nothing else is on screen yet.
    val delivering = state.gettingModel && !state.hasResult

    PokeCollectCard(
        style = if (failure != null) CardStyle.Caution else CardStyle.Terminal,
        onClick = if (rawOutput != null && state.listening == null) ({ showRaw = !showRaw }) else null,
    ) {
        val muted = LocalMutedContentColor.current
        val label = when {
            state.listening != null -> "LISTENING · ${state.recognizerName}"
            failure != null -> "COULD NOT UNDERSTAND"
            showRaw && rawOutput != null -> "MODEL OUTPUT"
            cards != null -> "HEARD"
            state.marked != null -> "MARKED CAUGHT"
            delivering -> GettingTheModel
            else -> "UNDERSTOOD AS"
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.listening != null) Box(Modifier.size(10.dp).background(PokeColors.Error, CircleShape))
            Text(label, style = MaterialTheme.typography.labelMedium, color = muted, modifier = Modifier.weight(1f))
            if (!state.thinking && state.listening == null) {
                val timing = when {
                    answer != null -> if (answer.planned.usedModel) "${answer.planned.latency.inWholeMilliseconds} ms" else "no model needed"
                    cards != null -> cards.modelLatency?.let { "${it.inWholeMilliseconds} ms" } ?: "no model needed"
                    else -> null
                }
                timing?.let { Text(it, fontFamily = monoFontFamily(), fontSize = 13.sp, color = muted) }
            }
        }
        val mono = MaterialTheme.typography.bodyLarge.copy(fontFamily = monoFontFamily(), fontSize = 19.sp, lineHeight = 27.sp)
        val small = smallMono()
        when {
            state.listening != null ->
                if (state.listening.isEmpty()) {
                    Text("Ask a question, or say the cards you got. Tap the stop button when you're done.", style = small.copy(color = muted))
                } else {
                    Text(state.listening, style = mono)
                }
            state.thinking -> PokeCollectSpinner("${state.modelName} is thinking…")
            delivering -> {
                if (state.needsModel) {
                    Text(
                        "Your question needs ${state.modelName} first.",
                        readOut, // the answer to the tap on Ask
                        style = small.copy(fontWeight = FontWeight.Bold),
                    )
                }
                DeliveryStatus(state.delivery, state.storeQuestion, state.modelName, small, onRetryDownload, onConfirmDownload)
            }
            state.modelStatus == ModelStatus.Loading && !state.hasResult -> PokeCollectSpinner("Loading ${state.modelName}…")
            failure != null -> {
                Text(failure.message, style = small)
                failure.rawOutput?.takeIf { showRaw }?.let { Text(it, style = mono.copy(fontSize = 13.sp, lineHeight = 18.sp)) }
            }
            showRaw && rawOutput != null -> Text(rawOutput, style = mono.copy(fontSize = 14.sp, lineHeight = 20.sp))
            cards != null -> {
                Text(state.input, style = small)
                cards.modelError?.let { Text("${state.modelName} unavailable: $it", style = small.copy(fontSize = 13.sp, color = PokeColors.Caution)) }
            }
            state.marked != null -> Text("${cardCount(state.marked)} added to your collection.", style = small)
            answer != null -> {
                val query = answer.planned.query
                val lines = buildList {
                    if (query.intent == QueryIntent.COUNT) add("intent" to "count")
                    addAll(query.filters())
                }
                if (lines.isEmpty()) {
                    Text("all cards", style = mono)
                } else {
                    Text(
                        buildAnnotatedString {
                            lines.forEachIndexed { i, (key, value) ->
                                append("$key = ")
                                withStyle(SpanStyle(color = PokeColors.Primary, fontWeight = FontWeight.Bold)) { append(value) }
                                if (i < lines.lastIndex) append(" ·\n")
                            }
                        },
                        style = mono,
                    )
                }
            }
            state.modelStatus is ModelStatus.Unavailable -> Text(state.modelStatus.reason, style = small)
            // Never sent by itself: it can be days since they asked.
            state.needsModel -> Text("${state.modelName} is ready. Ask your question again.", readOut, style = small)
            else -> Text(
                "Ask a question, or name the cards you got. ${state.modelName} turns it into a query; SQLite answers it.",
                style = small.copy(color = muted),
            )
        }
    }
}

private const val GettingTheModel = "GETTING THE MODEL"

/** A screen reader says it when it appears or changes. */
private val readOut = Modifier.semantics { liveRegion = LiveRegionMode.Polite }

@Composable
private fun smallMono(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(fontFamily = monoFontFamily(), fontSize = 15.sp, lineHeight = 21.sp)

/** The model's download in a card of its own, while the [ModelCard] shows an answer that didn't need it. */
@Composable
private fun DownloadCard(state: AskUiState, onRetryDownload: () -> Unit, onConfirmDownload: () -> Unit) {
    PokeCollectCard(style = CardStyle.Terminal) {
        Text(GettingTheModel, style = MaterialTheme.typography.labelMedium, color = LocalMutedContentColor.current)
        DeliveryStatus(state.delivery, state.storeQuestion, state.modelName, smallMono(), onRetryDownload, onConfirmDownload)
    }
}

/** The download waits for the person's answer to Google Play's question: [why], and the [button] that opens it. */
@Composable
private fun StoreQuestionStatus(
    question: StoreQuestion,
    waited: Boolean,
    why: String,
    button: String,
    otherWay: String,
    small: TextStyle,
    onConfirm: () -> Unit,
) {
    val didNotOpen = question == StoreQuestion.DidNotOpen
    // Read out from the tap on: the button goes away, so a screen reader would say nothing. Not before, or it would
    // come up again after every answer that has the download below it.
    val sinceTheTap = if (question == StoreQuestion.None && !waited) Modifier else readOut
    Text(if (didNotOpen) "Google Play didn't open its download prompt. Try again, or $otherWay." else why, sinceTheTap, style = small)
    if (question == StoreQuestion.Asking) {
        PokeCollectSpinner("Asking Google Play…", readOut)
    } else {
        PokeCollectButton(if (didNotOpen) "Try again" else button, onConfirm, size = ButtonSize.Small)
    }
}

/** The model on its way from Google Play: progress, or what the person can do about it. */
@Composable
private fun DeliveryStatus(
    delivery: DeliveryState,
    question: StoreQuestion,
    modelName: String,
    small: TextStyle,
    onRetry: () -> Unit,
    onConfirm: () -> Unit,
) {
    fun mb(bytes: Long) = bytes / 1_000_000
    // Read out: "Looking for…" after "Try again", whose button goes away with the tap, and what comes of any wait that was
    // on screen here. Not without one (see StoreQuestionStatus).
    var triedAgain by remember { mutableStateOf(false) }
    var waited by remember { mutableStateOf(false) }
    if (delivery == DeliveryState.Checking) LaunchedEffect(Unit) { waited = true }
    val afterTheWait = if (waited) readOut else Modifier
    when (delivery) {
        DeliveryState.Checking, DeliveryState.Delivered ->
            PokeCollectSpinner("Looking for $modelName…", if (triedAgain) readOut else Modifier)
        is DeliveryState.Downloading -> {
            val total = delivery.totalBytes
            PokeCollectSpinner(if (total > 0) "Downloading $modelName · ${mb(delivery.bytes)} of ${mb(total)} MB" else "Downloading $modelName…")
            if (total > 0) {
                PokeCollectProgressBar(delivery.bytes.toFloat() / total, size = ProgressBarSize.Small)
            }
            // Not the line above, which changes all the time.
            Text("Google Play downloads it once. After that, everything runs on this phone, offline.", afterTheWait, style = small.copy(color = LocalMutedContentColor.current))
        }
        // Also on Wi-Fi with a data limit, so it never says there's no Wi-Fi.
        is DeliveryState.WaitingForWifi -> StoreQuestionStatus(
            question,
            waited,
            why = "Google Play is waiting for Wi-Fi without a data limit to download $modelName" +
                (if (delivery.totalBytes > 0) " (${mb(delivery.totalBytes)} MB)" else "") +
                ". Downloading it now may use your mobile data.",
            button = "Download now",
            otherWay = "join Wi-Fi without a data limit and it downloads by itself",
            small,
            onConfirm,
        )
        DeliveryState.NeedsConfirmation -> StoreQuestionStatus(
            question,
            waited,
            why = "Google Play needs to confirm the $modelName download.",
            button = "Continue",
            otherWay = "install PokeCollect from Google Play",
            small,
            onConfirm,
        )
        is DeliveryState.Failed -> {
            Text(delivery.reason, afterTheWait, style = small)
            PokeCollectButton("Try again", { triedAgain = true; onRetry() }, size = ButtonSize.Small)
        }
    }
}
