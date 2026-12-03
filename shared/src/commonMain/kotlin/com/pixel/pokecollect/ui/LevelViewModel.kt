package com.pixel.pokecollect.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.data.ChallengeEntity
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.setProgress
import com.pixel.pokecollect.data.subsetTitle
import com.pixel.pokecollect.data.ticksAsOwnPrint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A switch on the level step: a version kind or a subset this person may not want to count. */
data class SwitchOption(val key: String, val label: String, val count: String, val on: Boolean)

sealed interface LevelUiState {
    data object Loading : LevelUiState

    data class Ready(
        val set: CardSet,
        val level: ChallengeLevel,
        /** Cards counted at the Set level, and versions at Master, with the switches as they are. */
        val setTotal: Int,
        val masterTotal: Int,
        /** Only what this set has: reverses, each pattern, each subset. */
        val switches: List<SwitchOption>,
        /** True when the set is already tracked: this changes its level and switches. */
        val tracked: Boolean,
        /**
         * Moving a tracked set from Set to Master: how many cards are ticked only as their own print,
         * which the Set level's tick records, so some may really be reverses. 0 otherwise.
         */
        val ownPrintTicks: Int = 0,
    ) : LevelUiState
}

/**
 * Set or Master, and what to switch off, before tracking [setId] or later from its screen. Switches
 * change what's counted, never the ticks.
 */
class LevelViewModel(
    private val setId: String,
    private val catalogue: CatalogueRepository,
    private val challenges: ChallengeRepository,
) : ViewModel() {

    private class Loaded(
        val set: CardSet,
        val subsets: List<CardSet>,
        val versions: List<CatalogueVersion>,
        val existing: ChallengeEntity?,
        /** Only for a set tracked at the Set level: its cards and ticks, for [LevelUiState.Ready.ownPrintTicks]. */
        val cards: List<CatalogueCard>,
        val ticks: Set<String>,
    )

    private val loaded = flow {
        val existing = challenges.observeChallenges().first().firstOrNull { it.setId == setId }
        val atSetLevel = existing != null && existing.level == ChallengeLevel.Set
        emit(
            Loaded(
                set = requireNotNull(catalogue.set(setId)),
                subsets = catalogue.subsets(setId),
                versions = catalogue.versions(setId),
                existing = existing,
                cards = if (atSetLevel) catalogue.cards(setId) else emptyList(),
                ticks = if (atSetLevel) challenges.observeTicks(existing.id).first() else emptySet(),
            ),
        )
    }

    /** The choice on screen; null until the stored one (or the default) is read. */
    private val choice = MutableStateFlow<Pair<ChallengeLevel, Set<String>>?>(null)

    val uiState: StateFlow<LevelUiState> = combine(loaded, choice) { data, chosen ->
        val (level, off) = chosen ?: ((data.existing?.level ?: ChallengeLevel.Set) to (data.existing?.switchedOff ?: emptySet()))
            .also { choice.compareAndSet(null, it) }
        LevelUiState.Ready(
            set = data.set,
            level = level,
            setTotal = setProgress(data.versions, emptySet(), ChallengeLevel.Set, off).total,
            masterTotal = setProgress(data.versions, emptySet(), ChallengeLevel.Master, off).total,
            switches = switches(data, off),
            tracked = data.existing != null,
            ownPrintTicks = if (level == ChallengeLevel.Master) ticksAsOwnPrint(data.cards, data.ticks, off) else 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LevelUiState.Loading)

    private fun switches(data: Loaded, off: Set<String>): List<SwitchOption> {
        val kinds = data.versions.filter { it.kind != "normal" && it.kind != "holo" }.groupingBy { it.kind }.eachCount()
        val order = listOf("reverse", "reverse-pokeball", "reverse-masterball", "reverse-energy")
        val kindSwitches = kinds.keys.sortedWith(compareBy({ order.indexOf(it).let { i -> if (i < 0) order.size else i } }, { it }))
            .map { kind -> SwitchOption(kind, kindLabel(kind).long + "s", "${kinds.getValue(kind)} versions", kind !in off) }
        val subsetSwitches = data.subsets.map { subset ->
            SwitchOption(subset.id, subsetTitle(subset.name, data.set.name), "${subset.cardCount} cards", subset.id !in off)
        }
        return kindSwitches + subsetSwitches
    }

    fun setLevel(level: ChallengeLevel) = choice.update { it?.copy(first = level) }

    fun setSwitch(key: String, on: Boolean) = choice.update { current ->
        current?.copy(second = if (on) current.second - key else current.second + key)
    }

    /** Starts tracking the set, or saves the change; then [onDone] with its challenge. */
    fun confirm(onDone: (challengeId: Long, started: Boolean) -> Unit) {
        val (level, off) = choice.value ?: return
        viewModelScope.launch {
            val existing = challenges.observeChallenges().first().firstOrNull { it.setId == setId }
            if (existing != null) {
                challenges.setLevel(existing.id, level)
                challenges.setSwitchedOff(existing.id, off)
                onDone(existing.id, false)
            } else {
                onDone(challenges.addSetChallenge(setId, level, off), true)
            }
        }
    }
}
