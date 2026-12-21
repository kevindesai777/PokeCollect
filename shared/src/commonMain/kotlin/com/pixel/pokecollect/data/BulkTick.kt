package com.pixel.pokecollect.data

import com.pixel.pokecollect.catalogue.CardSet
import com.pixel.pokecollect.catalogue.CatalogueCard
import com.pixel.pokecollect.catalogue.CatalogueVersion

/**
 * Tick in bulk (Kevin, 2026-12-18 and 12-21): someone who starts tracking a set they've collected for months ticks
 * what they have in pieces (every Common, every Energy reverse), then unticks the few they're missing. The plan and
 * its decisions are in the private docs/research/bulk-tick/notes.md.
 *
 * The screen has two boxes. "Cards" ticks each card's own print ([ownPrint]): a row per regular rarity the set's own
 * cards have, then a row per rarity group the challenge counts, then a row per subset. "Versions", at Master only,
 * ticks one kind of version on every card that has it beside its own print: each reverse, and Base to Neo's 1st
 * Edition and Shadowless. A reverse that is a card's only print is its own print, so it's in "Cards" (Southern
 * Islands, the Wizards, Nintendo and BW promos). Only what the challenge counts is offered.
 */
enum class BulkBox { Cards, Versions }

/** A row's kind, which the screen turns into its label. */
sealed interface BulkPieceOf {
    /** The set's own regular cards of one rarity ("Common"); null for cards printed without one (McDonald's). */
    data class Rarity(val rarity: String?) : BulkPieceOf

    /** A rarity group ("special-illustration"): the catalogue's ID. */
    data class Group(val group: String) : BulkPieceOf

    /** A subset's cards ("swsh9tg"). */
    data class Subset(val setId: String) : BulkPieceOf

    /** One version kind beside the cards' own prints ("reverse-energy", "1st-edition"). */
    data class Kind(val kind: String) : BulkPieceOf

    /**
     * A second print of a card's own kind: a promo's Cosmos or Cracked Ice holo beside its holo, XY Vivillon's High
     * Plains wings. One row for them all, as "Holos" would say nothing about which.
     */
    data object SecondPrints : BulkPieceOf
}

/**
 * A row on the bulk tick screen: the [versions] it would tick ([BulkBox.Cards]: each card's own print; [BulkBox.Versions]:
 * every version of one kind that isn't a card's own print) on [cards] cards, and how many of them are ticked already.
 */
data class BulkPiece(
    val of: BulkPieceOf,
    val box: BulkBox,
    val versions: List<CatalogueVersion>,
    val cards: Int,
    /** At Master the versions ticked; at the Set level the cards that count already (any counted version ticked). */
    val ticked: Int,
) {
    /** Stable within a screen: what the person's choice is kept by. */
    val key: String = when (of) {
        is BulkPieceOf.Rarity -> "rarity:${of.rarity.orEmpty()}"
        is BulkPieceOf.Group -> "group:${of.group}"
        is BulkPieceOf.Subset -> "subset:${of.setId}"
        is BulkPieceOf.Kind -> "kind:${of.kind}"
        BulkPieceOf.SecondPrints -> "second-prints"
    }

    /** Nothing left to tick: the row is shown done, and can't be chosen. */
    val done: Boolean get() = ticked >= (if (box == BulkBox.Cards) cards else versions.size)
}

/**
 * The rows of a set's bulk tick screen, in order: "Cards" (regular rarities commonest first, then rarity groups in
 * [RarityGroups]' order, then subsets in [subsets]' order), then at Master "Versions". [cards] is the set's and its
 * subsets' cards, as `CatalogueRepository.cards` gives them; [switchedOff] is what the challenge doesn't count at
 * [level] ([countedOff]).
 */
fun bulkPieces(
    set: CardSet,
    subsets: List<CardSet>,
    cards: List<CatalogueCard>,
    ticks: Set<String>,
    level: ChallengeLevel,
    switchedOff: Set<String>,
): List<BulkPiece> {
    val counted = cards.filter { it.countedVersions(switchedOff).isNotEmpty() }
    fun cardsPiece(of: BulkPieceOf, members: List<CatalogueCard>): BulkPiece? {
        val prints = members.mapNotNull { it.ownPrint(switchedOff) }
        if (prints.isEmpty()) return null
        val ticked = when (level) {
            ChallengeLevel.Set -> members.count { it.has(ticks, ChallengeLevel.Set, switchedOff, null) == true }
            ChallengeLevel.Master -> prints.count { it.id in ticks }
        }
        return BulkPiece(of, BulkBox.Cards, prints, members.size, ticked)
    }
    val (own, inSubsets) = counted.partition { it.setId == set.id }
    val (regular, grouped) = own.partition { it.group == null }
    val rarities = regular.groupBy { it.rarity }.entries
        .sortedWith(compareBy({ rarityRank(it.key) }, { it.key.orEmpty() }))
        .mapNotNull { (rarity, members) -> cardsPiece(BulkPieceOf.Rarity(rarity), members) }
    val groups = grouped.groupBy { it.group!! }.entries
        .sortedWith(compareBy({ RarityGroups.indexOf(it.key).let { i -> if (i < 0) RarityGroups.size else i } }, { it.key }))
        .mapNotNull { (group, members) -> cardsPiece(BulkPieceOf.Group(group), members) }
    val subsetOrder = subsets.map { it.id }
    val subsetPieces = inSubsets.groupBy { it.setId }.entries
        .sortedWith(compareBy({ subsetOrder.indexOf(it.key).let { i -> if (i < 0) subsetOrder.size else i } }, { it.key }))
        .mapNotNull { (setId, members) -> cardsPiece(BulkPieceOf.Subset(setId), members) }
    val kinds = if (level == ChallengeLevel.Master) {
        val (second, others) = counted.flatMap { card ->
            val own = card.ownPrint(switchedOff)
            card.countedVersions(switchedOff).filter { it != own }
        }.partition { it.kind == "normal" || it.kind == "holo" }
        fun versionsPiece(of: BulkPieceOf, versions: List<CatalogueVersion>) =
            BulkPiece(of, BulkBox.Versions, versions, versions.mapTo(HashSet()) { it.cardId }.size, versions.count { it.id in ticks })
        listOfNotNull(second.takeIf { it.isNotEmpty() }?.let { versionsPiece(BulkPieceOf.SecondPrints, it) }) +
            others.groupBy { it.kind }.entries
                .sortedWith(compareBy({ bulkKindOrder.indexOf(it.key).let { i -> if (i < 0) bulkKindOrder.size else i } }, { it.key }))
                .map { (kind, versions) -> versionsPiece(BulkPieceOf.Kind(kind), versions) }
    } else {
        emptyList()
    }
    return rarities + groups + subsetPieces + kinds
}

/** Editions first (an Unlimited and a Shadowless binder are the commonest vintage pair), then the reverses. */
private val bulkKindOrder = EditionKinds + listOf("reverse", "reverse-pokeball", "reverse-masterball", "reverse-energy")

/**
 * What ticking [chosen] adds: at Master each of their versions not ticked yet; at the Set level each card's own print
 * where the card doesn't count yet (a card with only its reverse ticked already counts). Never an untick.
 */
fun bulkAdds(chosen: List<BulkPiece>, cards: List<CatalogueCard>, ticks: Set<String>, level: ChallengeLevel, switchedOff: Set<String>): List<CatalogueVersion> {
    val versions = chosen.flatMap { it.versions }.distinctBy { it.id }.filter { it.id !in ticks }
    if (level == ChallengeLevel.Master) return versions
    val byId = cards.associateBy { it.id }
    return versions.filter { version -> byId[version.cardId]?.has(ticks, ChallengeLevel.Set, switchedOff, null) != true }
}

/** Whether everything [cards] count at [level] with [switchedOff] is ticked: the set's challenge is complete. */
fun isComplete(cards: List<CatalogueCard>, ticks: Set<String>, level: ChallengeLevel, switchedOff: Set<String>): Boolean {
    val progress = setProgress(cards.flatMap { it.versions }, ticks, level, switchedOff)
    return progress.total > 0 && progress.ticked >= progress.total
}

/** A card's rarity group: its versions all have the same one ([CatalogueVersion.rarityGroup]). */
private val CatalogueCard.group: String? get() = versions.firstOrNull()?.rarityGroup
