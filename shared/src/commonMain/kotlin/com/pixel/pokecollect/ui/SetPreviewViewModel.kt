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
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.SetOrder
import com.pixel.pokecollect.data.SetViewOptions
import com.pixel.pokecollect.data.setSections
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

sealed interface SetPreviewUiState {
    data object Loading : SetPreviewUiState

    data class Ready(
        val title: String,
        /** Every card in the set and its subsets. */
        val cardCount: Int,
        val sections: List<SetSectionUi>,
        val order: SetOrder,
        val searching: Boolean,
    ) : SetPreviewUiState {
        /** Every card on screen, in order: what the card page swipes through. */
        val cards: List<SetCardUi> get() = sections.flatMap { it.cards }
    }
}

/**
 * A set's cards before tracking it (Kevin, 2026-12-13), opened from the Set or Master step, whose
 * choice waits underneath: every card, subsets included, nothing ticked. A rarity order groups the
 * whole set by rarity, so the chase cards come first.
 */
class SetPreviewViewModel(
    private val setId: String,
    private val catalogue: CatalogueRepository,
    private val analytics: Analytics,
) : ViewModel() {

    private class Loaded(val set: CardSet, val subsets: List<CardSet>, val cards: List<CatalogueCard>, val setsById: Map<String, CardSet>) {
        val ownNumbers = ownNumbers(cards)
        val setNames = setsById.mapValues { it.value.name }
    }

    private var data: Loaded? = null

    private suspend fun load(): Loaded = data ?: run {
        val all = catalogue.sets()
        Loaded(
            set = requireNotNull(all.firstOrNull { it.id == setId }),
            subsets = catalogue.subsets(setId),
            cards = catalogue.cards(setId),
            setsById = all.associateBy { it.id },
        ).also { data = it }
    }

    /** Not saved: each preview starts in number order, as a set's screen does. */
    private val order = MutableStateFlow(SetOrder.NumberUp)

    var query by mutableStateOf("")
        private set

    // For the event sent as the preview closes.
    private var cardsOpened = 0
    private var sortedByRarity = false

    val uiState: StateFlow<SetPreviewUiState> = flow {
        val data = load()
        emitAll(combine(order, snapshotFlow { query }) { order, text -> build(data, order, text) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetPreviewUiState.Loading)

    private fun build(data: Loaded, order: SetOrder, text: String): SetPreviewUiState.Ready {
        // Nothing ticked and nothing switched off: every version of every card is there to see.
        val sections = setSections(
            set = data.set,
            subsets = data.subsets,
            fromSetNames = data.setNames,
            cards = data.cards,
            ticks = emptySet(),
            level = ChallengeLevel.Master,
            switchedOff = emptySet(),
            view = SetViewOptions(order = order),
            query = text,
            groupByRarity = true,
        )
        return SetPreviewUiState.Ready(
            title = data.set.name,
            cardCount = data.cards.count { it.versions.isNotEmpty() },
            sections = sections.map { section ->
                SetSectionUi(section.title, section.cards.map { it.toSetCardUi(data.setsById, data.ownNumbers, ticks = emptySet(), off = emptySet()) })
            },
            order = order,
            searching = text.isNotBlank(),
        )
    }

    fun search(text: String) {
        query = text
    }

    fun setOrder(order: SetOrder) {
        this.order.value = order
        if (order == SetOrder.RarestFirst || order == SetOrder.CommonestFirst) sortedByRarity = true
    }

    fun cardOpened() {
        cardsOpened++
    }

    fun backToTop() {
        analytics.track(AnalyticsEvent.BackToTopUsed(CardList.SetPreview, setId))
    }

    /** The preview closed (Back to the Set or Master step): one event per visit. */
    override fun onCleared() {
        analytics.track(AnalyticsEvent.SetPreviewed(setId, cardsOpened, sortedByRarity))
    }
}
