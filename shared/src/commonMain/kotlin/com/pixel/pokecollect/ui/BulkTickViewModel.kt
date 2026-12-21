package com.pixel.pokecollect.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.BulkTickSource
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.data.BulkBox
import com.pixel.pokecollect.data.BulkPiece
import com.pixel.pokecollect.data.BulkPieceOf
import com.pixel.pokecollect.data.ChallengeEntity
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.EditionKinds
import com.pixel.pokecollect.data.bulkAdds
import com.pixel.pokecollect.data.bulkPieces
import com.pixel.pokecollect.data.countedOff
import com.pixel.pokecollect.data.countsWith
import com.pixel.pokecollect.data.isComplete
import com.pixel.pokecollect.data.setProgress
import com.pixel.pokecollect.data.subsetTitle
import com.pixel.pokecollect.settings.BulkCard
import com.pixel.pokecollect.settings.SettingsRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A row on the bulk tick screen: what it is, how many cards, and whether it's chosen or all ticked already. */
data class BulkRowUi(val key: String, val label: String, val count: String, val done: Boolean, val chosen: Boolean)

sealed interface BulkTickUiState {
    data object Loading : BulkTickUiState

    data class Ready(
        /** The set's name. */
        val title: String,
        val level: ChallengeLevel,
        /** "Cards": each card's own print, a row per regular rarity, rarity group and subset. */
        val cards: List<BulkRowUi>,
        /** What a "Cards" row ticks: "Each card's own print.", or "Each card's Unlimited print." beside editions. */
        val cardsNote: String,
        /** "Versions", at Master only: a row per kind beside the cards' own prints (reverses, 1st Edition, Shadowless). */
        val versions: List<BulkRowUi>,
        /** What the chosen rows add: versions at Master, cards at the Set level. */
        val adding: Int,
    ) : BulkTickUiState {
        /** "Tick 558 versions", or what to do while nothing is chosen. */
        val button: String get() = if (adding == 0) "Choose what you have" else "Tick ${counted(adding, level)}"
    }
}

/** What a bulk tick did: for the snackbar with its Undo. */
data class BulkTickResult(val added: Int, val level: ChallengeLevel) {
    val message: String get() = "Ticked ${counted(added, level)}"
}

/** "558 versions" at Master, "42 cards" at the Set level. */
private fun counted(n: Int, level: ChallengeLevel): String = when (level) {
    ChallengeLevel.Master -> if (n == 1) "1 version" else "$n versions"
    ChallengeLevel.Set -> if (n == 1) "1 card" else "$n cards"
}

/**
 * Tick in bulk (Kevin, 2026-12-18 and 12-21): "What do you already have?", a set's pieces as check boxes, none
 * chosen to begin with (no "Choose all": choosing each rarity you have is the satisfying part). It only ever adds
 * ticks, in one write, then the set's screen comes back with its view as it was, and a snackbar offers Undo.
 */
class BulkTickViewModel(
    private val challengeId: Long,
    private val source: BulkTickSource,
    private val catalogue: CatalogueRepository,
    private val challenges: ChallengeRepository,
    private val settings: SettingsRepository,
    private val analytics: Analytics,
) : ViewModel() {

    private class Loaded(val challenge: ChallengeEntity, val set: CardSet, val subsets: List<CardSet>, val cards: List<CatalogueCard>) {
        val level: ChallengeLevel get() = challenge.level ?: ChallengeLevel.Set
        val off: Set<String> get() = challenge.countedOff
    }

    private val loaded = MutableStateFlow<Loaded?>(null)

    /** The rows chosen, by [BulkPiece.key]. */
    private val chosen = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            val challenge = challenges.observeChallenges().first().firstOrNull { it.id == challengeId } ?: return@launch
            val setId = challenge.setId ?: return@launch
            val set = catalogue.sets().firstOrNull { it.id == setId } ?: return@launch
            val data = Loaded(challenge, set, catalogue.subsets(setId), catalogue.cards(setId))
            // Reported before the rows show, so it always comes before the bulk tick it may lead to.
            val progress = progress(data, challenges.observeTicks(challengeId).first())
            analytics.track(AnalyticsEvent.BulkTickOpened(source, setId, data.level, progress.ticked, progress.total))
            loaded.value = data
        }
    }

    val uiState: StateFlow<BulkTickUiState> = combine(loaded.filterNotNull(), challenges.observeTicks(challengeId), chosen) { data, ticks, chosen ->
        val pieces = pieces(data, ticks)
        fun rows(box: BulkBox) = pieces.filter { it.box == box }.map { piece ->
            BulkRowUi(piece.key, label(piece.of, data), countLine(piece), piece.done, piece.key in chosen && !piece.done)
        }
        val hasEditions = data.level == ChallengeLevel.Master && data.cards.any { card -> card.versions.any { it.kind in EditionKinds && it.countsWith(data.off) } }
        BulkTickUiState.Ready(
            title = data.set.name,
            level = data.level,
            cards = rows(BulkBox.Cards),
            cardsNote = if (hasEditions) "Each card's Unlimited print." else "Each card's own print.",
            versions = rows(BulkBox.Versions),
            adding = adds(data, pieces, ticks, chosen).size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BulkTickUiState.Loading)

    fun toggle(key: String) = chosen.update { if (key in it) it - key else it + key }

    /** True from the first tap until it's written: a second tap mustn't tick (or report) twice. */
    private var confirming = false

    /**
     * Ticks what the chosen rows add, in one write under the repository's tick lock, then [onDone]: the screen goes
     * back only once it's written, so the set's rows never see the ticks arrive (no catch effects). Leaving meanwhile
     * doesn't cancel the write or its reports, which finish on their own; [onDone] is then skipped, as the set's screen
     * is already back (with its note, without the snackbar).
     */
    fun confirm(onDone: (BulkTickResult) -> Unit) {
        val data = loaded.value ?: return
        val ready = uiState.value as? BulkTickUiState.Ready ?: return
        if (confirming || ready.adding == 0) return
        confirming = true
        viewModelScope.launch {
            val added = withContext(NonCancellable) { write(data) }
            if (isActive) onDone(BulkTickResult(added, data.level))
        }
    }

    private suspend fun write(data: Loaded): Int {
        val ticks = challenges.observeTicks(challengeId).first()
        val pieces = pieces(data, ticks)
        val picked = pieces.filter { it.key in chosen.value && !it.done }
        val before = progress(data, ticks)
        fun countOf(of: (BulkPieceOf) -> Boolean) = picked.count { of(it.of) }
        val complete = { challenge: ChallengeEntity, now: Set<String> ->
            isComplete(data.cards, now, challenge.level ?: ChallengeLevel.Set, challenge.countedOff)
        }
        return challenges.bulkTick(challengeId, bulkAdds(picked, data.cards, ticks, data.level, data.off), complete) { added ->
            // Used, so the set's card goes; one closed with × stays closed.
            if (settings.bulkCardNow(challengeId) != BulkCard.Closed) settings.setBulkCard(challengeId, BulkCard.Used)
            // Before challenge_completed, which the repository reports next if this filled the set.
            val setId = data.challenge.setId ?: return@bulkTick
            analytics.track(
                AnalyticsEvent.BulkTicked(
                    source = source,
                    setId = setId,
                    level = data.level,
                    rows = pieces.count { !it.done },
                    rowsChosen = picked.size,
                    raritiesChosen = countOf { it is BulkPieceOf.Rarity },
                    groupsChosen = countOf { it is BulkPieceOf.Group },
                    subsetsChosen = countOf { it is BulkPieceOf.Subset },
                    versionRowsChosen = countOf { it is BulkPieceOf.Kind || it == BulkPieceOf.SecondPrints },
                    versionsAdded = added,
                    ticksBefore = before.ticked,
                    total = before.total,
                ),
            )
        }
    }

    private fun pieces(data: Loaded, ticks: Set<String>): List<BulkPiece> =
        bulkPieces(data.set, data.subsets, data.cards, ticks, data.level, data.off)

    private fun adds(data: Loaded, pieces: List<BulkPiece>, ticks: Set<String>, chosen: Set<String>) =
        bulkAdds(pieces.filter { it.key in chosen && !it.done }, data.cards, ticks, data.level, data.off)

    private fun progress(data: Loaded, ticks: Set<String>) = setProgress(data.cards.flatMap { it.versions }, ticks, data.level, data.off)

    private fun label(of: BulkPieceOf, data: Loaded): String = when (of) {
        is BulkPieceOf.Rarity -> rarityRowLabel(of.rarity)
        is BulkPieceOf.Group -> rarityGroupLabel(of.group)
        is BulkPieceOf.Subset -> data.subsets.firstOrNull { it.id == of.setId }?.let { subsetTitle(it.name, data.set.name) } ?: of.setId
        // As the level step names them: "Energy reverses", "1st Edition".
        is BulkPieceOf.Kind -> kindLabel(of.kind).long.let { if (of.kind in EditionKinds) it else it + "s" }
        BulkPieceOf.SecondPrints -> "Second prints"
    }

    /** "84 cards", "84 cards · 12 ticked", "84 cards · all ticked". At Master a "Versions" row counts versions. */
    private fun countLine(piece: BulkPiece): String {
        val size = if (piece.box == BulkBox.Versions && piece.versions.size != piece.cards) piece.versions.size else piece.cards
        val unit = if (piece.box == BulkBox.Versions && piece.versions.size != piece.cards) "version" else "card"
        val total = if (size == 1) "1 $unit" else "$size ${unit}s"
        return when {
            piece.done -> "$total · all ticked"
            piece.ticked > 0 -> "$total · ${piece.ticked} ticked"
            else -> total
        }
    }
}

/**
 * A row of a set's regular cards on the bulk tick screen, by their rarity: "Commons", "Rares", "Holo rares",
 * "ACE SPEC rares"; "Cards" for cards printed without one (McDonald's).
 */
internal fun rarityRowLabel(rarity: String?): String = when {
    rarity == null -> "Cards"
    rarity == "Rare" -> "Rares"
    rarity.endsWith(" Rare") -> rarity.removeSuffix(" Rare") + " rares"
    rarity == "Common" || rarity == "Uncommon" || rarity == "Promo" -> rarity + "s"
    else -> rarity
}
