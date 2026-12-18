package com.pixel.pokecollect.data

import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.catalogue.SetKind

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
 * A set's rarity groups, in the order the level step lists them ("Set includes", Kevin, 2026-12-16): the cards
 * above its regular ones, each group a switch. The catalogue gives a card its group (scripts/build_catalogue.py,
 * RARITY_GROUPS and SPLIT_GROUPS); the IDs are stored with a person's switches, so they never change.
 */
val RarityGroups: List<String> = listOf(
    // Each era's top regular cards (Kevin, 2026-12-16): vintage holo rares, Pokémon-ex, LV.X, Primes, LEGENDs,
    // Pokémon-EX, BREAK, Pokémon-GX, Pokémon V, and the Double Rares.
    "holo", "pokemon-ex", "lv-x", "prime", "legend", "pokemon-ex-caps", "break", "pokemon-gx", "pokemon-v", "double-rare",
    // Sun & Moon's and Sword & Shield's alternate arts sit beside the full arts they're numbered among.
    "shining", "gold-star", "shiny", "shiny-ex", "pikachu", "illustration", "full-art", "alt-art", "mega-attack",
    "special-illustration", "futuristic",
    // The cards past a set's number, "secret" last. In Sun & Moon and Sword & Shield (Kevin, 2026-12-18) they are
    // Cosmic Eclipse's Pokémon with their Trainers, the rainbow cards, the alternate-art VMAX, and what's left under
    // "secret": the gold cards. Leaving all of them out gives the set as numbered (but Celebrations' gold Mew is
    // "secret" and numbered 25 of its 25).
    "character", "rainbow", "alt-art-secret", "secret",
)

private const val RARITY_SWITCH = "rarity:"

/** The switch that leaves [group] out ("rarity:secret"). The prefix keeps it apart from a version kind or a subset's ID. */
fun raritySwitch(group: String): String = RARITY_SWITCH + group

/** The rarity group of a [raritySwitch] key, or null for any other switch. */
fun rarityGroupOf(key: String): String? = if (key.startsWith(RARITY_SWITCH)) key.removePrefix(RARITY_SWITCH) else null

/**
 * Whether a challenge with these switches counts this version: not when its kind ("reverse-masterball"), its
 * subset ("swsh9tg") or its card's rarity group ("rarity:secret") is switched off.
 */
fun CatalogueVersion.countsWith(switchedOff: Set<String>): Boolean =
    kind !in switchedOff && setId !in switchedOff && (rarityGroup == null || raritySwitch(rarityGroup) !in switchedOff)

private const val SET_KIND_SWITCH = "sets:"

/**
 * An illustrator challenge's "Also collect" (Kevin, 2026-12-17): the kinds of set whose cards it may leave out, the
 * Black Star Promos and McDonald's, which collectors of an artist argue about. Stored as [setKindSwitch]: never rename.
 */
val AlsoCollectSetKinds: List<SetKind> = listOf(SetKind.Promo, SetKind.McDonalds)

/** The switch that leaves out every card from sets of [kind] ("sets:promo"), a set released later included. */
fun setKindSwitch(kind: SetKind): String = SET_KIND_SWITCH + kind.code

/**
 * [switchedOff] with every set a [setKindSwitch] in it leaves out, by ID: what [countsWith] reads. So a promo set
 * released after the switch was turned off is left out too. A set's challenge has none of these keys.
 */
fun withSetKinds(switchedOff: Set<String>, sets: Collection<CardSet>): Set<String> {
    if (switchedOff.none { it.startsWith(SET_KIND_SWITCH) }) return switchedOff
    return switchedOff + sets.filter { setKindSwitch(it.kind) in switchedOff }.map { it.id }
}

/** A set's rarity groups and how many cards each has, in [RarityGroups]' order. Empty for most older sets. */
fun rarityGroups(versions: List<CatalogueVersion>): List<Pair<String, Int>> =
    versions.filter { it.rarityGroup != null }
        .groupBy({ it.rarityGroup!! }, { it.cardId })
        .map { (group, cardIds) -> group to cardIds.toSet().size }
        .sortedWith(compareBy({ RarityGroups.indexOf(it.first).let { i -> if (i < 0) RarityGroups.size else i } }, { it.first }))

/**
 * How many versions each Master switch (a pattern reverse, an edition) stands for, as the level step says beside
 * it: the ones that would count with that switch on. A switched-off subset's or rarity group's versions aren't
 * among them, so with Base Set's holo rares off, 1st Edition is 86 versions, not 101.
 */
fun masterSwitchCounts(versions: List<CatalogueVersion>, switchedOff: Set<String>): Map<String, Int> {
    val others = switchedOff.filterNotTo(HashSet()) { isMasterSwitch(it) }
    return versions.filter { isMasterSwitch(it.kind) && it.countsWith(others) }.groupingBy { it.kind }.eachCount()
}

/**
 * What [level] leaves out of the counts, from what the person switched off (Kevin, 2026-12-10):
 * - The level decides reverse holos: Set has none, Master has them. A stored "reverse" (the switch
 *   before 2026-12-10) is ignored.
 * - Pattern reverses ("reverse-masterball") and editions ("1st-edition") are switched at Master only; the
 *   Set level ignores them (any edition is the card there), and keeps them stored in case the person moves
 *   to Master.
 * - Subsets ("swsh9tg") and rarity groups ("rarity:secret") are switched at both levels.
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
 * - A version counts unless its kind ("reverse-masterball"), its set ("swsh9tg") or its card's rarity group
 *   ("rarity:secret") is in [switchedOff].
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
    val counted = versions.filter { it.countsWith(switchedOff) }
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
