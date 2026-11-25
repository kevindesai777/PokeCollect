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
) {
    /** A set someone can track: everything except subsets, which come with their parent. */
    val isTrackable: Boolean get() = kind != SetKind.Subset
}

data class CatalogueCard(
    /** "me03-120". */
    val id: String,
    val setId: String,
    /** TCGdex's number ("120", "TG05"): part of the ID and the image URL. */
    val number: String,
    /** Order in the set: the number, with lettered cards (30th Celebration's R, G, B Mews) after. */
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
    val illustrator: String?,
    /** In the order the card lists them. Every card has at least one. */
    val versions: List<CatalogueVersion>,
)

data class CatalogueVersion(
    /** "me03-120:holo". Never changes; a tick stores it. */
    val id: String,
    val cardId: String,
    val setId: String,
    /** normal, holo, reverse, reverse-pokeball… */
    val kind: String,
)
