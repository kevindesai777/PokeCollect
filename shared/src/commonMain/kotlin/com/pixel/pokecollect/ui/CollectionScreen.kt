package com.pixel.pokecollect.ui

import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.data.CardOrder
import com.pixel.pokecollect.data.CardView
import com.pixel.pokecollect.data.CaughtFilter
import com.pixel.pokecollect.data.PokemonWithCollection
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.motion.PokeMotion
import com.pixel.pokecollect.designsystem.motion.arrival
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.PokeCollectFab
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.components.spec
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.ButtonStyle
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.FieldAction
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectIconTile
import com.pixel.pokecollect.designsystem.components.PokeCollectProgressBar
import com.pixel.pokecollect.designsystem.components.PokeCollectTextField
import com.pixel.pokecollect.designsystem.components.TextFieldStyle
import com.pixel.pokecollect.designsystem.catcheffects.rememberSystemReducedMotion
import com.pixel.pokecollect.designsystem.theme.PokeColors
import kotlinx.coroutines.launch
import com.pixel.pokecollect.designsystem.theme.typeFill

private val ScreenMargin = 20.dp

/** The mic button's size and its gap from the bottom: [BackToTop] sits level with it, in the middle. */
private val FabSize = 76.dp
private val FabBottom = 24.dp

/** Items above the first visible one before [BackToTop] shows: the four header blocks and about a screen of cards. */
private const val BackToTopAfter = 12

@Composable
fun CollectionScreen(
    state: CollectionUiState,
    /** What home's card showed, drawn until [state] is ready (null when not opened from home). */
    preview: ChallengePreview?,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelectGeneration: (Int?) -> Unit,
    onShow: (CaughtFilter) -> Unit,
    onOrderChange: (CardOrder) -> Unit,
    onCaughtChange: (pokemonId: Int, caught: Boolean) -> Unit,
    onAsk: (question: String) -> Unit,
    onVoice: () -> Unit,
    /** False while it's only being looked at: it starts with the first card caught. No ⋯ menu until then. */
    onHome: Boolean,
    onRemoveFromHome: () -> Unit,
    onStartFresh: () -> Unit,
    /** Opened from home: a back arrow, without "+" and About (those are on home). */
    onBack: (() -> Unit)?,
    /** The app's first screen: "+" (track something) and About in the title bar. */
    rootActions: RootActions?,
    /** Whether the mic button is on screen (not while the collection is empty): the Undo sits above it. */
    onMicShownChange: (Boolean) -> Unit = {},
) {
    // View-only state. Anything that shapes the data lives in CollectionViewModel.
    var browsing by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        val title: @Composable () -> Unit = {
            // Opened from home, the title is where the card's name grows into; as the first screen it's the app's name.
            val fromHome = onBack != null
            ScreenTitle(
                if (fromHome) "Dex Challenge" else "PokeCollect",
                onBack = onBack,
                rootActions = rootActions,
                sharedKey = if (fromHome) ChallengePart(DexChallenge, ChallengePart.Part.Title) else null,
                menu = (state as? CollectionUiState.Ready)?.takeIf { onHome }?.let { ready ->
                    {
                        ChallengeMenu(
                            name = "the Dex Challenge",
                            progress = dexProgressToClear(ready.caught, ready.total),
                            note = "Your sets aren't affected.",
                            onRemoveFromHome = onRemoveFromHome,
                            onStartFresh = onStartFresh,
                        )
                    }
                },
            )
        }
        val ready = state as? CollectionUiState.Ready
        // The counts, or until they load, what home's card showed: the parts that travel are there from the first frame.
        val caught = ready?.caught ?: preview?.ticked
        val total = ready?.total ?: preview?.total
        if (caught == null || total == null) {
            title()
            return@Box
        }
        val empty = caught == 0 && !browsing
        LaunchedEffect(empty) { onMicShownChange(!empty) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = 16.dp, end = 20.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Each block has its place in the deal when the screen opens from home (arrival): top to bottom.
            item { Box(Modifier.arrival(0)) { title() } }
            if (!empty) item { Box(Modifier.arrival(1)) { SearchBar(query, onQueryChange, onAsk = { onAsk(query) }) } }
            // While searching, the matches get the room (the keyboard is up).
            if (ready?.searching != true) item { Box(Modifier.arrival(2)) { ProgressCard(caught = caught, total = total) } }
            if (ready == null) return@LazyColumn
            val state = ready

            if (empty) {
                item { Box(Modifier.arrival(3)) { EmptyState(onVoice = onVoice, onBrowse = { browsing = true }) } }
            } else {
                if (state.searching) {
                    if (state.visible.isEmpty()) item { NoMatch(query, onAsk = { onAsk(query) }) }
                } else {
                    item {
                        Box(Modifier.arrival(3)) {
                            ViewChips(
                                view = state.view,
                                generations = state.generations,
                                caught = state.caught,
                                total = state.total,
                                inView = state.inView,
                                onSelectGeneration = onSelectGeneration,
                                onShow = onShow,
                                onOrderChange = onOrderChange,
                            )
                        }
                    }
                    if (state.visible.isEmpty()) item { NothingInView(state.view, onShowAll = { onShow(CaughtFilter.All) }) }
                }
                itemsIndexed(state.visible, key = { _, entry -> entry.pokemon.id }) { i, entry ->
                    Box(Modifier.arrival(4 + i)) { PokemonRow(entry, onCaughtChange = { onCaughtChange(entry.pokemon.id, it) }) }
                }
            }
        }

        if (!empty) {
            BackToTop(list, Modifier.align(Alignment.BottomCenter).padding(bottom = FabBottom + (FabSize - IconButtonSize.Large.spec.first) / 2))
            PokeCollectFab(
                Icons.Default.Mic,
                "Say your cards",
                onVoice,
                // Dealt last when the screen opens from home.
                Modifier.align(Alignment.BottomEnd).padding(end = ScreenMargin, bottom = FabBottom).arrival(PokeMotion.LastDealt),
            )
        }
    }
}

/**
 * Back to the title, search and view chips from deep in the list. It shows once the list is about
 * a screen past them, at the bottom in the middle, level with the mic button and clear of the ticks.
 * With reduced motion on, it jumps instead of scrolling.
 */
@Composable
private fun BackToTop(list: LazyListState, modifier: Modifier) {
    val pastTop by remember(list) { derivedStateOf { list.firstVisibleItemIndex >= BackToTopAfter } }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberSystemReducedMotion()
    AnimatedVisibility(
        visible = pastTop,
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = 0.6f),
        exit = fadeOut() + scaleOut(targetScale = 0.6f),
    ) {
        PokeCollectIconButton(
            Icons.Default.ArrowUpward,
            "Back to top",
            onClick = { scope.launch { if (reducedMotion) list.scrollToItem(0) else list.animateScrollToItem(0) } },
            size = IconButtonSize.Large,
        )
    }
}

/**
 * Finds cards by name or dex number as you type, without the model. Ask opens the Ask screen and
 * takes the typed text with it (not sent: the model may still be loading).
 */
@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit, onAsk: () -> Unit) {
    PokeCollectTextField(
        query,
        onQueryChange,
        "Find a card or ask",
        style = TextFieldStyle.Search,
        actions = listOf(FieldAction.Button("Ask", onAsk)),
    )
}

@Composable
private fun NoMatch(query: String, onAsk: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, start = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("No card matches “${query.trim()}”", style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp))
        Text(
            "Search looks at names and numbers. For anything else, ask the on-device model.",
            style = MaterialTheme.typography.bodyMedium,
            color = PokeColors.OnSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        PokeCollectButton("Ask about it", onAsk, Modifier.width(240.dp), ButtonSize.Large)
    }
}

/** The chosen generation and Have / Missing leave nothing: say why, rather than show a blank list. */
@Composable
private fun NothingInView(view: CardView, onShowAll: () -> Unit) {
    val cards = if (view.generation == null) "card" else "Gen ${view.generation} card"
    val (title, body) = when (view.show) {
        CaughtFilter.Missing -> "You have every $cards" to "Nothing missing here."
        CaughtFilter.Have -> "No ${cards}s caught yet" to "Say your cards, or tick the ones you have."
        CaughtFilter.All -> "No cards here" to "Try another generation."
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, start = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
        if (view.show != CaughtFilter.All) {
            Spacer(Modifier.height(4.dp))
            PokeCollectButton("Show all cards", onShowAll, Modifier.width(240.dp), ButtonSize.Large)
        }
    }
}

@Composable
private fun ProgressCard(caught: Int, total: Int) {
    val fraction = if (total == 0) 0f else caught.toFloat() / total
    // Where the Dex Challenge's card on home opens into.
    fun part(part: ChallengePart.Part) = ChallengePart(DexChallenge, part)
    PokeCollectCard(Modifier.padding(top = 6.dp), CardStyle.Feature, sharedKey = part(ChallengePart.Part.Box)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text(caught.toString(), style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
                Text(
                    " / ${total.withThousands()} caught",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            PokeCollectTag("${(fraction * 100).toInt()}%", style = TagStyle.Accent, sharedKey = part(ChallengePart.Part.Percent))
        }
        PokeCollectProgressBar(fraction, sharedKey = part(ChallengePart.Part.Progress))
    }
}

@Composable
private fun EmptyState(onVoice: () -> Unit, onBrowse: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 36.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PokeCollectIconTile(Icons.Outlined.Style)
        Spacer(Modifier.height(22.dp))
        Text("Start your collection", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp))
        Spacer(Modifier.height(10.dp))
        Text(
            "Say the cards you own and PokeCollect adds them. Your ticks stay on this phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = PokeColors.OnSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        PokeCollectButton("Say your cards", onVoice, Modifier.width(240.dp), ButtonSize.Large, icon = Icons.Default.Mic)
        Spacer(Modifier.height(14.dp))
        PokeCollectButton("Add a card by name", onBrowse, Modifier.width(240.dp), ButtonSize.Large, ButtonStyle.Secondary)
    }
}
