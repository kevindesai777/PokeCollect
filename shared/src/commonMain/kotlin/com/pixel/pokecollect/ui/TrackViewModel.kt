package com.pixel.pokecollect.ui

import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import com.pixel.pokecollect.catalogue.searchWords
import com.pixel.pokecollect.catalogue.IllustratorSummary
import com.pixel.pokecollect.catalogue.Illustrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.Era
import com.pixel.pokecollect.catalogue.SetKind
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.CollectionRepository
import com.pixel.pokecollect.images.TcgdexAssets
import com.pixel.pokecollect.settings.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A trackable set in the picker. Counts include its subsets (Trainer Gallery…), as tracking it does. */
data class SetRow(
    val set: CardSet,
    val cards: Int,
    val master: Int,
    val month: String,
    /** Null where TCGdex has no logo (McDonald's sets): the row shows the set's code. */
    val logoUrl: String?,
    /** Set when it's already tracked: the row says "Tracking" and opens it. */
    val challengeId: Long?,
)

data class EraRow(val era: Era, val years: String, val sets: List<SetRow>)

sealed interface TrackUiState {
    data object Loading : TrackUiState

    data class Ready(
        /** Newest first, each era's sets newest first. */
        val eras: List<EraRow>,
        /** The search's matches while [searching]. */
        val results: List<SetRow>,
        val searching: Boolean,
        /** The language listed: its sets, under their names in it. */
        val language: CardLanguage = CardLanguage.English,
        /** The languages to choose from; just English (and no choice on screen) in a build without another's names. */
        val languages: List<CardLanguage> = listOf(CardLanguage.English),
    ) : TrackUiState
}

/** An illustrator in the picker, and their challenge's ID when they're tracked. */
data class IllustratorRow(val illustrator: Illustrator, val cards: Int, val versions: Int, val years: String, val challengeId: Long?) {
    /** "211 cards · 409 versions · 2001–2026". */
    val counts: String
        get() = listOf(
            if (cards == 1) "1 card" else "${cards.withThousands()} cards",
            if (versions == 1) "1 version" else "${versions.withThousands()} versions",
            years,
        ).joinToString(" · ")
}

/** The picker's order (Kevin, 2026-12-17): most cards first, as A to Z opens on "0313" and two Pikachu Projects. */
enum class IllustratorPickOrder(val label: String) { MostCards("Most cards"), AToZ("A–Z") }

sealed interface IllustratorPickUiState {
    data object Loading : IllustratorPickUiState

    data class Ready(val rows: List<IllustratorRow>, val order: IllustratorPickOrder, val searching: Boolean) : IllustratorPickUiState
}

/** The illustrator picker: everyone, most cards first or A to Z, and a search by any word of the name. */
class IllustratorPickerViewModel(
    private val catalogue: CatalogueRepository,
    private val challenges: ChallengeRepository,
) : ViewModel() {

    /** Compose state: a text field must read back what was typed in the same frame. */
    var query by mutableStateOf("")
        private set

    /** Not saved: each visit starts at most cards first. */
    private val order = MutableStateFlow(IllustratorPickOrder.MostCards)

    private val everyone = flow { emit(catalogue.illustratorSummaries()) }

    val uiState: StateFlow<IllustratorPickUiState> =
        combine(everyone, challenges.observeChallenges(), order, snapshotFlow { query }) { all, tracked, order, text ->
            val tracking = tracked.mapNotNull { c -> c.illustratorId?.let { it to c.id } }.toMap()
            val words = searchWords(text)
            val rows = all
                .filter { summary -> words.all { w -> searchWords(summary.illustrator.name).any { it.startsWith(w) } } }
                .sortedWith(
                    when (order) {
                        IllustratorPickOrder.MostCards -> compareByDescending<IllustratorSummary> { it.cards }.thenBy { searchWords(it.illustrator.name).joinToString(" ") }
                        // A to Z by the letters of the name: "Big Mama" Tagawa under B, Mékayu among the Ms.
                        IllustratorPickOrder.AToZ -> compareBy<IllustratorSummary> { searchWords(it.illustrator.name).joinToString(" ") }.thenBy { it.illustrator.id }
                    },
                )
                .map { s ->
                    val years = if (s.firstYear == s.lastYear) s.firstYear else "${s.firstYear}–${s.lastYear}"
                    IllustratorRow(s.illustrator, s.cards, s.versions, years, tracking[s.illustrator.id])
                }
            IllustratorPickUiState.Ready(rows, order, searching = text.isNotBlank())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IllustratorPickUiState.Loading)

    fun search(text: String) {
        query = text
    }

    fun setOrder(order: IllustratorPickOrder) {
        this.order.value = order
    }
}

/** The set picker, an era's sets, and the "Track something" question. */
class TrackViewModel(
    private val catalogue: CatalogueRepository,
    private val challenges: ChallengeRepository,
    private val collection: CollectionRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    /** Compose state: a text field must read back what was typed in the same frame. */
    var query by mutableStateOf("")
        private set

    private class Listed(val language: CardLanguage, val languages: List<CardLanguage>, val sets: List<CardSet>, val eras: List<Era>)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val listed = settings.setLanguage.flatMapLatest { chosen ->
        flow {
            val languages = catalogue.languages()
            // Chosen in a build that had it: English until it's back.
            val language = chosen.takeIf { it in languages } ?: CardLanguage.English
            emit(Listed(language, languages, catalogue.printedIn(language), catalogue.eras()))
        }
    }

    val uiState: StateFlow<TrackUiState> =
        combine(listed, challenges.observeChallenges(), snapshotFlow { query }) { listed, tracked, text ->
            val all = listed.sets
            val language = listed.language
            val tracking = tracked.filter { it.kind == ChallengeKind.Set && it.language == language }.associate { it.setId to it.id }
            val subsets = all.filter { it.kind == SetKind.Subset }.groupBy { it.parentSetId }
            fun row(set: CardSet): SetRow {
                val parts = listOf(set) + subsets[set.id].orEmpty()
                return SetRow(
                    set = set,
                    cards = parts.sumOf { it.cardCount },
                    master = parts.sumOf { it.masterCount },
                    month = releaseMonth(set.releaseDate),
                    logoUrl = if (set.kind == SetKind.McDonalds) null else TcgdexAssets.logo(set, language),
                    challengeId = tracking[set.id],
                )
            }
            val trackable = all.filter { it.isTrackable }
            TrackUiState.Ready(
                eras = listed.eras.sortedByDescending { it.sortOrder }.filter { era -> language == CardLanguage.English || trackable.any { it.eraId == era.id } }.map { era ->
                    val members = trackable.filter { it.eraId == era.id }.sortedByDescending { it.releaseDate }
                    val years = members.map { it.releaseDate.take(4) }.distinct().sorted()
                    EraRow(era, years.firstOrNull()?.let { first -> if (first == years.last()) first else "$first–${years.last()}" } ?: "", members.map(::row))
                },
                results = if (text.isBlank()) emptyList() else catalogue.search(text, language).map(::row),
                searching = text.isNotBlank(),
                language = language,
                languages = listed.languages,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrackUiState.Loading)

    fun setLanguage(language: CardLanguage) = settings.setSetLanguage(language)

    fun search(text: String) {
        query = text
    }

    /**
     * The Dex Challenge choice. With nothing caught it's only a look ([onOpen] with false): the Dex
     * Challenge starts with its first card, and Back returns here. With progress (it was removed from
     * home) it's back on home at once ([onOpen] with true), as a set tracked again is.
     */
    fun openDexChallenge(onOpen: (started: Boolean) -> Unit) {
        viewModelScope.launch {
            val back = dexOpening(collection.anyCaught()) == DexOpening.BackOnHome
            if (back) challenges.startDexChallenge()
            onOpen(back)
        }
    }
}
