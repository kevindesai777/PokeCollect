package com.pixel.pokecollect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.SetOrder
import com.pixel.pokecollect.data.SetShow
import com.pixel.pokecollect.designsystem.catcheffects.rememberCatchEffectPlayer
import com.pixel.pokecollect.designsystem.components.CardImageSize
import com.pixel.pokecollect.designsystem.components.CardRowSharedKeys
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.ChoiceMark
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.MenuChoice
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectCardImage
import com.pixel.pokecollect.designsystem.components.PokeCollectCardRow
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.components.PokeCollectMenuChip
import com.pixel.pokecollect.designsystem.components.PokeCollectProgressBar
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.PokeCollectTextField
import com.pixel.pokecollect.designsystem.components.PokeCollectVersionSleeve
import com.pixel.pokecollect.designsystem.components.SleeveSize
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.components.TextFieldStyle
import com.pixel.pokecollect.designsystem.components.VersionTick
import com.pixel.pokecollect.designsystem.motion.SharedStage
import com.pixel.pokecollect.designsystem.motion.arrival
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.images.rememberRemoteImage

/**
 * A set challenge: progress and breakdown, Have / Missing / All, a version filter, order, search,
 * and the cards as a list (the default, with catch effects) or a binder page (Kevin, 2026-11-23).
 * Tapping a card opens its page, a pager over the cards on screen.
 */
@Composable
fun SetScreen(
    /** The challenge shown: its parts are where home's card for it opens into. */
    challengeId: Long,
    state: SetUiState,
    /** What home's card showed, drawn until [state] is ready (null when not opened from home). */
    preview: ChallengePreview?,
    query: String,
    onQueryChange: (String) -> Unit,
    onShow: (SetShow) -> Unit,
    onShowKind: (String?) -> Unit,
    onOrderChange: (SetOrder) -> Unit,
    onTick: (CatalogueVersion, Boolean) -> Unit,
    onCardTick: (cardId: String, ticked: Boolean) -> Unit,
    onLevel: () -> Unit,
    onBack: (() -> Unit)?,
    rootActions: RootActions?,
) {
    // View-only state: the layout and the open card. What shapes the data lives in SetViewModel.
    var binder by rememberSaveable { mutableStateOf(false) }
    var openCard by rememberSaveable { mutableStateOf<String?>(null) }
    // The one card whose row travels into its page and back: the one opened, then the one the page
    // shows. Keys on every row made each row three shared things, each with its own layer.
    var travelling by rememberSaveable { mutableStateOf<String?>(null) }
    // Opening a card from a search takes the keyboard down: it would cover the card page's versions.
    val focus = LocalFocusManager.current
    val open: (String) -> Unit = { id ->
        focus.clearFocus()
        travelling = id
        openCard = id
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        val ready = state as? SetUiState.Ready
        val challenge = SetChallenge(challengeId)
        // The set's own name and numbers, or until they load, what home's card showed: the parts that
        // travel are there from the first frame.
        val header = ready?.let { ChallengePreview(it.title, it.ticked, it.total, it.level, it.breakdown) } ?: preview
        val title: @Composable () -> Unit = {
            // No name yet, no shared title: an empty one would swallow home's.
            val sharedTitle = header?.let { ChallengePart(challenge, ChallengePart.Part.Title) }
            ScreenTitle(header?.title ?: "", onBack = onBack, rootActions = rootActions, sharedKey = sharedTitle) {
                if (ready != null) {
                    PokeCollectIconButton(
                        if (binder) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                        if (binder) "Show as a list" else "Show as a binder page",
                        { binder = !binder },
                        size = IconButtonSize.Small,
                    )
                    PokeCollectIconButton(Icons.Outlined.Tune, "Level and switches", onLevel, size = IconButtonSize.Small)
                }
            }
        }
        if (header == null) {
            title()
            return@Box
        }
        // Each block has its place in the deal when the screen opens from home (arrival): top to bottom.
        val top: LazyGridScope.() -> Unit = {
            full(0) { title() }
            full(1) { PokeCollectTextField(query, onQueryChange, "Name or number", style = TextFieldStyle.Search) }
            if (ready?.searching != true) {
                full(2) { ProgressCard(header, challenge) }
                if (ready != null) full(3) { SetViewChips(ready, onShow, onShowKind, onOrderChange) }
            }
            if (ready != null && ready.sections.all { it.cards.isEmpty() }) full(4) { NothingHere(ready, query) }
        }
        val sections = ready?.sections.orEmpty()
        /** The sections after [top], each card dealt in its place (a binder page's left to right). */
        val cardsIn: LazyGridScope.(@Composable (SetCardUi) -> Unit) -> Unit = { cardContent ->
            var order = 4
            for (section in sections) {
                if (section.title != null) full(order++) { SectionLabel("${section.title} · ${section.cards.size}") }
                val first = order
                itemsIndexed(section.cards, key = { _, card -> card.id }) { i, card -> Box(Modifier.arrival(first + i)) { cardContent(card) } }
                order += section.cards.size
            }
        }
        val level = ready?.level ?: ChallengeLevel.Set
        val padding = PaddingValues(start = 16.dp, end = 20.dp, bottom = 40.dp)
        val cards = ready?.cards.orEmpty()
        val shownCard = openCard?.takeIf { id -> cards.any { it.id == id } }
        // Out here, so each layout keeps its place while a card's page is open (the stage drops the list then).
        val listState = rememberLazyGridState()
        val binderState = rememberLazyGridState()
        // The cards and a card's page are two stages of this screen: the card's image travels between them.
        SharedStage(shownCard, Modifier.fillMaxSize(), forward = { _, to -> to != null }) { stageCard ->
            if (stageCard != null) {
                CardPage(
                    cards = cards,
                    startId = stageCard,
                    onTick = onTick,
                    onShowing = { travelling = it },
                    onClose = { openCard = null },
                )
            } else if (binder) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    state = binderState,
                    contentPadding = padding,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    top()
                    cardsIn { card -> BinderTile(card, level, shared = card.id == travelling, onOpen = { open(card.id) }) }
                }
            } else {
                // The list is a one-column grid, so the header code is shared with the binder page.
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1),
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = padding,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    top()
                    cardsIn { card ->
                        SetCardRow(card, level, shared = card.id == travelling, onTick = onTick, onCardTick = onCardTick, onOpen = { open(card.id) })
                    }
                }
            }
        }
    }
}

/** A full-width block, dealt as number [order] when the screen opens from home. */
private fun LazyGridScope.full(order: Int, content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.arrival(order)) { content() } }
}

/** The set's progress: where its card on home opens into. From [state] even while the set loads (see [ChallengePreview]). */
@Composable
private fun ProgressCard(state: ChallengePreview, challenge: Route) {
    val fraction = if (state.total == 0) 0f else state.ticked.toFloat() / state.total
    fun part(part: ChallengePart.Part) = ChallengePart(challenge, part)
    PokeCollectCard(Modifier.padding(top = 6.dp), CardStyle.Feature, sharedKey = part(ChallengePart.Part.Box)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text(state.ticked.toString(), style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
                Text(listOfNotNull(" / ${state.total}", state.level?.label).joinToString(" · "), style = MaterialTheme.typography.titleSmall, modifier = Modifier.alignByBaseline())
            }
            PokeCollectTag("${(fraction * 100).toInt()}%", style = TagStyle.Accent, sharedKey = part(ChallengePart.Part.Percent))
        }
        PokeCollectProgressBar(fraction, sharedKey = part(ChallengePart.Part.Progress))
        state.breakdown?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current) }
    }
}

/** Show, version and order, each a menu chip, as on the Dex Challenge. Each chip's first choice is the default. */
@Composable
private fun SetViewChips(
    state: SetUiState.Ready,
    onShow: (SetShow) -> Unit,
    onShowKind: (String?) -> Unit,
    onOrderChange: (SetOrder) -> Unit,
) {
    val view = state.view
    val (all, have, missing) = state.counts
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PokeCollectMenuChip(
            label = when (view.show) {
                SetShow.All -> "All cards"
                SetShow.Have -> "Have"
                SetShow.Missing -> "Missing"
            },
            description = "Show",
            choices = listOf(
                MenuChoice("All cards", view.show == SetShow.All, { onShow(SetShow.All) }, count = "$all"),
                MenuChoice("Have", view.show == SetShow.Have, { onShow(SetShow.Have) }, count = "$have", mark = ChoiceMark.Tick),
                MenuChoice("Missing", view.show == SetShow.Missing, { onShow(SetShow.Missing) }, count = "$missing", mark = ChoiceMark.DashedCircle),
            ),
        )
        if (state.kinds.size > 1) {
            PokeCollectMenuChip(
                label = view.kind?.let { kindLabel(it).short } ?: "All versions",
                description = "Version: " + (view.kind?.let { kindLabel(it).long } ?: "all"),
                choices = listOf(MenuChoice("All versions", view.kind == null, { onShowKind(null) })) +
                    state.kinds.map { kind -> MenuChoice(kindLabel(kind).long, view.kind == kind, { onShowKind(kind) }) },
            )
        }
        Spacer(Modifier.weight(1f))
        PokeCollectMenuChip(
            label = view.order.short,
            description = "Order",
            choices = SetOrder.entries.map { order -> MenuChoice(order.long, order == view.order, { onOrderChange(order) }) },
            alignEnd = true,
        )
    }
}

private val SetOrder.short: String
    get() = when (this) {
        SetOrder.NumberUp -> "1–9"
        SetOrder.NumberDown -> "9–1"
        SetOrder.NameUp -> "A–Z"
        SetOrder.NameDown -> "Z–A"
        SetOrder.Rarity -> "Rarity"
    }

private val SetOrder.long: String
    get() = when (this) {
        SetOrder.NumberUp -> "Number, 1–9"
        SetOrder.NumberDown -> "Number, 9–1"
        SetOrder.NameUp -> "Name, A–Z"
        SetOrder.NameDown -> "Name, Z–A"
        SetOrder.Rarity -> "Rarity, commonest first"
    }

/**
 * A card in the list; the rest of the row opens it. At Master its sleeves tick (the fast reverse-holo
 * entry). At the Set level one tick box counts the card, whatever its version (Kevin, 2026-12-03): the
 * card page still records which.
 */
@Composable
private fun SetCardRow(
    card: SetCardUi,
    level: ChallengeLevel,
    /** Whether this row travels into the card's page ([SetCardUi.rowSharedKeys]). */
    shared: Boolean,
    onTick: (CatalogueVersion, Boolean) -> Unit,
    onCardTick: (cardId: String, ticked: Boolean) -> Unit,
    onOpen: () -> Unit,
) {
    val image = rememberRemoteImage(card.lowImage)
    when (level) {
        ChallengeLevel.Set -> {
            val have = card.tickedCount > 0
            PokeCollectCardRow(
                name = card.name,
                number = card.number,
                rarity = card.rarity,
                type = card.type,
                caught = have,
                onCaughtChange = { onCardTick(card.id, it) },
                onClick = onOpen,
                image = image,
                sharedKeys = if (shared) card.rowSharedKeys() else null,
                // Plays when the card is first had, not on each version the card page adds.
                motion = rememberCatchEffectPlayer(card.id, if (have) 1 else 0, card.type, card.type2),
            )
        }
        ChallengeLevel.Master -> PokeCollectCardRow(
            name = card.name,
            number = card.number,
            rarity = card.rarity,
            type = card.type,
            versions = card.versions.map { v -> VersionTick(v.label, kindLabel(v.version.kind).foil, v.ticked) { onTick(v.version, it) } },
            onClick = onOpen,
            image = image,
            sharedKeys = if (shared) card.rowSharedKeys() else null,
            // Plays on every version ticked (the plan's recommendation); trainers and energy just fill.
            motion = rememberCatchEffectPlayer(card.id, card.tickedCount, card.type, card.type2),
        )
    }
}

/** What of a card's row travels into its page. */
private fun SetCardUi.rowSharedKeys() = CardRowSharedKeys(
    image = CardPart(id, CardPart.Part.Image),
    name = CardPart(id, CardPart.Part.Name),
    number = CardPart(id, CardPart.Part.Number),
)

/**
 * A binder pocket: the card, dimmed while nothing of it is ticked, and at Master a mark per version.
 * No catch effect here.
 */
@Composable
private fun BinderTile(card: SetCardUi, level: ChallengeLevel, shared: Boolean, onOpen: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PokeCollectCardImage(
            number = card.number.substringBefore('/'),
            type = card.type,
            modifier = Modifier.fillMaxWidth(),
            image = rememberRemoteImage(card.lowImage),
            size = CardImageSize.Tile,
            missing = card.tickedCount == 0,
            contentDescription = card.name,
            onClick = onOpen,
            sharedKey = if (shared) CardPart(card.id, CardPart.Part.Image) else null,
        )
        if (level == ChallengeLevel.Master) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (v in card.versions) {
                PokeCollectVersionSleeve(v.label, kindLabel(v.version.kind).foil, v.ticked, onTickedChange = null, size = SleeveSize.Small)
            }
        }
    }
}

/** The view leaves nothing (or the search finds nothing): say why instead of an empty page. */
@Composable
private fun NothingHere(state: SetUiState.Ready, query: String) {
    val (title, body) = when {
        state.searching -> "No card matches “${query.trim()}”" to "Search looks at names and numbers."
        state.view.show == SetShow.Missing -> "Nothing missing here" to "Every card in this view is ticked."
        state.view.show == SetShow.Have -> "Nothing ticked here yet" to
            if (state.level == ChallengeLevel.Set) "Tick a card to count it." else "Tick a version on a card to count it."
        else -> "No cards here" to "Try another version."
    }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, start = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
    }
}
