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
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.IllustratorOrders
import com.pixel.pokecollect.data.SetOrder
import com.pixel.pokecollect.data.SetOrders
import com.pixel.pokecollect.data.SetViewOptions
import com.pixel.pokecollect.data.illustratorSections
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
        /** Every card in the set and its subsets, or every card of the illustrator's. */
        val cardCount: Int,
        val sections: List<SetSectionUi>,
        val order: SetOrder,
        /** The orders the menu offers: a set's, or an illustrator's (oldest or newest set first). */
        val orders: List<SetOrder>,
        val searching: Boolean,
        /** An illustrator's preview, whose search finds a set's cards by the set's name too. */
        val searchesSets: Boolean = false,
    ) : SetPreviewUiState {
        /** Every card on screen, in order: what the card page swipes through. */
        val cards: List<SetCardUi> get() = sections.flatMap { it.cards }
    }
}

/**
 * A set's cards, or an illustrator's, before tracking them (Kevin, 2026-12-13 and 2026-12-17), opened from the Set or
 * Master step, whose choice waits underneath: every card, nothing ticked. A set's rarity order groups the whole set
 * by rarity, so the chase cards come first; an illustrator's cards are in a section per set, newest first (Kevin,
 * 2026-12-17: a preview shows what they're drawing now; their challenge's screen starts with the oldest).
 */
class SetPreviewViewModel(
    private val subject: ChallengeSubject,
    private val catalogue: CatalogueRepository,
    private val analytics: Analytics,
) : ViewModel() {

    private class Loaded(
        val title: String,
        val set: CardSet?,
        val subsets: List<CardSet>,
        val cards: List<CatalogueCard>,
        val setsById: Map<String, CardSet>,
        val ownNumbers: Map<String, Set<String>>,
    ) {
        val setNames = setsById.mapValues { it.value.name }
    }

    private val language = (subject as? ChallengeSubject.OfSet)?.language ?: CardLanguage.English

    private var data: Loaded? = null

    private suspend fun load(): Loaded = data ?: run {
        val all = catalogue.sets(language)
        val setsById = all.associateBy { it.id }
        when (subject) {
            is ChallengeSubject.OfSet -> {
                val cards = catalogue.cards(subject.setId, language)
                val set = requireNotNull(setsById[subject.setId])
                Loaded(set.name, set, catalogue.subsets(set.id, language), cards, setsById, ownNumbers(cards))
            }
            is ChallengeSubject.OfIllustrator -> {
                val cards = catalogue.illustratorCards(subject.illustratorId)
                // A subset's image may be in its parent's folder: that needs all of the parent's numbers.
                val parents = cards.mapNotNull { setsById[it.setId]?.parentSetId }
                Loaded(
                    catalogue.illustrator(subject.illustratorId)?.name ?: subject.illustratorId, null, emptyList(), cards, setsById,
                    catalogue.ownNumbers(parents),
                )
            }
        }.also { data = it }
    }

    private val orders = if (subject is ChallengeSubject.OfIllustrator) IllustratorOrders.reversed() else SetOrders

    /** Not saved: each preview starts in the first order, as the challenge's screen does. */
    private val order = MutableStateFlow(orders.first())

    var query by mutableStateOf("")
        private set

    // For the event sent as the preview closes.
    private var cardsOpened = 0
    private var sortedByRarity = false
    private var orderChanged = false

    val uiState: StateFlow<SetPreviewUiState> = flow {
        val data = load()
        emitAll(combine(order, snapshotFlow { query }) { order, text -> build(data, order, text) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetPreviewUiState.Loading)

    private fun build(data: Loaded, order: SetOrder, text: String): SetPreviewUiState.Ready {
        // Nothing ticked and nothing switched off: every version of every card is there to see.
        val sections = if (data.set != null) {
            setSections(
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
        } else {
            illustratorSections(data.cards, data.setsById, emptySet(), ChallengeLevel.Master, emptySet(), SetViewOptions(order = order), query = text)
        }
        return SetPreviewUiState.Ready(
            title = data.title,
            cardCount = data.cards.count { it.versions.isNotEmpty() },
            sections = sections.map { section ->
                SetSectionUi(
                    section.title,
                    section.cards.map { it.toSetCardUi(data.setsById, data.ownNumbers, ticks = emptySet(), off = emptySet(), language) },
                    section.subtitle,
                )
            },
            order = order,
            orders = orders,
            searching = text.isNotBlank(),
            searchesSets = data.set == null,
        )
    }

    fun search(text: String) {
        query = text
    }

    fun setOrder(order: SetOrder) {
        if (order != this.order.value) orderChanged = true
        this.order.value = order
        if (order == SetOrder.RarestFirst || order == SetOrder.CommonestFirst) sortedByRarity = true
    }

    fun cardOpened() {
        cardsOpened++
    }

    fun backToTop() {
        analytics.track(
            when (subject) {
                is ChallengeSubject.OfSet -> AnalyticsEvent.BackToTopUsed(CardList.SetPreview, subject.setId)
                is ChallengeSubject.OfIllustrator -> AnalyticsEvent.BackToTopUsed(CardList.IllustratorPreview, illustratorId = subject.illustratorId)
            },
        )
    }

    /** The preview closed (Back to the Set or Master step): one event per visit. */
    override fun onCleared() {
        analytics.track(
            when (subject) {
                is ChallengeSubject.OfSet -> AnalyticsEvent.SetPreviewed(subject.setId, cardsOpened, sortedByRarity)
                is ChallengeSubject.OfIllustrator -> AnalyticsEvent.IllustratorPreviewed(subject.illustratorId, cardsOpened, orderChanged)
            },
        )
    }
}
