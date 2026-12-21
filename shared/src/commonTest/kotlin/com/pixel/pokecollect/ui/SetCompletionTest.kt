package com.pixel.pokecollect.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.RecordingAnalytics
import com.pixel.pokecollect.catalogue.CatalogueDatabase
import com.pixel.pokecollect.catalogue.CatalogueLoader
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.CatalogueSource
import com.pixel.pokecollect.catalogue.catalogueFileText
import com.pixel.pokecollect.data.AppDatabase
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.settings.MemorySettingsStore
import com.pixel.pokecollect.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A set's ticks through [SetViewModel]: the tick that fills the set reports it completed, once per fill,
 * however fast the ticks come. The real catalogue and Room, so this runs in the iOS simulator and on the phone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class SetCompletionTest {

    protected abstract fun openAppDatabase(): AppDatabase

    protected abstract fun openCatalogueDatabase(): CatalogueDatabase

    private val appDb by lazy { openAppDatabase() }
    private val catalogueDb by lazy { openCatalogueDatabase() }
    private val analytics = RecordingAnalytics()

    // viewModelScope runs on Main; on real threads here, as Room's do, so ticks can race as on a phone.
    @BeforeTest
    fun mainOnRealThreads() = Dispatchers.setMain(Dispatchers.Default)

    private val viewModels = mutableListOf<ViewModel>()

    @AfterTest
    fun close() {
        stopViewModels(viewModels)
        Dispatchers.resetMain()
        appDb.close()
        catalogueDb.close()
    }

    @Test
    fun theTickThatFillsASetReportsItCompleted() = runTest(timeout = 60.seconds) {
        val loader = CatalogueLoader(catalogueDb.catalogueDao(), CatalogueSource { catalogueFileText(it) })
        val catalogue = CatalogueRepository(catalogueDb.catalogueDao(), loader, backgroundScope)
        val challenges = ChallengeRepository(appDb.challengeDao(), analytics)
        // McDonald's Collection 2024: 15 cards, one version each.
        val id = challenges.addSetChallenge("2024sv", ChallengeLevel.Set)
        val viewModel = SetViewModel(id, catalogue, challenges, analytics, SettingsRepository(MemorySettingsStore())).also { viewModels += it }
        val completed = AnalyticsEvent.ChallengeCompleted(ChallengeKind.Set, "2024sv", ChallengeLevel.Set, bulk = false)
        val completions = { analytics.events.count { it == completed } }

        // Real time: the ViewModel and Room run on their own threads.
        withContext(Dispatchers.Default) {
            val cards = (viewModel.uiState.first { it is SetUiState.Ready } as SetUiState.Ready).cards
            assertEquals(15, cards.size)

            // Every card at once.
            cards.forEach { viewModel.setCardTicked(it.id, ticked = true) }
            challenges.observeTicks(id).first { it.size == 15 }
            waitUntil { completions() >= 1 }
            delay(300.milliseconds) // a second report would have landed by now
            assertEquals(1, completions())

            // Unticking isn't a fill; ticking it again is.
            viewModel.setCardTicked(cards.first().id, ticked = false)
            challenges.observeTicks(id).first { it.size == 14 }
            viewModel.setCardTicked(cards.first().id, ticked = true)
            waitUntil { completions() >= 2 }
            delay(300.milliseconds)
            assertEquals(2, completions())
        }
        viewModel.viewModelScope.cancel()
    }

    private suspend fun waitUntil(condition: () -> Boolean) = withTimeout(10.seconds) {
        while (!condition()) delay(10.milliseconds)
    }
}
