package com.pixel.pokecollect.catalogue

/** What [CatalogueRepository] hands out: plain values, no Room types. */

enum class SetKind(val code: String) {
    Main("main"),
    Special("special"),
    Promo("promo"),
    Energy("energy"),

    /** Trainer Gallery, Galarian Gallery, Shiny Vault, Classic Collection: part of its parent set. */
    Subset("subset"),
    McDonalds("mcdonalds"),
    ;

    companion object {
        fun of(code: String): SetKind = entries.firstOrNull { it.code == code }
            ?: throw IllegalArgumentException("unknown set kind $code")
    }
}

enum class CardCategory(val code: String) {
    Pokemon("pokemon"),
    Trainer("trainer"),
    Energy("energy"),
    ;

    companion object {
        fun of(code: String): CardCategory = entries.firstOrNull { it.code == code }
            ?: throw IllegalArgumentException("unknown card category $code")
    }
}

data class Era(val id: String, val name: String, val sortOrder: Int)

data class CardSet(
    val id: String,
    val eraId: String,
    /** TCGdex's folder in image URLs. */
    val serie: String,
    val name: String,
    val code: String?,
    val kind: SetKind,
    /** For a [SetKind.Subset]: the set it belongs to. */
    val parentSetId: String?,
    /** yyyy-mm-dd. */
    val releaseDate: String,
    val printedTotal: Int,
    val cardCount: Int,
    /** Every version in this set alone, not its subsets. */
    val masterCount: Int,
    val aliases: List<String>,
    /** Versions by kind ("reverse-pokeball" → 100), in catalogue order. */
    val totals: Map<String, Int>,
    /** The English name while [name] is another language's: a search finds the set by either. */
    val englishName: String? = null,
) {
    /** A set someone can track: everything except subsets, which come with their parent. */
    val isTrackable: Boolean get() = kind != SetKind.Subset
}

data class CatalogueCard(
    /** "me03-120": TCGdex's set ID ([fromSetId] if there is one) and [number]. */
    val id: String,
    /** The set the card counts in: the one whose packs it comes out of. */
    val setId: String,
    /**
     * The set TCGdex files the card under, when that isn't [setId]: MEE 009–016 are 30th Celebration's
     * energies. The ID and the image URL use it. Null for nearly every card.
     */
    val fromSetId: String?,
    /** TCGdex's number ("120", "TG05"): part of the ID and the image URL. */
    val number: String,
    /** Order in the set: the number, then lettered ones, then [fromSetId]'s. */
    val sortKey: Int,
    /** As printed ("120/088"), where the catalogue knows it. */
    val printedNumber: String?,
    val name: String,
    val suffix: String?,
    val rarity: String?,
    val category: CardCategory,
    /** TCG types, lower case ("fighting"); empty for trainers and energy. */
    val types: List<String>,
    /** supporter, item, tool, stadium, basic, special. */
    val subtype: String?,
    val dexIds: List<Int>,
    /** The credit as the card prints it ("Shinji Higuchi + Sachiko Eba"); null where nobody is credited. */
    val illustrator: String?,
    /**
     * The [Illustrator.id] of everyone that credit names, in its order: the card is listed under each of them.
     * Nearly always one; empty when [illustrator] is null.
     */
    val illustratorIds: List<String> = emptyList(),
    /** In the order the card lists them. Every card has at least one. */
    val versions: List<CatalogueVersion>,
    /** The English name while [name] is another language's: a search finds the card by either. */
    val englishName: String? = null,
)

/**
 * Someone cards are credited to: a person or a studio. A jointly credited card is listed under each of them; there is
 * no entry for the pair.
 */
data class Illustrator(
    /** "yuka-morii". Never changes (scripts/catalogue/illustrator-ids.txt), even when [name] is respelt. */
    val id: String,
    val name: String,
)

/** An illustrator in the picker: their cards (the Set level) and versions (Master), and the years they span. */
data class IllustratorSummary(
    val illustrator: Illustrator,
    val cards: Int,
    val versions: Int,
    /** "2001" and "2026": the release years of the first and last set with a card of theirs. */
    val firstYear: String,
    val lastYear: String,
)

data class CatalogueVersion(
    /** "me03-120:holo". Never changes; a tick stores it. */
    val id: String,
    val cardId: String,
    val setId: String,
    /** normal, holo, reverse, reverse-pokeball… */
    val kind: String,
    /**
     * The card's "Set includes" group ("special-illustration", "secret"…): the cards above a set's regular ones,
     * which a challenge can leave out a group at a time. Null for a regular card, which always counts, and for
     * every card of a subset. A card's versions all have the same one.
     */
    val rarityGroup: String? = null,
)
