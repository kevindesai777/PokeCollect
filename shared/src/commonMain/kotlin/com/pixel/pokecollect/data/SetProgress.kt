package com.pixel.pokecollect.data

import com.pixel.pokecollect.catalogue.CatalogueVersion

/** One line of the breakdown: "Reverse 32/79". */
data class KindProgress(val kind: String, val ticked: Int, val total: Int)

/**
 * A set challenge's progress at its level: [ticked] of [total] is the bar. Set level counts cards,
 * Master counts versions. [byKind] is the breakdown, in versions, at either level.
 */
data class SetProgress(
    val ticked: Int,
    val total: Int,
    /** Cards with at least one counted version ticked, of the cards with a counted version. */
    val cardsTicked: Int,
    val cards: Int,
    val byKind: List<KindProgress>,
)

/** What a set's reverse holos are, which decides what the level step says Master adds. */
enum class SetReverses {
    /** No reverse holos (Base Set 2, POP). */
    None,

    /** Some card has a reverse beside its own print: Master adds them. */
    BesideTheCard,

    /**
     * Every reverse is a card's only print (Southern Islands' six foils, the Wizards, Nintendo and BW promos' reverse-only
     * cards): it is the card, at either level, and Master adds nothing.
     */
    OnlyPrint,
}

/** [SetReverses] for a set's [versions] (its subsets' included). */
fun setReverses(versions: List<CatalogueVersion>): SetReverses {
    fun CatalogueVersion.isReverse() = kind.startsWith("reverse")
    return when {
        versions.groupBy { it.cardId }.values.any { card -> card.any { it.isReverse() } && card.any { !it.isReverse() } } ->
            SetReverses.BesideTheCard
        versions.any { it.isReverse() } -> SetReverses.OnlyPrint
        else -> SetReverses.None
    }
}

/** Base to Neo's editions beside each card's Unlimited print (Kevin, 2026-12-14): a kind each, whatever the finish. */
val EditionKinds: List<String> = listOf("shadowless", "1st-edition")

/** A version kind switched at Master only: a pattern reverse ("reverse-masterball") or an edition ("1st-edition"). */
fun isMasterSwitch(key: String): Boolean = key.startsWith("reverse-") || key in EditionKinds

/**
 * What [level] leaves out of the counts, from what the person switched off (Kevin, 2026-12-10):
 * - The level decides reverse holos: Set has none, Master has them. A stored "reverse" (the switch
 *   before 2026-12-10) is ignored.
 * - Pattern reverses ("reverse-masterball") and editions ("1st-edition") are switched at Master only; the
 *   Set level ignores them (any edition is the card there), and keeps them stored in case the person moves
 *   to Master.
 * - Subsets ("swsh9tg") are switched at both levels.
 */
fun switchedOffAt(level: ChallengeLevel, switchedOff: Set<String>): Set<String> =
    switchedOff.filterTo(HashSet()) { key ->
        key != "reverse" && !(level == ChallengeLevel.Set && isMasterSwitch(key))
    }

/** [switchedOffAt] for this set challenge's level. */
val ChallengeEntity.countedOff: Set<String>
    get() = switchedOffAt(level ?: ChallengeLevel.Set, switchedOff)

private val kindOrder = listOf("normal", "holo") + EditionKinds + listOf("reverse", "reverse-pokeball", "reverse-masterball", "reverse-energy")

/**
 * Counts [ticks] (version IDs) against a set's [versions] (its subsets' included).
 *
 * - A version counts unless its kind ("reverse-masterball") or its set ("swsh9tg") is in [switchedOff].
 * - Set level: a card counts once if any of its counted versions is ticked. A card whose only ticked
 *   version is switched off doesn't count.
 * - Master: every counted version.
 * - A tick whose version isn't in [versions] (TCGdex removed it) is kept but never counted.
 */
fun setProgress(
    versions: List<CatalogueVersion>,
    ticks: Set<String>,
    level: ChallengeLevel,
    switchedOff: Set<String>,
): SetProgress {
    val counted = versions.filter { it.kind !in switchedOff && it.setId !in switchedOff }
    val ticked = counted.filter { it.id in ticks }
    val cards = counted.mapTo(HashSet()) { it.cardId }.size
    val cardsTicked = ticked.mapTo(HashSet()) { it.cardId }.size
    val byKind = counted.groupBy { it.kind }
        .map { (kind, all) -> KindProgress(kind, all.count { it.id in ticks }, all.size) }
        .sortedWith(compareBy({ kindOrder.indexOf(it.kind).let { i -> if (i < 0) kindOrder.size else i } }, { it.kind }))
    return when (level) {
        ChallengeLevel.Set -> SetProgress(cardsTicked, cards, cardsTicked, cards, byKind)
        ChallengeLevel.Master -> SetProgress(ticked.size, counted.size, cardsTicked, cards, byKind)
    }
}
