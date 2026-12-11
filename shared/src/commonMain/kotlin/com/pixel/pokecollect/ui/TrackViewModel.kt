package com.pixel.pokecollect.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.Era
import com.pixel.pokecollect.catalogue.SetKind
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.CollectionRepository
import com.pixel.pokecollect.images.TcgdexAssets
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    ) : TrackUiState
}

/** The set picker, an era's sets, and the two-choice question. */
class TrackViewModel(
    private val catalogue: CatalogueRepository,
    private val challenges: ChallengeRepository,
    private val collection: CollectionRepository,
) : ViewModel() {

    /** Compose state: a text field must read back what was typed in the same frame. */
    var query by mutableStateOf("")
        private set

    private val sets = flow { emit(catalogue.sets() to catalogue.eras()) }

    val uiState: StateFlow<TrackUiState> =
        combine(sets, challenges.observeChallenges(), snapshotFlow { query }) { (all, eras), tracked, text ->
            val tracking = tracked.filter { it.kind == ChallengeKind.Set }.associate { it.setId to it.id }
            val subsets = all.filter { it.kind == SetKind.Subset }.groupBy { it.parentSetId }
            fun row(set: CardSet): SetRow {
                val parts = listOf(set) + subsets[set.id].orEmpty()
                return SetRow(
                    set = set,
                    cards = parts.sumOf { it.cardCount },
                    master = parts.sumOf { it.masterCount },
                    month = releaseMonth(set.releaseDate),
                    logoUrl = if (set.kind == SetKind.McDonalds) null else TcgdexAssets.logo(set),
                    challengeId = tracking[set.id],
                )
            }
            val trackable = all.filter { it.isTrackable }
            TrackUiState.Ready(
                eras = eras.sortedByDescending { it.sortOrder }.map { era ->
                    val members = trackable.filter { it.eraId == era.id }.sortedByDescending { it.releaseDate }
                    val years = members.map { it.releaseDate.take(4) }.distinct().sorted()
                    EraRow(era, years.firstOrNull()?.let { first -> if (first == years.last()) first else "$first–${years.last()}" } ?: "", members.map(::row))
                },
                results = if (text.isBlank()) emptyList() else catalogue.search(text).map(::row),
                searching = text.isNotBlank(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrackUiState.Loading)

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
