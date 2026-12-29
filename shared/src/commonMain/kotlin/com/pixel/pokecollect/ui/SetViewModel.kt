package com.pixel.pokecollect.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.CardList
import com.pixel.pokecollect.analytics.CatchSource
import com.pixel.pokecollect.analytics.SetLayout
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.catalogue.SetKind
import com.pixel.pokecollect.data.ChallengeEntity
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.EditionKinds
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.IllustratorOrders
import com.pixel.pokecollect.data.SetOrder
import com.pixel.pokecollect.data.SetOrders
import com.pixel.pokecollect.data.SetProgress
import com.pixel.pokecollect.data.SetShow
import com.pixel.pokecollect.data.SetViewOptions
import com.pixel.pokecollect.data.countedOff
import com.pixel.pokecollect.data.countedVersions
import com.pixel.pokecollect.data.has
import com.pixel.pokecollect.data.setProgress
import com.pixel.pokecollect.data.setLevelTick
import com.pixel.pokecollect.data.illustratorSections
import com.pixel.pokecollect.data.setSections
import com.pixel.pokecollect.data.withSetKinds
import com.pixel.pokecollect.images.TcgdexAssets
import com.pixel.pokecollect.settings.BulkCard
import com.pixel.pokecollect.settings.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One version on a card: its sleeve in a row, its line on the card page. */
data class VersionUi(val version: CatalogueVersion, val label: String, val name: String, val ticked: Boolean)

/** A card as the set's screen shows it. Images are URLs; the screen loads them. */
data class SetCardUi(
    val id: String,
    val name: String,
    /** As printed ("120/088"), or the set code and number ("SVP 001"). */
    val number: String,
    val rarity: String?,
    /** The design system's type names ("electric"), for colour and catch effect; null for trainers and energy. */
    val type: String?,
    val type2: String?,
    /** Pokémon types as printed ("lightning"), for the card page's tags. */
    val types: List<String>,
    val subtype: String?,
    val illustrator: String?,
    /** Null when TCGdex's folder for the card is unknown. */
    val lowImage: String?,
    val highImage: String?,
    /** The versions this challenge counts (switched-off ones hidden). */
    val versions: List<VersionUi>,
) {
    val tickedCount: Int get() = versions.count { it.ticked }
}

/** A part of the screen: a set's main set, secret rares or subset, or one set of an illustrator's ([subtitle]: its year). */
data class SetSectionUi(val title: String?, val cards: List<SetCardUi>, val subtitle: String? = null)

sealed interface SetUiState {
    data object Loading : SetUiState

    data class Ready(
        /** The set's ID, or null for an illustrator's challenge ([illustratorId]). */
        val setId: String?,
        val illustratorId: String? = null,
        val title: String,
        val code: String?,
        val logoUrl: String?,
        val level: ChallengeLevel,
        val ticked: Int,
        val total: Int,
        /** Versions by kind at Master; null at the Set level, where it would repeat [ticked] of [total]. */
        val breakdown: String?,
        val sections: List<SetSectionUi>,
        val view: SetViewOptions,
        /** The version kinds this challenge counts, for the version menu. Empty at the Set level: no versions on screen. */
        val kinds: List<String>,
        /** Cards in view with the chosen kind: all, have, missing. For the Show menu. */
        val counts: Triple<Int, Int, Int>,
        val searching: Boolean,
        /** The orders the menu offers: a set's ([SetOrders]) or an illustrator's ([IllustratorOrders]). */
        val orders: List<SetOrder> = SetOrders,
        /**
         * The "Already collecting this set?" card (tick in bulk, Kevin 2026-12-21): a set under 5% ticked, until the card
         * is used or closed. Never for an illustrator's challenge, yet.
         */
        val offerBulk: Boolean = false,
        /** The ⋯ menu's "Tick in bulk": a set's, while something it counts isn't ticked. */
        val canBulkTick: Boolean = false,
        /** A bulk tick made during this visit and not undone: the note saying what to do next shows until the screen goes. */
        val afterBulk: Boolean = false,
        /** Changes with each bulk tick: ticks that arrive with a new one play no catch effects. */
        val bulkStamp: Long? = null,
        /** The language of the cards this challenge collects. */
        val language: CardLanguage = CardLanguage.English,
    ) : SetUiState {
        /** Every card on screen, in order: what the card page swipes through. */
        val cards: List<SetCardUi> get() = sections.flatMap { it.cards }
    }
}

/**
 * A set challenge's screen and its card page, or an illustrator's (Kevin, 2026-12-17): the same screen, an
 * illustrator's cards in a section per set. One per challenge (Navigation 3 keeps one per entry).
 */
class SetViewModel(
    private val challengeId: Long,
    private val catalogue: CatalogueRepository,
    private val challenges: ChallengeRepository,
    private val analytics: Analytics,
    private val settings: SettingsRepository,
) : ViewModel() {

    /**
     * This visit to the screen, until the person leaves it for another ([leftScreen]).
     * - The note after a bulk tick shows for one made during the visit: not for the bulk tick undoable when it began.
     *   [noteGoneFor] is the last bulk tick it's gone for.
     * - Once the bulk tick card has shown ([cardShown]) it stays for the visit, unless used or closed, even once the set
     *   passes 5%: the rows don't jump up under the finger of someone ticking by hand.
     */
    private data class Visit(val noteGoneFor: Long?, val cardShown: Boolean = false)

    private val visit = MutableStateFlow(Visit(challenges.bulkTickNow(challengeId)))

    /** The last bulk tick whose ticks this screen has shown: see [SetUiState.Ready.bulkStamp]. */
    private var bulkShown: Long? = null

    private class SetData(
        /** The set, or null for an illustrator's challenge. */
        val set: CardSet?,
        val subsets: List<CardSet>,
        val illustratorId: String?,
        val title: String,
        val cards: List<CatalogueCard>,
        val setsById: Map<String, CardSet>,
        val ownNumbers: Map<String, Set<String>>,
        val language: CardLanguage = CardLanguage.English,
    ) {
        val kind get() = if (illustratorId != null) ChallengeKind.Illustrator else ChallengeKind.Set
    }

    /** The view, plus the cards ticked or unticked on screen since it last changed (they stay put). */
    private val shown = MutableStateFlow(Shown(SetViewOptions(), keep = emptySet()))

    private data class Shown(val view: SetViewOptions, val keep: Set<String>)

    var query by mutableStateOf("")
        private set

    private var data: SetData? = null

    private suspend fun load(challenge: ChallengeEntity): SetData = data ?: run {
        val setsById = catalogue.sets(challenge.language).associateBy { it.id }
        val illustratorId = challenge.illustratorId
        if (illustratorId != null) {
            val cards = catalogue.illustratorCards(illustratorId)
            SetData(
                set = null,
                subsets = emptyList(),
                illustratorId = illustratorId,
                // An illustrator who has left the catalogue keeps their challenge, with their ID for a name.
                title = catalogue.illustrator(illustratorId)?.name ?: illustratorId,
                cards = cards,
                setsById = setsById,
                // A subset's image may be in its parent's folder: that needs all of the parent's numbers.
                ownNumbers = catalogue.ownNumbers(cards.mapNotNull { setsById[it.setId]?.parentSetId }),
            )
        } else {
            val setId = requireNotNull(challenge.setId)
            val set = requireNotNull(setsById[setId])
            val cards = catalogue.cards(setId, challenge.language)
            SetData(set, catalogue.subsets(setId, challenge.language), null, set.name, cards, setsById, ownNumbers(cards), challenge.language)
        }.also { data = it }
    }

    /** What [challenge] counts: its switches at its level, an illustrator's kinds of set as the sets they are. */
    private fun counted(challenge: ChallengeEntity, data: SetData): Set<String> = withSetKinds(challenge.countedOff, data.setsById.values)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SetUiState> = challenges.observeChallenges()
        .map { list -> list.firstOrNull { it.id == challengeId } }
        .filterNotNull()
        .distinctUntilChanged()
        .flatMapLatest { challenge ->
            flow {
                val data = load(challenge)
                emitAll(
                    combine(
                        challenges.observeTicks(challengeId),
                        shown,
                        snapshotFlow { query },
                        challenges.observeBulkTick(challengeId),
                        combine(settings.bulkCard(challengeId), visit, ::Pair),
                    ) { ticks, (view, keep), text, bulk, (card, visit) ->
                        build(challenge, data, ticks, view, keep, text, bulk, card, visit)
                    },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetUiState.Loading)

    private fun build(
        challenge: ChallengeEntity,
        data: SetData,
        ticks: Set<String>,
        view: SetViewOptions,
        keep: Set<String>,
        text: String,
        bulk: ChallengeRepository.UndoableBulkTick? = null,
        card: BulkCard = BulkCard.New,
        visit: Visit = Visit(noteGoneFor = null),
    ): SetUiState.Ready {
        val level = challenge.level ?: ChallengeLevel.Set
        val off = counted(challenge, data)
        val orders = if (data.set == null) IllustratorOrders else SetOrders
        // Each visit starts in the first order: number order for a set, oldest set first for an illustrator.
        val ordered = if (view.order in orders) view else view.copy(order = orders.first())
        val counted = data.cards.filter { it.countedVersions(off).isNotEmpty() }
        val progress = progress(data, challenge, ticks)
        val kinds = if (level == ChallengeLevel.Set) emptyList() else counted.flatMap { it.countedVersions(off) }.map { it.kind }.distinct()
            .sortedBy { (listOf("normal", "holo") + EditionKinds + listOf("reverse", "reverse-pokeball", "reverse-masterball")).indexOf(it).let { i -> if (i < 0) 99 else i } }
        // A kind that's now switched off can't stay chosen.
        val effectiveView = if (ordered.kind != null && ordered.kind !in kinds) ordered.copy(kind = null) else ordered
        val has = counted.mapNotNull { it.has(ticks, level, off, effectiveView.kind) }
        val sections = if (data.set != null) {
            setSections(
                set = data.set,
                subsets = data.subsets,
                fromSetNames = data.setsById.mapValues { it.value.name },
                cards = data.cards,
                ticks = ticks,
                level = level,
                switchedOff = off,
                view = effectiveView,
                keep = keep,
                query = text,
            )
        } else {
            illustratorSections(data.cards, data.setsById, ticks, level, off, effectiveView, keep, text)
        }
        return SetUiState.Ready(
            setId = data.set?.id,
            illustratorId = data.illustratorId,
            title = data.title,
            code = data.set?.code,
            logoUrl = data.set?.let { if (it.kind == SetKind.McDonalds) null else TcgdexAssets.logo(it, data.language) },
            level = level,
            ticked = progress.ticked,
            total = progress.total,
            breakdown = progress.breakdown(level),
            sections = sections.map { section -> SetSectionUi(section.title, section.cards.map { it.toUi(data, ticks, off) }, section.subtitle) },
            view = effectiveView,
            kinds = kinds,
            counts = Triple(has.size, has.count { it }, has.count { !it }),
            searching = text.isNotBlank(),
            orders = orders,
            // Sets only for now: an illustrator's challenge shares this screen, and gets it later.
            offerBulk = data.set != null && (card == BulkCard.New || card == BulkCard.Offered) &&
                progress.total > 0 && (progress.ticked * 20 < progress.total || visit.cardShown),
            canBulkTick = data.set != null && progress.ticked < progress.total,
            afterBulk = data.set != null && bulk != null && bulk.id != visit.noteGoneFor,
            bulkStamp = bulkStamp(bulk, ticks),
            language = data.language,
        )
    }

    /** What the header counts: the versions (or cards, at the Set level) counted, and how many are ticked. */
    private fun progress(data: SetData, challenge: ChallengeEntity, ticks: Set<String>): SetProgress {
        val off = counted(challenge, data)
        val counted = data.cards.filter { it.countedVersions(off).isNotEmpty() }
        return setProgress(counted.flatMap { it.versions }, ticks, challenge.level ?: ChallengeLevel.Set, off)
    }

    private fun CatalogueCard.toUi(data: SetData, ticks: Set<String>, off: Set<String>): SetCardUi =
        toSetCardUi(data.setsById, data.ownNumbers, ticks, off, data.language)

    fun search(text: String) {
        query = text
    }

    fun show(filter: SetShow) = changeView { it.copy(show = filter) }

    fun showKind(kind: String?) = changeView { it.copy(kind = kind) }

    fun setOrder(order: SetOrder) = changeView { it.copy(order = order) }

    fun setTicked(version: CatalogueVersion, ticked: Boolean) {
        // Ticked in the list, it stays in the list until the view changes (as on the Dex Challenge).
        if (query.isBlank()) shown.update { it.copy(keep = it.keep + version.cardId) }
        tick(ticked) { challenges.setTicked(challengeId, version, ticked) }
        if (ticked) analytics.track(AnalyticsEvent.CardsCaught(data?.kind ?: ChallengeKind.Set, CatchSource.List, count = 1))
    }

    /** Start fresh: every tick in this set goes (the screen asked first), and the bulk tick card comes back. */
    fun startFresh() {
        shown.update { it.copy(keep = emptySet()) }
        viewModelScope.launch {
            challenges.clearTicks(challengeId)
            settings.setBulkCard(challengeId, BulkCard.New)
        }
    }

    /**
     * Changes in the one state that first holds a new bulk tick's ticks, and only then. Room tells of the ticks a moment
     * after the bulk tick is recorded, so a stamp sent with the record would reach the screen before the ticks, and the
     * rows would play their effects when the ticks came.
     */
    private fun bulkStamp(bulk: ChallengeRepository.UndoableBulkTick?, ticks: Set<String>): Long? {
        if (bulk == null) bulkShown = null else if (bulk.versions.all { it in ticks }) bulkShown = bulk.id
        return bulkShown
    }

    /**
     * The person left the set's screen for another (the level step, About, a bulk tick…), not just its card page: the note
     * after a bulk tick goes, and the bulk tick card is judged afresh when they're back.
     */
    fun leftScreen() {
        visit.value = Visit(noteGoneFor = challenges.bulkTickNow(challengeId))
    }

    /** The bulk tick card is on screen: its first showing on this set (again after Start fresh) is reported. */
    fun bulkCardShown() {
        if (!visit.value.cardShown) visit.update { it.copy(cardShown = true) }
        val ready = uiState.value as? SetUiState.Ready ?: return
        val setId = ready.setId ?: return
        if (settings.bulkCardNow(challengeId) != BulkCard.New) return
        settings.setBulkCard(challengeId, BulkCard.Offered)
        analytics.track(AnalyticsEvent.BulkTickOffered(setId, ready.level))
    }

    /** The bulk tick card's ×: gone for good on this set, until Start fresh. The ⋯ menu still has it. */
    fun closeBulkCard() {
        val ready = uiState.value as? SetUiState.Ready ?: return
        val setId = ready.setId ?: return
        // A quick second tap on × finds it closed already: one report.
        val card = settings.bulkCardNow(challengeId)
        if (card == BulkCard.Closed || card == BulkCard.Used) return
        settings.setBulkCard(challengeId, BulkCard.Closed)
        analytics.track(AnalyticsEvent.BulkTickClosed(setId, ready.level))
    }

    /** The Set level's one tick on a card: ticks its own print, or unticks every version (setLevelTick). */
    fun setCardTicked(cardId: String, ticked: Boolean) {
        if (query.isBlank()) shown.update { it.copy(keep = it.keep + cardId) }
        tick(ticked) {
            val data = data ?: return@tick
            val card = data.cards.firstOrNull { it.id == cardId } ?: return@tick
            val challenge = current() ?: return@tick
            val ticks = challenges.observeTicks(challengeId).first()
            challenges.setTicked(challengeId, card.setLevelTick(ticks, counted(challenge, data), ticked))
        }
        if (ticked) analytics.track(AnalyticsEvent.CardsCaught(data?.kind ?: ChallengeKind.Set, CatchSource.List, count = 1))
    }

    private fun changeView(change: (SetViewOptions) -> SetViewOptions) {
        shown.update { Shown(change(it.view), keep = emptySet()) }
    }

    /**
     * Writes a tick (or untick) under the repository's tick lock, which every screen's writes share (the bulk tick's
     * too); the tick that fills the set reports it completed.
     */
    private fun tick(ticked: Boolean, write: suspend () -> Unit) {
        viewModelScope.launch { challenges.writeTicks(challengeId, adds = ticked, complete = ::isComplete, write = write) }
    }

    private suspend fun current(): ChallengeEntity? = challenges.observeChallenges().first().firstOrNull { it.id == challengeId }

    /** Whether everything [challenge] counts is in [ticks]; null until the set has loaded. */
    private fun isComplete(challenge: ChallengeEntity, ticks: Set<String>): Boolean? {
        val data = data ?: return null
        val progress = progress(data, challenge, ticks)
        return progress.total > 0 && progress.ticked >= progress.total
    }

    /** The screen's list ↔ binder button. The layout itself is view state, kept by the screen. */
    fun layoutSwitched(binder: Boolean) {
        val ready = uiState.value as? SetUiState.Ready ?: return
        analytics.track(AnalyticsEvent.LayoutSwitched(layout(binder), ready.setId, ready.level, ready.illustratorId))
    }

    /** A card's page opened from the list or the binder. */
    fun cardOpened(fromBinder: Boolean) {
        val ready = uiState.value as? SetUiState.Ready ?: return
        analytics.track(AnalyticsEvent.CardPageOpened(layout(fromBinder), ready.setId, ready.level, ready.illustratorId))
    }

    /** The back-to-top button, in the list or the binder. */
    fun backToTop(binder: Boolean) {
        val ready = uiState.value as? SetUiState.Ready ?: return
        val list = when {
            ready.illustratorId == null -> if (binder) CardList.SetBinder else CardList.SetList
            else -> if (binder) CardList.IllustratorBinder else CardList.IllustratorList
        }
        analytics.track(AnalyticsEvent.BackToTopUsed(list, ready.setId, ready.illustratorId))
    }

    private fun layout(binder: Boolean) = if (binder) SetLayout.Binder else SetLayout.List
}

/** Each set's card numbers, without cards filed from another set: where images could clash. */
internal fun ownNumbers(cards: List<CatalogueCard>): Map<String, Set<String>> =
    cards.filter { it.fromSetId == null }.groupBy { it.setId }.mapValues { (_, c) -> c.mapTo(HashSet()) { it.number } }

/** A card as a set's screen and its preview show it: the versions [off] leaves counted, ticked from [ticks]. */
internal fun CatalogueCard.toSetCardUi(
    setsById: Map<String, CardSet>,
    ownNumbers: Map<String, Set<String>>,
    ticks: Set<String>,
    off: Set<String>,
    language: CardLanguage = CardLanguage.English,
): SetCardUi {
    val folder = TcgdexAssets.imageFolder(this, setsById) { ownNumbers[it].orEmpty() }
    val code = setsById[setId]?.code
    return SetCardUi(
        id = id,
        name = name,
        number = printedNumber ?: listOfNotNull(code, number).joinToString(" "),
        rarity = rarity,
        type = designType(types.getOrNull(0)),
        type2 = designType(types.getOrNull(1)),
        types = types,
        subtype = subtypeLabel(this),
        illustrator = illustrator,
        lowImage = folder?.let { TcgdexAssets.card(it, this, language = language) },
        highImage = folder?.let { TcgdexAssets.card(it, this, high = true, language = language) },
        versions = countedVersions(off).let { counted ->
            counted.map { v ->
                val label = versionLabel(v, counted)
                VersionUi(v, label.short, label.long, v.id in ticks)
            }
        },
    )
}
