package com.pixel.pokecollect.data

import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.catalogue.foldAccents
import com.pixel.pokecollect.catalogue.searchWords

/** Have / Missing / All on a set's screen. */
enum class SetShow { All, Have, Missing }

enum class SetOrder { NumberUp, NumberDown, NameUp, NameDown, CommonestFirst, RarestFirst, OldestFirst, NewestFirst }

/** The orders a set's screen and preview offer, the first the default. */
val SetOrders: List<SetOrder> = listOf(
    SetOrder.NumberUp, SetOrder.NumberDown, SetOrder.NameUp, SetOrder.NameDown, SetOrder.CommonestFirst, SetOrder.RarestFirst,
)

/**
 * The orders an illustrator's screen and preview offer (Kevin, 2026-12-17): their sets oldest first, so it reads as
 * the artist's career, or newest first. A set's cards stay in number order.
 */
val IllustratorOrders: List<SetOrder> = listOf(SetOrder.OldestFirst, SetOrder.NewestFirst)

/**
 * What a set's screen shows. [kind] narrows Have / Missing to one version kind ("missing reverses");
 * null is every counted version. Not saved: each visit starts at all cards, in number order.
 */
data class SetViewOptions(
    val show: SetShow = SetShow.All,
    val kind: String? = null,
    val order: SetOrder = SetOrder.NumberUp,
)

/**
 * A titled part of a set (the main set, its secret rares, cards filed from another set, each subset), or one set of an
 * illustrator's cards, whose [subtitle] is the year it came out.
 */
data class SetSection(val title: String?, val cards: List<CatalogueCard>, val subtitle: String? = null)

/** The versions this challenge counts: none of a switched-off kind, subset or rarity group. */
fun CatalogueCard.countedVersions(switchedOff: Set<String>): List<CatalogueVersion> =
    versions.filter { it.countsWith(switchedOff) }

/**
 * The version a Set-level tick records: the card's own print, normal or else holo. With two, the first
 * in catalogue order (McDonald's 2021's normal before its holo, a promo's holo before its cosmos holo).
 * Every card in the catalogue has one (2026-12-03); the first counted version stands in otherwise. Null
 * when nothing of the card counts.
 */
fun CatalogueCard.ownPrint(switchedOff: Set<String>): CatalogueVersion? {
    val counted = countedVersions(switchedOff)
    return counted.firstOrNull { it.kind == "normal" } ?: counted.firstOrNull { it.kind == "holo" } ?: counted.firstOrNull()
}

/** A version to tick ([ticked]) or untick. */
data class TickChange(val version: CatalogueVersion, val ticked: Boolean)

/**
 * What the Set level's one tick changes. Ticking records the [ownPrint] (Kevin, 2026-12-03), so the
 * ticks still mean something if the person moves to Master. Unticking says they don't have the card:
 * every counted version comes off, a reverse ticked on the card page included. Switched-off versions
 * aren't on screen and stay as they are.
 */
fun CatalogueCard.setLevelTick(ticks: Set<String>, switchedOff: Set<String>, ticked: Boolean): List<TickChange> =
    if (ticked) {
        listOfNotNull(ownPrint(switchedOff)?.takeIf { it.id !in ticks }?.let { TickChange(it, true) })
    } else {
        countedVersions(switchedOff).filter { it.id in ticks }.map { TickChange(it, false) }
    }

/**
 * Cards whose only tick is their [ownPrint] while they have other counted versions: what the Set
 * level's tick records, so at Master some may really be reverses. The level step says how many when
 * someone moves from Set to Master.
 */
fun ticksAsOwnPrint(cards: List<CatalogueCard>, ticks: Set<String>, switchedOff: Set<String>): Int =
    cards.count { card ->
        val counted = card.countedVersions(switchedOff)
        val own = card.ownPrint(switchedOff)
        counted.size > 1 && own != null && counted.filter { it.id in ticks } == listOf(own)
    }

/**
 * Have, at this level: Set wants any counted version ticked, Master every one. With a [kind], just
 * that kind's version. A card with no such version isn't in the view at all (null).
 */
fun CatalogueCard.has(ticks: Set<String>, level: ChallengeLevel, switchedOff: Set<String>, kind: String?): Boolean? {
    val versions = countedVersions(switchedOff).filter { kind == null || it.kind == kind }
    if (versions.isEmpty()) return null
    return when {
        kind != null || level == ChallengeLevel.Set -> versions.any { it.id in ticks }
        else -> versions.all { it.id in ticks }
    }
}

/**
 * A set's cards for its screen, in sections. [keep] holds cards ticked or unticked on screen since
 * the view last changed: they stay put, so a card ticked under Missing doesn't vanish under the
 * finger. A [query] searches every counted card by name or number and ignores the view.
 *
 * [groupByRarity] (the set preview): a rarity order groups the whole set by rarity instead of by
 * section, so the secret rares and subsets' chase cards come first, not after the main set.
 */
fun setSections(
    set: CardSet,
    subsets: List<CardSet>,
    fromSetNames: Map<String, String>,
    cards: List<CatalogueCard>,
    ticks: Set<String>,
    level: ChallengeLevel,
    switchedOff: Set<String>,
    view: SetViewOptions,
    keep: Set<String> = emptySet(),
    query: String = "",
    groupByRarity: Boolean = false,
): List<SetSection> {
    val counted = cards.filter { it.countedVersions(switchedOff).isNotEmpty() }
    if (query.isNotBlank()) {
        return listOf(SetSection(null, counted.filter { it.matches(query) }.sortedBy { it.sortKey }))
    }
    val shown = counted.filter { card ->
        if (card.id in keep) return@filter true
        val has = card.has(ticks, level, switchedOff, view.kind) ?: return@filter false
        when (view.show) {
            SetShow.All -> true
            SetShow.Have -> has
            SetShow.Missing -> !has
        }
    }
    if (groupByRarity && (view.order == SetOrder.RarestFirst || view.order == SetOrder.CommonestFirst)) {
        // groupBy keeps each rarity where it first appears: the rarity order.
        val byRarity = shown.ordered(view.order).groupBy { it.rarity ?: NO_RARITY }.map { (rarity, members) -> SetSection(rarity, members) }
        return if (byRarity.size == 1) listOf(byRarity.single().copy(title = null)) else byRarity
    }
    val groups = linkedMapOf<String?, MutableList<CatalogueCard>>()
    fun add(title: String?, card: CatalogueCard) = groups.getOrPut(title) { mutableListOf() }.add(card)
    val subsetTitles = subsets.associate { it.id to subsetTitle(it.name, set.name) }
    // Fixed order of sections, whatever the cards' order.
    groups[MAIN] = mutableListOf()
    groups[SECRET] = mutableListOf()
    for (card in shown) {
        when {
            card.setId != set.id -> add(subsetTitles[card.setId] ?: card.setId, card)
            card.fromSetId != null -> add(fromSetNames[card.fromSetId] ?: card.fromSetId, card)
            card.isSecret(set) -> add(SECRET, card)
            else -> add(MAIN, card)
        }
    }
    val sections = groups.filterValues { it.isNotEmpty() }.map { (title, members) -> SetSection(title, members.ordered(view.order)) }
    // One section needs no title.
    return if (sections.size == 1) listOf(sections.single().copy(title = null)) else sections
}

/**
 * An illustrator's cards as their screen and preview show them (Kevin, 2026-12-17): a section per set, the sets in
 * [view]'s order ([IllustratorOrders]), a set's cards in number order. The section is the set the card counts in:
 * a subset by its full name ("Brilliant Stars Trainer Gallery"). [view]'s show, kind and [keep] work as on a set's
 * screen; a search finds a card by its name or number, or every card of a set by the set's name.
 */
fun illustratorSections(
    cards: List<CatalogueCard>,
    setsById: Map<String, CardSet>,
    ticks: Set<String>,
    level: ChallengeLevel,
    switchedOff: Set<String>,
    view: SetViewOptions,
    keep: Set<String> = emptySet(),
    query: String = "",
): List<SetSection> {
    val counted = cards.filter { it.countedVersions(switchedOff).isNotEmpty() }
    val shown = if (query.isNotBlank()) {
        val words = searchWords(query)
        counted.filter { card ->
            card.matches(query) ||
                (words.isNotEmpty() && searchWords(setsById[card.setId]?.name.orEmpty()).let { set -> words.all { w -> set.any { it.startsWith(w) } } })
        }
    } else {
        counted.filter { card ->
            if (card.id in keep) return@filter true
            val has = card.has(ticks, level, switchedOff, view.kind) ?: return@filter false
            when (view.show) {
                SetShow.All -> true
                SetShow.Have -> has
                SetShow.Missing -> !has
            }
        }
    }
    // Newest first turns the dates round, not the IDs: a subset has its set's date, and its ID after its set's
    // ("swsh12.5" before "swsh12.5gg"), so it stays after its set either way.
    val byDate = if (view.order == SetOrder.NewestFirst) compareByDescending<CardSet> { it.releaseDate } else compareBy { it.releaseDate }
    val setOrder = byDate.thenBy { it.id }
    return shown.groupBy { it.setId }
        .mapNotNull { (setId, members) -> setsById[setId]?.let { it to members } }
        .sortedWith(compareBy(setOrder) { it.first })
        .map { (set, members) -> SetSection(set.name, members.sortedBy { it.sortKey }, subtitle = set.releaseDate.take(4)) }
}

private const val MAIN = "Main set"
private const val SECRET = "Secret rares"
private const val NO_RARITY = "No rarity"

/** Numbered past the printed total (205/165), or lettered. */
private fun CatalogueCard.isSecret(set: CardSet): Boolean {
    if (set.printedTotal <= 0) return false
    // Printed without a number (Sun & Moon's 2017 basic Energies): TCGdex numbers them after the set's own.
    if (printedNumber == null && number.all(Char::isDigit)) return false
    // Printed against a total of its own kind: Aquapolis's 50a/147 and holo H1/H32 are in the set, 150/147 isn't.
    val printed = printedNumber?.split('/')
    if (printed?.size == 2) {
        val (n, total) = printed
        val prefix = n.takeWhile { !it.isDigit() }
        val digits = n.drop(prefix.length).takeWhile(Char::isDigit).toIntOrNull()
        val totalDigits = total.removePrefix(prefix).toIntOrNull()
        if (digits != null && totalDigits != null) return digits > totalDigits
    }
    val n = number.toIntOrNull() ?: return true
    return n > set.printedTotal
}

/** "Trainer Gallery" for "Brilliant Stars Trainer Gallery": the parent's name is already on screen. */
internal fun subsetTitle(subsetName: String, parentName: String): String =
    subsetName.removePrefix(parentName).trim().ifEmpty { subsetName }

private fun CatalogueCard.matches(query: String): Boolean {
    val trimmed = query.trim()
    val digits = trimmed.trimStart('0')
    if (trimmed.isNotEmpty() && trimmed.all { it.isDigit() }) {
        // "50" finds Aquapolis's 50a and 50b as well as TG50: the digits, without a letter on either side.
        return number.trimStart('0') == digits.ifEmpty { "0" } ||
            number.dropWhile { !it.isDigit() }.dropLastWhile { it.isLetter() }.trimStart('0') == digits
    }
    if (matchesLetteredNumber(trimmed)) return true
    val words = searchWords(trimmed)
    // Another language's card is found by its English name too ("Charizard" finds Dracaufeu): each name on its own.
    return words.isNotEmpty() && listOfNotNull(name, englishName).map(::searchWords)
        .any { name -> words.all { w -> name.any { it.startsWith(w) } } }
}

/**
 * A lettered number (TG01, GG01, SV001, CC001, SWSH001), found while it's typed: "TG" is the whole
 * Trainer Gallery, "TG0" is TG01–TG09, and "tg1" is TG01 as well as TG10–TG19. One letter is a name
 * search ("t" isn't every TG card), except for a card numbered just that letter (30th Celebration's
 * R, G and B Mews).
 */
private fun CatalogueCard.matchesLetteredNumber(query: String): Boolean {
    if (number.equals(query, ignoreCase = true)) return true
    if (query.length < 2 || !query.first().isLetter()) return false
    if (number.startsWith(query, ignoreCase = true)) return true
    val letters = query.takeWhile { it.isLetter() }
    val digits = query.drop(letters.length)
    if (digits.isEmpty() || !digits.all { it.isDigit() }) return false
    val numberLetters = number.takeWhile { it.isLetter() }
    return numberLetters.equals(letters, ignoreCase = true) &&
        number.drop(numberLetters.length).trimStart('0') == digits.trimStart('0')
}

private fun List<CatalogueCard>.ordered(order: SetOrder): List<CatalogueCard> = when (order) {
    SetOrder.NumberUp -> sortedBy { it.sortKey }
    SetOrder.NumberDown -> sortedByDescending { it.sortKey }
    // By letter whatever its accent: "Évoli" between "Dracaufeu" and "Feunard", not after "Zarbi".
    SetOrder.NameUp -> sortedWith(compareBy({ foldAccents(it.name) }, { it.sortKey }))
    SetOrder.NameDown -> sortedWith(compareByDescending<CatalogueCard> { foldAccents(it.name) }.thenBy { it.sortKey })
    SetOrder.CommonestFirst -> sortedWith(compareBy({ rarityRank(it.rarity) }, { it.sortKey }))
    SetOrder.RarestFirst -> sortedWith(compareBy({ rarestRank(it.rarity) }, { it.sortKey }))
    // An illustrator's orders sort sets, not cards (illustratorSections): inside one, number order.
    SetOrder.OldestFirst, SetOrder.NewestFirst -> sortedBy { it.sortKey }
}

/** Commonest first. A rarity not in the list goes after the ones that are. */
private val rarities = listOf(
    "Common", "Uncommon", "Rare", "Holo Rare", "Promo", "Classic Collection", "Holo Rare LV.X", "Holo Rare Prime",
    "Holo Rare LEGEND", "Holo Rare ex", "Holo Rare Star", "Holo Rare Shining", "Double Rare", "Holo Rare V", "Holo Rare VMAX", "Holo Rare VSTAR", "ACE SPEC Rare", "Radiant Rare", "Amazing Rare", "Shiny Rare", "Shiny Rare V",
    "Shiny Rare VMAX", "Ultra Rare", "Full Art Trainer", "Illustration Rare", "Shiny Ultra Rare", "Pikachu Rare",
    "Special Illustration Rare", "Black White Rare", "Futuristic Rare", "Mega Attack Rare", "Secret Rare", "Hyper Rare",
    "Mega Hyper Rare", "RGB Rare",
)

internal fun rarityRank(rarity: String?): Int = rarities.indexOf(rarity).let { if (it < 0) rarities.size else it }

/** Rarest first, the reverse of [rarityRank], except that a rarity not in the list still goes last. */
private fun rarestRank(rarity: String?): Int = rarities.indexOf(rarity).let { if (it < 0) rarities.size else rarities.lastIndex - it }
