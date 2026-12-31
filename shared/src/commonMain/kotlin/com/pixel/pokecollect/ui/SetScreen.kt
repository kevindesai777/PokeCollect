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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.SetOrder
import com.pixel.pokecollect.data.SetShow
import com.pixel.pokecollect.designsystem.catcheffects.LocalCatchEffects
import com.pixel.pokecollect.designsystem.catcheffects.rememberCatchEffectPlayer
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.CardImageSize
import com.pixel.pokecollect.designsystem.components.CardSize
import com.pixel.pokecollect.designsystem.components.CardRowSharedKeys
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.ChoiceMark
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.IconButtonStyle
import com.pixel.pokecollect.designsystem.components.MenuAction
import com.pixel.pokecollect.designsystem.components.MenuChoice
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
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
import com.pixel.pokecollect.designsystem.motion.OnSwitch
import com.pixel.pokecollect.designsystem.motion.SharedKey
import com.pixel.pokecollect.designsystem.motion.SharedStage
import com.pixel.pokecollect.designsystem.motion.SharedSwitch
import com.pixel.pokecollect.designsystem.motion.arrival
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.images.rememberRemoteImage

/**
 * A set challenge: progress and breakdown, Have / Missing / All, a version filter, order, search,
 * and the cards as a list (the default, with catch effects) or a binder page (Kevin, 2026-11-23).
 * Tapping a card opens its page, a pager over the cards on screen.
 *
 * A set under 5% ticked offers a bulk tick under its progress (Kevin, 2026-12-21), and the ⋯ menu always does;
 * after one, a note says what to do next until the screen goes.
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
    /** The list ↔ binder button was tapped; [binder] is the layout now shown. For analytics. */
    onLayoutSwitch: (binder: Boolean) -> Unit,
    /** A card's page opened, from the binder or the list. For analytics. */
    onCardOpen: (fromBinder: Boolean) -> Unit,
    /** The back-to-top button was tapped, in the binder or the list. For analytics. */
    onBackToTop: (binder: Boolean) -> Unit,
    onLevel: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onStartFresh: () -> Unit,
    /** Opens the bulk tick screen, from the card ([fromCard]) or the ⋯ menu. */
    onBulkTick: (fromCard: Boolean) -> Unit,
    /** The bulk tick card's ×. */
    onCloseBulkCard: () -> Unit,
    /** The bulk tick card is on screen. For analytics. */
    onBulkCardShown: () -> Unit,
    onBack: (() -> Unit)?,
    rootActions: RootActions?,
) {
    ReportFullyDrawnWhen { state is SetUiState.Ready }
    // A bulk tick's ticks arrive in one go while this screen comes back: none of them plays its catch effect. Quiet
    // for the frames in which a new bulk tick (bulkStamp) arrives, so the rows note their ticks without playing.
    val stamp = (state as? SetUiState.Ready)?.bulkStamp
    var seenStamp by remember { mutableStateOf(stamp) }
    LaunchedEffect(stamp) {
        withFrameNanos {}
        withFrameNanos {}
        seenStamp = stamp
    }
    val quiet = stamp != seenStamp
    // View-only state: the layout and the open card. What shapes the data lives in SetViewModel.
    var binder by rememberSaveable { mutableStateOf(false) }
    // As a switch between the list and the binder begins: the layout it leaves, and that layout's cards
    // on screen, whose pictures fly into the other one (SharedSwitch's beforeSwitch).
    var switchFrom by remember { mutableStateOf(binder) }
    var travellers by remember { mutableStateOf(emptySet<String>()) }
    var openCard by rememberSaveable { mutableStateOf<String?>(null) }
    // The one card whose row travels into its page and back: the one opened, then the one the page
    // shows. Keys on every row made each row three shared things, each with its own layer.
    var travelling by rememberSaveable { mutableStateOf<String?>(null) }
    // Opening a card from a search takes the keyboard down: it would cover the card page's versions.
    val focus = LocalFocusManager.current
    RetryImagesWhileFailing()
    val imageTrouble = imageTrouble()
    // Whether the list and the binder are switching (SharedSwitch's switching). A card opened meanwhile
    // opens once they're done: its keys would change while things are in flight, and the two changes
    // would cross (2026-12-09).
    var switchingNow by remember { mutableStateOf(false) }
    var heldOpen by remember { mutableStateOf<String?>(null) }
    val open: (String) -> Unit = { id ->
        focus.clearFocus()
        if (switchingNow) {
            heldOpen = id
        } else {
            travelling = id
            openCard = id
            onCardOpen(binder)
        }
    }
    LaunchedEffect(switchingNow, heldOpen) {
        val id = heldOpen
        if (!switchingNow && id != null) {
            heldOpen = null
            open(id)
        }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        val ready = state as? SetUiState.Ready
        val challenge = SetChallenge(challengeId)
        // The set's own name and numbers, or until they load, what home's card showed: the parts that
        // travel are there from the first frame.
        val header = ready?.let { ChallengePreview(it.title, it.ticked, it.total, it.level, it.breakdown, it.language.unlessEnglish) } ?: preview
        // A switch moves only the cards: matched in both layouts, the header's shared parts would lift and
        // land in place. So the layout being left drops them; the one arriving keeps them, for home.
        val title: @Composable (shared: Boolean) -> Unit = { shared ->
            // No name yet, no shared title: an empty one would swallow home's.
            val sharedTitle = header?.takeIf { shared }?.let { ChallengePart(challenge, ChallengePart.Part.Title) }
            ScreenTitle(
                header?.title ?: "",
                onBack = onBack,
                rootActions = rootActions,
                sharedKey = sharedTitle,
                menu = ready?.let {
                    {
                        ChallengeMenu(
                            name = ready.title,
                            progress = setProgressToClear(ready.ticked, ready.total, ready.level),
                            onRemoveFromHome = onRemoveFromHome,
                            onStartFresh = onStartFresh,
                            // The set's own group (Kevin, 2026-12-18): Tick in bulk above Level and switches. Sets only, for now.
                            more = listOfNotNull(
                                ready.setId?.let {
                                    MenuAction("Tick in bulk", { onBulkTick(false) }, Icons.Outlined.DoneAll, enabled = ready.canBulkTick, startsGroup = true)
                                },
                                MenuAction("Level and switches", onLevel, Icons.Outlined.Tune, startsGroup = ready.setId == null),
                            ),
                        )
                    }
                },
            ) {
                if (ready != null) {
                    PokeCollectIconButton(
                        if (binder) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                        if (binder) "Show as a list" else "Show as a binder page",
                        {
                            binder = !binder
                            onLayoutSwitch(binder)
                        },
                        size = IconButtonSize.Small,
                    )
                }
            }
        }
        if (header == null) {
            title(true)
            return@Box
        }
        // A set in one section has no label to put the line under: it goes above the cards. Not over a search's results.
        val noPictures = rememberNoPictures(ready?.takeIf { !it.searching }?.sections?.singleOrNull { it.title == null })
        // Each block has its place in the deal when the screen opens from home (arrival): top to bottom.
        // The header is the same in the list and the binder, so it stays put when they switch.
        val top: LazyGridScope.(shared: Boolean) -> Unit = { shared ->
            full(0, OnSwitch.Stays) { title(shared) }
            full(1, OnSwitch.Stays) {
                // An illustrator's search finds a set's cards by the set's name too.
                PokeCollectTextField(query, onQueryChange, if (ready?.illustratorId != null) "Name or set" else "Name or number", style = TextFieldStyle.Search)
            }
            if (imageTrouble != null) full(2, OnSwitch.Stays) { ImageTroubleNote(imageTrouble) }
            if (ready?.searching != true) {
                full(2, OnSwitch.Stays) { ProgressCard(header, challenge, shared) }
                if (ready?.offerBulk == true) {
                    full(2, OnSwitch.Stays) {
                        LaunchedEffect(Unit) { onBulkCardShown() }
                        BulkTickCard(onTick = { onBulkTick(true) }, onClose = onCloseBulkCard)
                    }
                }
                if (ready?.afterBulk == true) full(2, OnSwitch.Stays) { AfterBulkNote(ready.view.show) }
                if (ready != null) full(3, OnSwitch.Stays) { SetViewChips(ready, onShow, onShowKind, onOrderChange) }
            }
            if (noPictures) full(4, OnSwitch.Stays) { NoPicturesNote() }
            if (ready != null && ready.sections.all { it.cards.isEmpty() }) full(4, OnSwitch.Stays) { NothingHere(ready, query) }
        }
        val sections = ready?.sections.orEmpty()
        /** The sections after [top], each card dealt in its place (a binder page's left to right). */
        val cardsIn: LazyGridScope.(@Composable (SetCardUi) -> Unit) -> Unit = { cardContent ->
            var order = 4
            for ((index, section) in sections.withIndex()) {
                // The first label sits under the header in both layouts (or above the screen in both), so it
                // stays put with it; a later one is somewhere else in each.
                val onSwitch = if (index == 0) OnSwitch.Stays else OnSwitch.Deals
                if (section.title != null) full(order++, onSwitch) { SectionHeading(section, searching = ready?.searching == true) }
                val first = order
                itemsIndexed(section.cards, key = { _, card -> card.id }) { i, card -> Box(Modifier.arrival(first + i)) { cardContent(card) } }
                order += section.cards.size
            }
        }
        val level = ready?.level ?: ChallengeLevel.Set
        val padding = PaddingValues(start = 16.dp, end = 20.dp, bottom = BackToTopRoom)
        val cards = ready?.cards.orEmpty()
        val shownCard = openCard?.takeIf { id -> cards.any { it.id == id } }
        // Out here, so each layout keeps its place while a card's page is open (the stage drops the list then).
        val listState = rememberLazyGridState()
        val binderState = rememberLazyGridState()
        val gridState = { asBinder: Boolean -> if (asBinder) binderState else listState }
        // The cards and a card's page are two stages of this screen: the card's image travels between them.
        val effects = LocalCatchEffects.current && !quiet
        CompositionLocalProvider(LocalCatchEffects provides effects) {
            SharedStage(shownCard, Modifier.fillMaxSize(), forward = { _, to -> to != null }) { stageCard ->
                if (stageCard != null) {
                    CardPage(
                        cards = cards,
                        startId = stageCard,
                        onTick = onTick,
                        onShowing = { travelling = it },
                        onClose = { openCard = null },
                    )
                } else {
                    // The list and the binder page switch in place (Kevin, 2026-12-09): each card on screen in both
                    // flies from one to the other, and the new layout opens where you were.
                    SharedSwitch(
                        binder,
                        Modifier.fillMaxSize(),
                        beforeSwitch = { fromBinder, toBinder ->
                            val from = gridState(fromBinder)
                            switchFrom = fromBinder
                            travellers = cardsOnScreen(from)
                            gridState(toBinder).requestScrollToItem(from.firstVisibleItemIndex, from.firstVisibleItemScrollOffset)
                        },
                    ) { asBinder, switching ->
                        SideEffect { switchingNow = switching }
                        val leaving = switching && asBinder == switchFrom
                        // While switching, the pictures that travel have keys: the old layout's cards on screen, and
                        // every card the new layout composes (only those on screen). Otherwise only the card that
                        // travels to its page has them: keys on every row made each row three shared things.
                        val keys = { card: SetCardUi ->
                            when {
                                card.id == travelling -> card.rowSharedKeys()
                                switching && (!leaving || card.id in travellers) -> CardRowSharedKeys(image = card.imageKey())
                                else -> null
                            }
                        }
                        // The list is a one-column grid, so the header code is shared with the binder page. Both have
                        // the same gaps, so the header stays put as they switch; a binder line adds its own below.
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (asBinder) 3 else 1),
                            modifier = Modifier.fillMaxSize(),
                            state = gridState(asBinder),
                            contentPadding = padding,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            top(!leaving)
                            cardsIn { card ->
                                if (asBinder) {
                                    BinderTile(card, level, sharedKey = keys(card)?.image, onOpen = { open(card.id) })
                                } else {
                                    SetCardRow(card, level, keys(card), onTick = onTick, onCardTick = onCardTick, onOpen = { open(card.id) })
                                }
                            }
                        }
                    }
                }
            }
        }
        // It follows the layout shown, and goes while a card's page is open.
        BackToTop(
            gridState(binder),
            binder = binder,
            onUsed = { onBackToTop(binder) },
            modifier = Modifier.align(Alignment.BottomCenter),
            listShown = shownCard == null,
        )
    }
}

/** A full-width block, dealt as number [order] when the screen opens from home, and as [onSwitch] says when the layout switches. */
internal fun LazyGridScope.full(order: Int, onSwitch: OnSwitch = OnSwitch.Deals, content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.arrival(order, onSwitch)) { content() } }
}

/** The cards whose middle is on screen in [state]'s grid: the ones that fly when the layout switches. */
private fun cardsOnScreen(state: LazyGridState): Set<String> {
    val info = state.layoutInfo
    return info.visibleItemsInfo
        .filter { item -> item.key is String && item.offset.y + item.size.height / 2 in info.viewportStartOffset..info.viewportEndOffset }
        .mapTo(mutableSetOf()) { it.key as String }
}

/**
 * "Already collecting this set?" (Kevin, 2026-12-21): under the progress while the set is under 5% ticked, until
 * it's used or closed. The × closes it for good on this set; the ⋯ menu keeps the bulk tick.
 */
@Composable
private fun BulkTickCard(onTick: () -> Unit, onClose: () -> Unit) {
    PokeCollectCard(size = CardSize.Small) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Already collecting this set?",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
            PokeCollectIconButton(Icons.Outlined.Close, "Close Tick in bulk", onClose, size = IconButtonSize.Small, style = IconButtonStyle.Plain)
        }
        Text(
            "Tick what you have in a few taps, then untick what you're missing.",
            style = MaterialTheme.typography.bodySmall,
            color = LocalMutedContentColor.current,
        )
        PokeCollectButton("Tick in bulk", onTick, size = ButtonSize.Small, icon = Icons.Outlined.DoneAll)
    }
}

/**
 * After a bulk tick, until the person leaves the screen (Kevin, 2026-12-21): what to do next. The Undo is the
 * snackbar's. The view stays as it was (Kevin), so the words follow the Show menu: with Missing on, the cards just
 * ticked have left the list.
 */
@Composable
private fun AfterBulkNote(show: SetShow) {
    PokeCollectCard(size = CardSize.Small) {
        Row(
            // One node, read out when it appears.
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Untick any you don't have", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    when (show) {
                        SetShow.All -> "To see what's left to find, switch All cards to Missing."
                        SetShow.Have -> "To see what's left to find, switch Have to Missing."
                        SetShow.Missing -> "They've left this list, which shows what's left to find. Switch Missing to All cards to see them."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalMutedContentColor.current,
                )
            }
        }
    }
}

/** The set's progress: where its card on home opens into. From [state] even while the set loads (see [ChallengePreview]). */
@Composable
private fun ProgressCard(state: ChallengePreview, challenge: Route, shared: Boolean = true) {
    val fraction = if (state.total == 0) 0f else state.ticked.toFloat() / state.total
    fun part(part: ChallengePart.Part) = ChallengePart(challenge, part).takeIf { shared }
    PokeCollectCard(Modifier.padding(top = 6.dp), CardStyle.Feature, sharedKey = part(ChallengePart.Part.Box)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                Text(state.ticked.toString(), style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
                Text(listOfNotNull(" / ${state.total}", state.level?.label, state.language).joinToString(" · "), style = MaterialTheme.typography.titleSmall, modifier = Modifier.alignByBaseline())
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
            choices = state.orders.map { order -> MenuChoice(order.long, order == view.order, { onOrderChange(order) }) },
            alignEnd = true,
        )
    }
}

internal val SetOrder.short: String
    get() = when (this) {
        SetOrder.NumberUp -> "1–9"
        SetOrder.NumberDown -> "9–1"
        SetOrder.NameUp -> "A–Z"
        SetOrder.NameDown -> "Z–A"
        SetOrder.CommonestFirst -> "Common ↑"
        SetOrder.RarestFirst -> "Rare ↑"
        SetOrder.OldestFirst -> "Oldest"
        SetOrder.NewestFirst -> "Newest"
    }

internal val SetOrder.long: String
    get() = when (this) {
        SetOrder.NumberUp -> "Number, 1–9"
        SetOrder.NumberDown -> "Number, 9–1"
        SetOrder.NameUp -> "Name, A–Z"
        SetOrder.NameDown -> "Name, Z–A"
        SetOrder.CommonestFirst -> "Rarity, commonest first"
        SetOrder.RarestFirst -> "Rarity, rarest first"
        SetOrder.OldestFirst -> "Sets, oldest first"
        SetOrder.NewestFirst -> "Sets, newest first"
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
    /** What of this row travels: into the card's page ([SetCardUi.rowSharedKeys]), or its picture into the binder. */
    sharedKeys: CardRowSharedKeys?,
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
                sharedKeys = sharedKeys,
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
            sharedKeys = sharedKeys,
            // Plays on every version ticked (the plan's recommendation); trainers and energy just fill.
            motion = rememberCatchEffectPlayer(card.id, card.tickedCount, card.type, card.type2),
        )
    }
}

/** What of a card's row travels into its page. */
private fun SetCardUi.rowSharedKeys() = CardRowSharedKeys(
    image = imageKey(),
    name = CardPart(id, CardPart.Part.Name),
    number = CardPart(id, CardPart.Part.Number),
)

/** The card's picture: the thumbnail, the binder tile, the page's image and the zoomed one. */
private fun SetCardUi.imageKey() = CardPart(id, CardPart.Part.Image)

/**
 * A binder pocket: the card, dimmed while nothing of it is ticked, and at Master a mark per version.
 * No catch effect here.
 */
@Composable
private fun BinderTile(card: SetCardUi, level: ChallengeLevel, sharedKey: SharedKey?, onOpen: () -> Unit) {
    // The 4 dp below make a binder line 14 dp from the next, with the grid's 10 dp gaps.
    Column(Modifier.padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PokeCollectCardImage(
            number = card.number.substringBefore('/'),
            type = card.type,
            modifier = Modifier.fillMaxWidth(),
            image = rememberRemoteImage(card.lowImage),
            size = CardImageSize.Tile,
            missing = card.tickedCount == 0,
            contentDescription = card.name,
            onClick = onOpen,
            sharedKey = sharedKey,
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
        state.searching -> "No card matches “${query.trim()}”" to
            if (state.illustratorId != null) "Search looks at names, numbers and sets." else "Search looks at names and numbers."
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
