package com.pixel.pokecollect.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.catalogue.SetKind
import com.pixel.pokecollect.data.AlsoCollectSetKinds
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
import com.pixel.pokecollect.data.setKindSwitch
import com.pixel.pokecollect.data.withSetKinds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A switch on the level step: a rarity group, a pattern reverse, a subset or a kind of set this person may not want to count. */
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
        /** The set's name, or the illustrator's. */
        val title: String,
        /** "French", for a set in another language; null in English. */
        val language: String? = null,
        /** A set's step, or an illustrator's (whose copy says "them" and "the cards", and says what's covered). */
        val ofIllustrator: Boolean,
        val level: ChallengeLevel,
        /** Cards counted at the Set level, and versions at Master, with the switches as they are. */
        val setTotal: Int,
        val masterTotal: Int,
        /**
         * Whether Master adds reverse holos: not for a set printed without them (30th Celebration), nor where a reverse is
         * a card's only print (Southern Islands).
         */
        val reverses: SetReverses,
        /** The editions beside Unlimited ("Shadowless", "1st Edition"), whether switched on or not. */
        val editions: List<String> = emptyList(),
        /** The rarity groups above the regular cards ("Special illustration rares"), at either level. */
        val rarities: List<SwitchOption> = emptyList(),
        /** What [rarities] are set to, for "Set includes" while it's closed: "Every card", "Left out: Secret rares". */
        val raritySummary: String = "",
        /** The pattern reverses ("Master Ball reverses") and editions ("1st Edition"), only while Master is chosen. */
        val patterns: List<SwitchOption>,
        /** "Also collect" at either level: a set's subsets ("Trainer Gallery"), an illustrator's promos and McDonald's. */
        val alsoCollect: List<SwitchOption>,
        /** True when it's already tracked: this changes its level and switches. */
        val tracked: Boolean,
        /**
         * Moving a tracked challenge from Set to Master: how many cards are ticked only as their own print,
         * which the Set level's tick records, so some may really be reverses. 0 otherwise.
         */
        val ownPrintTicks: Int = 0,
    ) : LevelUiState
}

/**
 * Set or Master, and what to switch off, before tracking a set or an illustrator ([subject]) or later from its
 * screen. The level decides reverse holos; the switches are the rarity groups ("Set includes", Kevin, 2026-12-16),
 * the pattern reverses and editions (Master only), and "Also collect": a set's subsets (Kevin, 2026-12-10), an
 * illustrator's Black Star Promos and McDonald's cards (Kevin, 2026-12-17). Switches change what's counted, never
 * the ticks.
 */
class LevelViewModel(
    private val subject: ChallengeSubject,
    private val catalogue: CatalogueRepository,
    private val challenges: ChallengeRepository,
    private val analytics: Analytics,
) : ViewModel() {

    private class Loaded(
        val title: String,
        val set: CardSet?,
        val subsets: List<CardSet>,
        /** An illustrator's cards (for "Also collect"), or a tracked challenge's at the Set level (for [ownPrintTicks]). */
        val cards: List<CatalogueCard>,
        val versions: List<CatalogueVersion>,
        /** Every set, for the kinds of set an illustrator's switches leave out. */
        val sets: List<CardSet>,
        val existing: ChallengeEntity?,
        val ticks: Set<String>,
    )

    private val language = (subject as? ChallengeSubject.OfSet)?.language ?: CardLanguage.English

    private val loaded = flow {
        val existing = challenges.observeChallenges().first().firstOrNull { subject.tracks(it) }
        val atSetLevel = existing != null && existing.level == ChallengeLevel.Set
        val ticks = if (atSetLevel) challenges.observeTicks(existing.id).first() else emptySet()
        val sets = catalogue.sets(language)
        emit(
            when (subject) {
                is ChallengeSubject.OfSet -> {
                    val set = requireNotNull(sets.firstOrNull { it.id == subject.setId })
                    Loaded(
                        title = set.name,
                        set = set,
                        subsets = catalogue.subsets(set.id, language),
                        cards = if (atSetLevel) catalogue.cards(set.id, language) else emptyList(),
                        versions = catalogue.versions(set.id),
                        sets = sets,
                        existing = existing,
                        ticks = ticks,
                    )
                }
                is ChallengeSubject.OfIllustrator -> {
                    val cards = catalogue.illustratorCards(subject.illustratorId)
                    Loaded(
                        title = catalogue.illustrator(subject.illustratorId)?.name ?: subject.illustratorId,
                        set = null,
                        subsets = emptyList(),
                        cards = cards,
                        versions = cards.flatMap { it.versions },
                        sets = sets,
                        existing = existing,
                        ticks = ticks,
                    )
                }
            },
        )
    }

    /** The choice on screen; null until the stored one (or the default) is read. */
    private val choice = MutableStateFlow<Pair<ChallengeLevel, Set<String>>?>(null)

    val uiState: StateFlow<LevelUiState> = combine(loaded, choice) { data, chosen ->
        val (level, off) = chosen ?: ((data.existing?.level ?: ChallengeLevel.Set) to (data.existing?.switchedOff ?: emptySet()))
            .also { choice.compareAndSet(null, it) }
        fun counted(at: ChallengeLevel) = withSetKinds(switchedOffAt(at, off), data.sets)
        val masterOff = counted(ChallengeLevel.Master)
        val rarities = rarities(data, off)
        LevelUiState.Ready(
            title = data.title,
            language = language.unlessEnglish,
            ofIllustrator = subject is ChallengeSubject.OfIllustrator,
            level = level,
            setTotal = setProgress(data.versions, emptySet(), ChallengeLevel.Set, counted(ChallengeLevel.Set)).total,
            masterTotal = setProgress(data.versions, emptySet(), ChallengeLevel.Master, masterOff).total,
            reverses = setReverses(data.versions),
            editions = EditionKinds.filter { kind -> data.versions.any { it.kind == kind } }.map { kindLabel(it).long },
            rarities = rarities,
            raritySummary = raritySummary(rarities),
            patterns = if (level == ChallengeLevel.Master) patterns(data, withSetKinds(off, data.sets)) else emptyList(),
            alsoCollect = if (data.set != null) subsets(data, data.set, off) else setKinds(data, off),
            tracked = data.existing != null,
            ownPrintTicks = if (level == ChallengeLevel.Master && data.existing != null) ticksAsOwnPrint(
                data.cards.takeIf { data.existing.level == ChallengeLevel.Set }.orEmpty(), data.ticks, masterOff,
            ) else 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LevelUiState.Loading)

    /**
     * Every kind switched at Master: the editions (Shadowless, 1st Edition), then every reverse kind but the plain one
     * (Poké Ball, Master Ball, Energy…). Counted over switched-on subsets, rarity groups and kinds of set.
     */
    private fun patterns(data: Loaded, off: Set<String>): List<SwitchOption> {
        val kinds = masterSwitchCounts(data.versions, off)
        val order = EditionKinds + listOf("reverse-pokeball", "reverse-masterball", "reverse-energy")
        return kinds.keys.sortedWith(compareBy({ order.indexOf(it).let { i -> if (i < 0) order.size else i } }, { it }))
            .map { kind ->
                val label = kindLabel(kind).long.let { if (kind in EditionKinds) it else it + "s" }
                val versions = kinds.getValue(kind)
                SwitchOption(kind, label, if (versions == 1) "1 version" else "$versions versions", kind !in off)
            }
    }

    /** The cards above the regular ones, a switch per group ("Full arts", "38 cards"). */
    private fun rarities(data: Loaded, off: Set<String>): List<SwitchOption> = rarityGroups(data.versions).map { (group, cards) ->
        val key = raritySwitch(group)
        SwitchOption(key, rarityGroupLabel(group), cardCount(cards), key !in off)
    }

    private fun subsets(data: Loaded, set: CardSet, off: Set<String>): List<SwitchOption> = data.subsets.map { subset ->
        SwitchOption(subset.id, subsetTitle(subset.name, set.name), "${subset.cardCount} cards", subset.id !in off)
    }

    /** An illustrator's Black Star Promos and McDonald's cards, a switch each where they have any. */
    private fun setKinds(data: Loaded, off: Set<String>): List<SwitchOption> {
        val kindOf = data.sets.associate { it.id to it.kind }
        // Only beside cards from other sets: someone whose every card is a promo has nothing else to collect.
        if (data.cards.all { kindOf[it.setId] in AlsoCollectSetKinds }) return emptyList()
        return AlsoCollectSetKinds.mapNotNull { kind ->
            val cards = data.cards.count { kindOf[it.setId] == kind }
            if (cards == 0) return@mapNotNull null
            val key = setKindSwitch(kind)
            SwitchOption(key, if (kind == SetKind.Promo) "Black Star Promos" else "McDonald's", cardCount(cards), key !in off)
        }
    }

    private fun cardCount(cards: Int) = if (cards == 1) "1 card" else "$cards cards"

    fun setLevel(level: ChallengeLevel) = choice.update { it?.copy(first = level) }

    fun setSwitch(key: String, on: Boolean) = choice.update { current ->
        current?.copy(second = if (on) current.second - key else current.second + key)
    }

    /** True once "Set includes" was opened on this visit: opening it again isn't reported. */
    private var includesOpened = false

    fun includesOpened() {
        val ready = uiState.value as? LevelUiState.Ready ?: return
        if (includesOpened) return
        includesOpened = true
        analytics.track(
            AnalyticsEvent.SetIncludesOpened(
                setId = (subject as? ChallengeSubject.OfSet)?.setId,
                level = ready.level,
                tracked = ready.tracked,
                illustratorId = (subject as? ChallengeSubject.OfIllustrator)?.illustratorId,
            ),
        )
    }

    /** True from the first confirm until it's done: a second tap mustn't start (or report) the challenge twice. */
    private var confirming = false

    /** Starts tracking, or saves the change; then [onDone] with its challenge. Not while it would count nothing. */
    fun confirm(onDone: (challengeId: Long, started: Boolean) -> Unit) {
        val ready = uiState.value as? LevelUiState.Ready ?: return
        if (confirming || ready.setTotal == 0) return
        val (level, chosenOff) = choice.value ?: return
        confirming = true
        // The old Reverse holos switch is gone: the level decides reverses now.
        val off = chosenOff - "reverse"
        viewModelScope.launch {
            val existing = challenges.observeChallenges().first().firstOrNull { subject.tracks(it) }
            if (existing != null) {
                challenges.changeLevel(existing.id, level, off)
                confirming = false
                onDone(existing.id, false)
            } else {
                onDone(
                    when (subject) {
                        is ChallengeSubject.OfSet -> challenges.addSetChallenge(subject.setId, level, off, subject.language)
                        is ChallengeSubject.OfIllustrator -> challenges.addIllustratorChallenge(subject.illustratorId, level, off)
                    },
                    true,
                )
            }
        }
    }
}
