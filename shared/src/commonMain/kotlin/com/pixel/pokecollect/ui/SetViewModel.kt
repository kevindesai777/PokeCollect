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
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.catalogue.SetKind
import com.pixel.pokecollect.data.ChallengeEntity
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.EditionKinds
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.SetOrder
import com.pixel.pokecollect.data.SetProgress
import com.pixel.pokecollect.data.SetShow
import com.pixel.pokecollect.data.SetViewOptions
import com.pixel.pokecollect.data.countedOff
import com.pixel.pokecollect.data.countedVersions
import com.pixel.pokecollect.data.has
import com.pixel.pokecollect.data.setProgress
import com.pixel.pokecollect.data.setLevelTick
import com.pixel.pokecollect.data.setSections
import com.pixel.pokecollect.images.TcgdexAssets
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

data class SetSectionUi(val title: String?, val cards: List<SetCardUi>)

sealed interface SetUiState {
    data object Loading : SetUiState

    data class Ready(
        val setId: String,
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
    ) : SetUiState {
        /** Every card on screen, in order: what the card page swipes through. */
        val cards: List<SetCardUi> get() = sections.flatMap { it.cards }
    }
}

/** A set challenge's screen and its card page. One per challenge (Navigation 3 keeps one per entry). */
class SetViewModel(
    private val challengeId: Long,
    private val catalogue: CatalogueRepository,
    private val challenges: ChallengeRepository,
    private val analytics: Analytics,
) : ViewModel() {

    private class SetData(
        val set: CardSet,
        val subsets: List<CardSet>,
        val cards: List<CatalogueCard>,
        val setsById: Map<String, CardSet>,
    ) {
        val ownNumbers: Map<String, Set<String>> = ownNumbers(cards)
    }

    /** The view, plus the cards ticked or unticked on screen since it last changed (they stay put). */
    private val shown = MutableStateFlow(Shown(SetViewOptions(), keep = emptySet()))

    private data class Shown(val view: SetViewOptions, val keep: Set<String>)

    var query by mutableStateOf("")
        private set

    private var data: SetData? = null

    private suspend fun load(setId: String): SetData = data ?: run {
        val all = catalogue.sets()
        SetData(
            set = requireNotNull(all.firstOrNull { it.id == setId }),
            subsets = catalogue.subsets(setId),
            cards = catalogue.cards(setId),
            setsById = all.associateBy { it.id },
        ).also { data = it }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SetUiState> = challenges.observeChallenges()
        .map { list -> list.firstOrNull { it.id == challengeId } }
        .filterNotNull()
        .distinctUntilChanged()
        .flatMapLatest { challenge ->
            flow {
                val data = load(requireNotNull(challenge.setId))
                emitAll(
                    combine(challenges.observeTicks(challengeId), shown, snapshotFlow { query }) { ticks, (view, keep), text ->
                        build(challenge, data, ticks, view, keep, text)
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
    ): SetUiState.Ready {
        val level = challenge.level ?: ChallengeLevel.Set
        val off = challenge.countedOff
        val counted = data.cards.filter { it.countedVersions(off).isNotEmpty() }
        val progress = progress(data, challenge, ticks)
        val kinds = if (level == ChallengeLevel.Set) emptyList() else counted.flatMap { it.countedVersions(off) }.map { it.kind }.distinct()
            .sortedBy { (listOf("normal", "holo") + EditionKinds + listOf("reverse", "reverse-pokeball", "reverse-masterball")).indexOf(it).let { i -> if (i < 0) 99 else i } }
        // A kind that's now switched off can't stay chosen.
        val effectiveView = if (view.kind != null && view.kind !in kinds) view.copy(kind = null) else view
        val has = counted.mapNotNull { it.has(ticks, level, off, effectiveView.kind) }
        val sections = setSections(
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
        return SetUiState.Ready(
            setId = data.set.id,
            title = data.set.name,
            code = data.set.code,
            logoUrl = if (data.set.kind == SetKind.McDonalds) null else TcgdexAssets.logo(data.set),
            level = level,
            ticked = progress.ticked,
            total = progress.total,
            breakdown = progress.breakdown(level),
            sections = sections.map { section -> SetSectionUi(section.title, section.cards.map { it.toUi(data, ticks, off) }) },
            view = effectiveView,
            kinds = kinds,
            counts = Triple(has.size, has.count { it }, has.count { !it }),
            searching = text.isNotBlank(),
        )
    }

    /** What the header counts: the versions (or cards, at the Set level) counted, and how many are ticked. */
    private fun progress(data: SetData, challenge: ChallengeEntity, ticks: Set<String>): SetProgress {
        val off = challenge.countedOff
        val counted = data.cards.filter { it.countedVersions(off).isNotEmpty() }
        return setProgress(counted.flatMap { it.versions }, ticks, challenge.level ?: ChallengeLevel.Set, off)
    }

    private fun CatalogueCard.toUi(data: SetData, ticks: Set<String>, off: Set<String>): SetCardUi =
        toSetCardUi(data.setsById, data.ownNumbers, ticks, off)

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
        if (ticked) analytics.track(AnalyticsEvent.CardsCaught(ChallengeKind.Set, CatchSource.List, count = 1))
    }

    /** Start fresh: every tick in this set goes (the screen asked first). */
    fun startFresh() {
        shown.update { it.copy(keep = emptySet()) }
        viewModelScope.launch { challenges.clearTicks(challengeId) }
    }

    /** The Set level's one tick on a card: ticks its own print, or unticks every version (setLevelTick). */
    fun setCardTicked(cardId: String, ticked: Boolean) {
        if (query.isBlank()) shown.update { it.copy(keep = it.keep + cardId) }
        tick(ticked) {
            val card = data?.cards?.firstOrNull { it.id == cardId } ?: return@tick
            val challenge = current() ?: return@tick
            val ticks = challenges.observeTicks(challengeId).first()
            challenges.setTicked(challengeId, card.setLevelTick(ticks, challenge.countedOff, ticked))
        }
        if (ticked) analytics.track(AnalyticsEvent.CardsCaught(ChallengeKind.Set, CatchSource.List, count = 1))
    }

    private fun changeView(change: (SetViewOptions) -> SetViewOptions) {
        shown.update { Shown(change(it.view), keep = emptySet()) }
    }

    /** One tick at a time, so two quick ones can't both see the last version go in. */
    private val ticking = Mutex()

    /** Writes a tick (or untick); the tick that fills the set reports it completed. */
    private fun tick(ticked: Boolean, write: suspend () -> Unit) {
        viewModelScope.launch {
            ticking.withLock {
                val before = if (ticked) completion() else null
                write()
                if (before?.second == false) {
                    val (challenge, complete) = completion() ?: return@withLock
                    val setId = challenge.setId
                    if (complete && setId != null) {
                        analytics.track(AnalyticsEvent.ChallengeCompleted(ChallengeKind.Set, setId, challenge.level ?: ChallengeLevel.Set))
                    }
                }
            }
        }
    }

    private suspend fun current(): ChallengeEntity? = challenges.observeChallenges().first().firstOrNull { it.id == challengeId }

    /** The challenge, and whether everything it counts is ticked; null until the set has loaded. */
    private suspend fun completion(): Pair<ChallengeEntity, Boolean>? {
        val data = data ?: return null
        val challenge = current() ?: return null
        val progress = progress(data, challenge, challenges.observeTicks(challengeId).first())
        return challenge to (progress.total > 0 && progress.ticked >= progress.total)
    }

    /** The screen's list ↔ binder button. The layout itself is view state, kept by the screen. */
    fun layoutSwitched(binder: Boolean) {
        val ready = uiState.value as? SetUiState.Ready ?: return
        analytics.track(AnalyticsEvent.LayoutSwitched(layout(binder), ready.setId, ready.level))
    }

    /** A card's page opened from the list or the binder. */
    fun cardOpened(fromBinder: Boolean) {
        val ready = uiState.value as? SetUiState.Ready ?: return
        analytics.track(AnalyticsEvent.CardPageOpened(layout(fromBinder), ready.setId, ready.level))
    }

    /** The back-to-top button, in the list or the binder. */
    fun backToTop(binder: Boolean) {
        val ready = uiState.value as? SetUiState.Ready ?: return
        analytics.track(AnalyticsEvent.BackToTopUsed(if (binder) CardList.SetBinder else CardList.SetList, ready.setId))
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
        lowImage = folder?.let { TcgdexAssets.card(it, this) },
        highImage = folder?.let { TcgdexAssets.card(it, this, high = true) },
        versions = countedVersions(off).let { counted ->
            counted.map { v ->
                val label = versionLabel(v, counted)
                VersionUi(v, label.short, label.long, v.id in ticks)
            }
        },
    )
}
