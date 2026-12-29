package com.pixel.pokecollect.catalogue

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

// Reference data from files/catalogue/ (scripts/build_catalogue.py). Replaced wholesale when the
// bundled catalogue version changes; nothing here is the person's data. Image and logo URLs aren't
// stored: they follow from the IDs (assets.tcgdex.net/en/{serie}/{set}/{number}/low.webp, with a
// card's fromSetId as {set} when it has one).

@Entity(tableName = "era")
data class EraEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** Oldest first; the set picker shows them newest first. */
    val sortOrder: Int,
)

@Entity(tableName = "card_set")
data class CardSetEntity(
    @PrimaryKey val id: String,
    val eraId: String,
    /** TCGdex's folder in image URLs ("mc" for McDonald's sets, whose era is swsh or sv). */
    val serie: String,
    val name: String,
    /** "POR"; null when TCGdex has none (SWSH promos). */
    val code: String?,
    /** main, special, promo, energy, subset, mcdonalds. */
    val kind: String,
    /** A subset's set ("swsh9" for "swsh9tg"); null otherwise. */
    val parentSetId: String?,
    /** yyyy-mm-dd. */
    val releaseDate: String,
    /** The number printed after the slash (088 in 120/088); 0 for promos. */
    val printedTotal: Int,
    val cardCount: Int,
    /** Every version in this set alone; a parent's subsets are their own rows. */
    val masterCount: Int,
    /** Extra search words ("2025", "Dragon Discovery"). */
    val aliases: List<String>,
)

/** How many versions of each kind a set has: "out of" for its progress, without reading its versions. */
@Entity(tableName = "set_total", primaryKeys = ["setId", "kind"])
data class SetTotalEntity(
    val setId: String,
    val kind: String,
    val total: Int,
)

@Entity(tableName = "card", indices = [Index(value = ["setId", "sortKey"])])
data class CardEntity(
    /** "me03-120": TCGdex's set ID ([fromSetId] if there is one) and [number]. */
    @PrimaryKey val id: String,
    /** The set it counts in. */
    val setId: String,
    /** TCGdex's set, when the card counts in another (MEE 009–016 in 30th Celebration); in the ID and image URL. */
    val fromSetId: String?,
    /** TCGdex's number ("120", "TG05", "3"); part of the ID and the image URL. */
    val number: String,
    val sortKey: Int,
    /** As printed ("120/088"), where the build knows the format. */
    val printedNumber: String?,
    val name: String,
    val suffix: String?,
    val rarity: String?,
    /** pokemon, trainer, energy. */
    val category: String,
    /** TCG types, lower case ("fighting"); empty for trainers and energy. */
    val types: List<String>,
    /** Trainer or energy kind: supporter, item, tool, stadium, basic, special. */
    val subtype: String?,
    val dexIds: List<Int>,
    /** The credit as printed. */
    val illustrator: String?,
    /** Who that credit names ([IllustratorEntity.id]); [CardIllustratorEntity] has the same, to look up by illustrator. */
    val illustratorIds: List<String>,
)

@Entity(tableName = "illustrator")
data class IllustratorEntity(
    /** "yuka-morii". Never changes (scripts/catalogue/illustrator-ids.txt). */
    @PrimaryKey val id: String,
    val name: String,
)

/** A row of [CatalogueDao.illustratorStats]. */
data class IllustratorStats(val illustratorId: String, val cards: Int, val versions: Int, val firstRelease: String, val lastRelease: String)

/** A row of [CatalogueDao.ownNumbers]. */
data class SetNumber(val setId: String, val number: String)

/**
 * One row per illustrator of a card: a jointly credited card has a row for each. The key starts with the illustrator,
 * so it is the index for "this illustrator's cards"; a card's own illustrators are on its row ([CardEntity.illustratorIds]).
 */
@Entity(tableName = "card_illustrator", primaryKeys = ["illustratorId", "cardId"])
data class CardIllustratorEntity(
    val illustratorId: String,
    val cardId: String,
)

@Entity(tableName = "version", indices = [Index(value = ["setId"])])
data class VersionEntity(
    /** "me03-120:holo": the card ID and the version key. Never changes (scripts/catalogue/version-ids.txt). */
    @PrimaryKey val id: String,
    val cardId: String,
    val setId: String,
    /** normal, holo, reverse, reverse-pokeball… What a tick counts as and what a switch turns off. */
    val kind: String,
    /** Order on the card, as the catalogue lists them. */
    val position: Int,
    /** The card's "Set includes" group ("secret"), which a switch leaves out; null for a regular card. */
    val rarityGroup: String?,
)

/**
 * A set as printed in another language ([CardLanguage.code]). A row means the set was printed in it: a set without one
 * isn't offered in that language.
 */
@Entity(tableName = "set_name", primaryKeys = ["language", "setId"])
data class SetNameEntity(
    val language: String,
    val setId: String,
    val name: String,
)

/** A card's name in another language, for the sets that have a [SetNameEntity]. */
@Entity(tableName = "card_name", primaryKeys = ["language", "cardId"], indices = [Index(value = ["language", "setId"])])
data class CardNameEntity(
    val language: String,
    val cardId: String,
    val setId: String,
    val name: String,
)

@Entity(tableName = "catalogue_meta")
data class CatalogueMetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)

class CatalogueConverters {
    @TypeConverter
    fun stringsToText(values: List<String>): String = values.joinToString(",")

    @TypeConverter
    fun textToStrings(text: String): List<String> = text.split(',').filter { it.isNotEmpty() }

    @TypeConverter
    fun intsToText(values: List<Int>): String = values.joinToString(",")

    @TypeConverter
    fun textToInts(text: String): List<Int> = text.split(',').filter { it.isNotEmpty() }.map { it.toInt() }
}
