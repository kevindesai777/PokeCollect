package com.pixel.pokecollect.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.data.ChallengeEntity
import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.CollectionRepository
import com.pixel.pokecollect.data.SetProgress
import com.pixel.pokecollect.data.countedOff
import com.pixel.pokecollect.data.withSetKinds
import com.pixel.pokecollect.data.setProgress
import com.pixel.pokecollect.images.TcgdexAssets
import com.pixel.pokecollect.settings.BulkCard
import com.pixel.pokecollect.settings.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Where the app opens, from how many challenges are tracked (Kevin, 2026-11-24): none → home with
 * the first question; one → that challenge; two or more → home. Read once per launch.
 */
class StartViewModel(private val repository: ChallengeRepository, private val settings: SettingsRepository) : ViewModel() {

    val start: StateFlow<List<Route>?> = flow { emit(startRoutes(repository.observeChallenges().first())) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Every challenge on home, for decisions like whether "+" asks the two-choice question. */
    val challenges: StateFlow<List<ChallengeEntity>> =
        repository.observeChallenges().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Takes [challengeId] off home, keeping its progress, then [onDone] with what's left on home (the
     * back stack starts again from it, by the same rule as a launch). App-wide, not the screen's: the
     * screen goes, and its Undo outlives it.
     */
    fun removeFromHome(challengeId: Long, onDone: (left: List<ChallengeEntity>) -> Unit) {
        viewModelScope.launch {
            repository.removeFromHome(challengeId)
            onDone(repository.observeChallenges().first())
        }
    }

    /** Undo for [removeFromHome]: back on home, then [onDone] with everything on home. */
    fun putBackOnHome(challengeId: Long, onDone: (all: List<ChallengeEntity>) -> Unit) {
        viewModelScope.launch {
            repository.putBackOnHome(challengeId)
            onDone(repository.observeChallenges().first())
        }
    }

    /**
     * The Undo after a bulk tick: exactly what it added comes off, less anything touched by hand since. A card the bulk
     * tick used comes back too (if the set is under 5% again): the person may want another go. One closed with × stays
     * closed. App-wide, as the snackbar is.
     */
    fun undoBulkTick(challengeId: Long) {
        viewModelScope.launch {
            val removed = repository.undoBulkTick(challengeId)
            if (removed > 0 && settings.bulkCardNow(challengeId) == BulkCard.Used) settings.setBulkCard(challengeId, BulkCard.Offered)
        }
    }
}

internal fun startRoutes(challenges: List<ChallengeEntity>): List<Route> {
    val only = challenges.singleOrNull() ?: return listOf(Home)
    return listOf(only.route())
}

internal fun ChallengeEntity.route(): Route = when (kind) {
    ChallengeKind.Dex -> DexChallenge
    // An illustrator's challenge has the set's screen (SetViewModel reads which it is).
    ChallengeKind.Set, ChallengeKind.Illustrator -> SetChallenge(id)
}

/** One card on home. */
data class ChallengeSummary(
    val challengeId: Long,
    val route: Route,
    val title: String,
    /** "Master · POR", or the Dex Challenge's "1,025 Pokémon". */
    val subtitle: String,
    val ticked: Int,
    val total: Int,
    /** "Cards 88/124 · Reverse 32/79"; null for the Dex Challenge. */
    val breakdown: String?,
    val code: String?,
    val logoUrl: String?,
    /** A set's level; null for the Dex Challenge. */
    val level: ChallengeLevel? = null,
    /** An illustrator's challenge: a brush where a set's logo goes. */
    val illustrator: Boolean = false,
    /** "French", for a set in another language; null in English. */
    val language: String? = null,
) {
    /** What the challenge's screen draws while its own data loads. */
    fun preview() = ChallengePreview(title, ticked, total, level, breakdown, language)
}

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Ready(val challenges: List<ChallengeSummary>, val dexTracked: Boolean) : HomeUiState
}

class HomeViewModel(
    private val challenges: ChallengeRepository,
    private val catalogue: CatalogueRepository,
    private val collection: CollectionRepository,
) : ViewModel() {

    /**
     * True from the first question's Dex Challenge choice until home leaves the screen ([left]): home
     * keeps showing the question while the Dex Challenge slides over it. Coming back with progress put
     * it on home, which turned into the list underneath just as the slide began (Pixel 8, 2026-12-10).
     */
    private val holdingQuestion = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = challenges.observeChallenges()
        .flatMapLatest { list ->
            if (list.isEmpty()) {
                flowOf(HomeUiState.Ready(emptyList(), dexTracked = false))
            } else {
                combine(list.map(::summary)) { HomeUiState.Ready(it.toList(), list.any { c -> c.kind == ChallengeKind.Dex }) }
            }
        }
        .heldWhile(holdingQuestion)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)

    /**
     * The Dex Challenge choice. With nothing caught it's only a look ([onOpen] with false): the Dex
     * Challenge starts with its first card, and Back returns here. With progress (it was removed from
     * home) it's back on home at once ([onOpen] with true), as a set tracked again is.
     */
    fun openDexChallenge(onOpen: (started: Boolean) -> Unit) {
        holdingQuestion.value = true
        viewModelScope.launch {
            val back = dexOpening(collection.anyCaught()) == DexOpening.BackOnHome
            if (back) challenges.startDexChallenge()
            onOpen(back)
        }
    }

    /** Home has left the screen: it shows what's tracked again. */
    fun left() {
        holdingQuestion.value = false
    }

    private fun summary(challenge: ChallengeEntity): Flow<ChallengeSummary> = when (challenge.kind) {
        ChallengeKind.Dex -> collection.observeCollection().map { all ->
            ChallengeSummary(
                challengeId = challenge.id, route = DexChallenge, title = "Dex Challenge",
                subtitle = "${all.size.withThousands()} Pokémon", ticked = all.count { it.caught }, total = all.size,
                breakdown = null, code = null, logoUrl = null,
            )
        }
        ChallengeKind.Illustrator -> flow {
            val illustratorId = challenge.illustratorId.orEmpty()
            val cards = catalogue.illustratorCards(illustratorId)
            val versions = cards.flatMap { it.versions }
            val sets = catalogue.sets()
            // An illustrator who has left the catalogue keeps their card, with their ID for a name and nothing to count.
            val name = catalogue.illustrator(illustratorId)?.name ?: illustratorId
            emitAll(
                challenges.observeTicks(challenge.id).map { ticks ->
                    val level = challenge.level ?: ChallengeLevel.Set
                    val progress = setProgress(versions, ticks, level, withSetKinds(challenge.countedOff, sets))
                    ChallengeSummary(
                        challengeId = challenge.id, route = SetChallenge(challenge.id), title = name,
                        subtitle = "${level.label} · Illustrator",
                        ticked = progress.ticked, total = progress.total, breakdown = progress.breakdown(level),
                        code = null, logoUrl = null, level = level, illustrator = true,
                    )
                },
            )
        }
        ChallengeKind.Set -> flow {
            val setId = requireNotNull(challenge.setId)
            val set = catalogue.set(setId, challenge.language)
            val versions = catalogue.versions(setId)
            emitAll(
                challenges.observeTicks(challenge.id).map { ticks ->
                    val level = challenge.level ?: ChallengeLevel.Set
                    val progress = setProgress(versions, ticks, level, challenge.countedOff)
                    ChallengeSummary(
                        challengeId = challenge.id, route = SetChallenge(challenge.id), title = set?.name ?: setId,
                        subtitle = listOfNotNull(level.label, set?.code, challenge.language.unlessEnglish).joinToString(" · "),
                        ticked = progress.ticked, total = progress.total, breakdown = progress.breakdown(level),
                        code = set?.code, logoUrl = set?.let { TcgdexAssets.logo(it, challenge.language) }, level = level,
                        language = challenge.language.unlessEnglish,
                    )
                },
            )
        }
    }
}

/** What a set's challenge says about its cards' language: nothing in English, as before there were others. */
internal val CardLanguage.unlessEnglish: String? get() = label.takeIf { this != CardLanguage.English }

internal val ChallengeLevel.label: String
    get() = when (this) {
        ChallengeLevel.Set -> "Set"
        ChallengeLevel.Master -> "Master"
    }

/** "Cards 88/124 · Reverse 32/79 · Poké Ball 3/100": a card's own print is "Cards", then each reverse kind. */
/** At Master, cards and each version kind beyond the card's own print; null at the Set level, where it would repeat the count. */
internal fun SetProgress.breakdown(level: ChallengeLevel): String? = if (level == ChallengeLevel.Set) null else
    (listOf("Cards $cardsTicked/$cards") + byKind.filter { it.kind != "normal" && it.kind != "holo" }
        .map { "${breakdownLabel(it.kind)} ${it.ticked}/${it.total}" })
        .joinToString(" · ")

internal fun Int.withThousands(): String = toString().reversed().chunked(3).joinToString(",").reversed()
