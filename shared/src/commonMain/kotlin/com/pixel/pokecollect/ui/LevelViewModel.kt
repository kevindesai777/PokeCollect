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
import com.pixel.pokecollect.data.EditionKinds
import com.pixel.pokecollect.data.SetReverses
import com.pixel.pokecollect.data.masterSwitchCounts
import com.pixel.pokecollect.data.rarityGroups
import com.pixel.pokecollect.data.raritySwitch
import com.pixel.pokecollect.data.setProgress
import com.pixel.pokecollect.data.setReverses
import com.pixel.pokecollect.data.subsetTitle
import com.pixel.pokecollect.data.switchedOffAt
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

/** A switch on the level step: a rarity group, a pattern reverse or a subset this person may not want to count. */
data class SwitchOption(val key: String, val label: String, val count: String, val on: Boolean)

/**
 * What a set's rarity switches are set to, shown on "Set includes" while it's closed (Kevin, 2026-12-16), so a
 * switched-off group is never hidden: "Every card", "Left out: Secret rares", "Left out: Full arts and Secret
 * rares", then "Left out: 3 of 5 groups". Two are joined with "and", as one label has commas of its own
 * ("Pokémon V, VMAX, VSTAR").
 */
internal fun raritySummary(rarities: List<SwitchOption>): String {
    val off = rarities.filter { !it.on }
    return when {
        off.isEmpty() -> "Every card"
        off.size <= 2 -> "Left out: " + off.joinToString(" and ") { it.label }
        else -> "Left out: ${off.size} of ${rarities.size} groups"
    }
}

sealed interface LevelUiState {
    data object Loading : LevelUiState

    data class Ready(
        val set: CardSet,
        val level: ChallengeLevel,
        /** Cards counted at the Set level, and versions at Master, with the switches as they are. */
        val setTotal: Int,
        val masterTotal: Int,
        /**
         * Whether Master adds reverse holos: not for a set printed without them (30th Celebration), nor where a reverse is
         * a card's only print (Southern Islands).
         */
        val reverses: SetReverses,
        /** The set's editions beside Unlimited ("Shadowless", "1st Edition"), whether switched on or not. */
        val editions: List<String> = emptyList(),
        /** The set's rarity groups above its regular cards ("Special illustration rares"), at either level. */
        val rarities: List<SwitchOption> = emptyList(),
        /** What [rarities] are set to, for "Set includes" while it's closed: "Every card", "Left out: Secret rares". */
        val raritySummary: String = "",
        /** The set's pattern reverses ("Master Ball reverses") and editions ("1st Edition"), only while Master is chosen. */
        val patterns: List<SwitchOption>,
        /** The set's subsets ("Trainer Gallery"), at either level. */
        val subsets: List<SwitchOption>,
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
 * Set or Master, and what to switch off, before tracking [setId] or later from its screen. The level
 * decides reverse holos; the switches are the set's rarity groups ("Set includes", Kevin, 2026-12-16), its
 * pattern reverses (Master only) and its subsets (Kevin, 2026-12-10). Switches change what's counted, never
 * the ticks.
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
        val masterOff = switchedOffAt(ChallengeLevel.Master, off)
        val rarities = rarities(data, off)
        LevelUiState.Ready(
            set = data.set,
            level = level,
            setTotal = setProgress(data.versions, emptySet(), ChallengeLevel.Set, switchedOffAt(ChallengeLevel.Set, off)).total,
            masterTotal = setProgress(data.versions, emptySet(), ChallengeLevel.Master, masterOff).total,
            reverses = setReverses(data.versions),
            editions = EditionKinds.filter { kind -> data.versions.any { it.kind == kind } }.map { kindLabel(it).long },
            rarities = rarities,
            raritySummary = raritySummary(rarities),
            patterns = if (level == ChallengeLevel.Master) patterns(data, off) else emptyList(),
            subsets = subsets(data, off),
            tracked = data.existing != null,
            ownPrintTicks = if (level == ChallengeLevel.Master) ticksAsOwnPrint(data.cards, data.ticks, masterOff) else 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LevelUiState.Loading)

    /**
     * Every kind switched at Master: the editions (Shadowless, 1st Edition), then every reverse kind but the plain one
     * (Poké Ball, Master Ball, Energy…). Counted over switched-on subsets and rarity groups.
     */
    private fun patterns(data: Loaded, off: Set<String>): List<SwitchOption> {
        val kinds = masterSwitchCounts(data.versions, off)
        val order = EditionKinds + listOf("reverse-pokeball", "reverse-masterball", "reverse-energy")
        return kinds.keys.sortedWith(compareBy({ order.indexOf(it).let { i -> if (i < 0) order.size else i } }, { it }))
            .map { kind ->
                val label = kindLabel(kind).long.let { if (kind in EditionKinds) it else it + "s" }
                SwitchOption(kind, label, "${kinds.getValue(kind)} versions", kind !in off)
            }
    }

    /** The set's own cards above its regular ones, a switch per group ("Full arts", "38 cards"). */
    private fun rarities(data: Loaded, off: Set<String>): List<SwitchOption> = rarityGroups(data.versions).map { (group, cards) ->
        val key = raritySwitch(group)
        SwitchOption(key, rarityGroupLabel(group), if (cards == 1) "1 card" else "$cards cards", key !in off)
    }

    private fun subsets(data: Loaded, off: Set<String>): List<SwitchOption> = data.subsets.map { subset ->
        SwitchOption(subset.id, subsetTitle(subset.name, data.set.name), "${subset.cardCount} cards", subset.id !in off)
    }

    fun setLevel(level: ChallengeLevel) = choice.update { it?.copy(first = level) }

    fun setSwitch(key: String, on: Boolean) = choice.update { current ->
        current?.copy(second = if (on) current.second - key else current.second + key)
    }

    /** Starts tracking the set, or saves the change; then [onDone] with its challenge. */
    fun confirm(onDone: (challengeId: Long, started: Boolean) -> Unit) {
        val (level, chosenOff) = choice.value ?: return
        // The old Reverse holos switch is gone: the level decides reverses now.
        val off = chosenOff - "reverse"
        viewModelScope.launch {
            val existing = challenges.observeChallenges().first().firstOrNull { it.setId == setId }
            if (existing != null) {
                challenges.changeSet(existing.id, level, off)
                onDone(existing.id, false)
            } else {
                onDone(challenges.addSetChallenge(setId, level, off), true)
            }
        }
    }
}
