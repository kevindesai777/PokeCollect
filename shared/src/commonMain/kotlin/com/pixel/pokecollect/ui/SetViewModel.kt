package com.pixel.pokecollect.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.CatchSource
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.catalogue.SetKind
import com.pixel.pokecollect.data.ChallengeEntity
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.SetOrder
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
        /** Each set's card numbers, without cards filed from another set: where images could clash. */
        val ownNumbers: Map<String, Set<String>> =
            cards.filter { it.fromSetId == null }.groupBy { it.setId }.mapValues { (_, c) -> c.mapTo(HashSet()) { it.number } }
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
        val progress = setProgress(counted.flatMap { it.versions }, ticks, level, off)
        val kinds = if (level == ChallengeLevel.Set) emptyList() else counted.flatMap { it.countedVersions(off) }.map { it.kind }.distinct()
            .sortedBy { listOf("normal", "holo", "reverse", "reverse-pokeball", "reverse-masterball").indexOf(it).let { i -> if (i < 0) 99 else i } }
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

    private fun CatalogueCard.toUi(data: SetData, ticks: Set<String>, off: Set<String>): SetCardUi {
        val folder = TcgdexAssets.imageFolder(this, data.setsById) { data.ownNumbers[it].orEmpty() }
        val code = data.setsById[setId]?.code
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
            versions = countedVersions(off).map { v ->
                val label = kindLabel(v.kind)
                VersionUi(v, label.short, label.long, v.id in ticks)
            },
        )
    }

    fun search(text: String) {
        query = text
    }

    fun show(filter: SetShow) = changeView { it.copy(show = filter) }

    fun showKind(kind: String?) = changeView { it.copy(kind = kind) }

    fun setOrder(order: SetOrder) = changeView { it.copy(order = order) }

    fun setTicked(version: CatalogueVersion, ticked: Boolean) {
        // Ticked in the list, it stays in the list until the view changes (as on the Dex Challenge).
        if (query.isBlank()) shown.update { it.copy(keep = it.keep + version.cardId) }
        viewModelScope.launch { challenges.setTicked(challengeId, version, ticked) }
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
        viewModelScope.launch {
            val card = data?.cards?.firstOrNull { it.id == cardId } ?: return@launch
            val challenge = challenges.observeChallenges().first().firstOrNull { it.id == challengeId } ?: return@launch
            val ticks = challenges.observeTicks(challengeId).first()
            challenges.setTicked(challengeId, card.setLevelTick(ticks, challenge.countedOff, ticked))
        }
        if (ticked) analytics.track(AnalyticsEvent.CardsCaught(ChallengeKind.Set, CatchSource.List, count = 1))
    }

    private fun changeView(change: (SetViewOptions) -> SetViewOptions) {
        shown.update { Shown(change(it.view), keep = emptySet()) }
    }
}
