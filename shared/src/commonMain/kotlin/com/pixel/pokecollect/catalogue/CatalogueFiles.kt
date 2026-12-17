package com.pixel.pokecollect.catalogue

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pokecollect.shared.generated.resources.Res

/** Where the catalogue's files come from: the app's resources, or a folder in tests. */
fun interface CatalogueSource {
    /** A file of files/catalogue/ ("index.json", "me03.json"), as text. */
    suspend fun read(name: String): String
}

/** The files the app ships with. They're private: a build from the public repository has none (see [CatalogueLoader]). */
object BundledCatalogue : CatalogueSource {
    override suspend fun read(name: String): String = Res.readBytes("files/catalogue/$name").decodeToString()
}

/** Reads the bundled files into the catalogue's values. Pure: no database. */
object CatalogueFiles {

    private val json = Json { ignoreUnknownKeys = true }

    fun parseIndex(text: String): CatalogueIndex {
        val index = json.decodeFromString<IndexFile>(text)
        return CatalogueIndex(
            version = index.version,
            eras = index.eras.map { Era(it.id, it.name, it.order) },
            sets = index.sets.map { s ->
                CardSet(
                    id = s.id, eraId = s.era, serie = s.serie, name = s.name, code = s.code, kind = SetKind.of(s.kind),
                    parentSetId = s.parent, releaseDate = s.released, printedTotal = s.printedTotal,
                    cardCount = s.cards, masterCount = s.master, aliases = s.aliases, totals = s.versions,
                )
            },
            illustrators = index.illustrators.map { Illustrator(it.id, it.name) },
        )
    }

    /** One set file's cards, checked against its line in the index. */
    fun parseSet(set: CardSet, text: String): List<CatalogueCard> {
        val file = json.decodeFromString<SetFile>(text)
        check(file.set == set.id) { "${set.id}.json is for ${file.set}" }
        val cards = file.cards.map { c ->
            val cardId = "${c.from ?: set.id}-${c.number}"
            CatalogueCard(
                id = cardId, setId = set.id, fromSetId = c.from, number = c.number, sortKey = c.sort, printedNumber = c.printed, name = c.name,
                suffix = c.suffix, rarity = c.rarity, category = CardCategory.of(c.category), types = c.types,
                subtype = c.subtype, dexIds = c.dex, illustrator = c.illustrator, illustratorIds = c.illustrators,
                versions = c.versions.map { (key, kind) -> CatalogueVersion("$cardId:$key", cardId, set.id, kind, c.group) },
            )
        }
        check(cards.size == set.cardCount) { "${set.id}: ${cards.size} cards, the index says ${set.cardCount}" }
        check(cards.all { it.versions.isNotEmpty() }) { "${set.id}: a card without a version" }
        check(cards.sumOf { it.versions.size } == set.masterCount) { "${set.id}: versions don't add up to ${set.masterCount}" }
        return cards
    }
}

class CatalogueIndex(val version: String, val eras: List<Era>, val sets: List<CardSet>, val illustrators: List<Illustrator>)

@Serializable
private class IndexFile(
    val version: String,
    val eras: List<EraLine>,
    val sets: List<SetLine>,
    val illustrators: List<IllustratorLine> = emptyList(),
)

@Serializable
private class IllustratorLine(val id: String, val name: String)

@Serializable
private class EraLine(val id: String, val name: String, val order: Int)

@Serializable
private class SetLine(
    val id: String,
    val era: String,
    val serie: String,
    val name: String,
    val code: String? = null,
    val kind: String,
    val parent: String? = null,
    val released: String,
    val printedTotal: Int,
    val cards: Int,
    val versions: Map<String, Int>,
    val master: Int,
    val aliases: List<String> = emptyList(),
)

@Serializable
private class SetFile(val set: String, val cards: List<CardLine>)

@Serializable
private class CardLine(
    val number: String,
    /** The TCGdex set the card is filed under, when it counts in another set's file. */
    val from: String? = null,
    val sort: Int,
    val printed: String? = null,
    val name: String,
    val suffix: String? = null,
    val rarity: String? = null,
    /** The card's "Set includes" group; none for a regular card. */
    val group: String? = null,
    val category: String,
    val types: List<String> = emptyList(),
    val subtype: String? = null,
    val dex: List<Int> = emptyList(),
    val illustrator: String? = null,
    /** The IDs of the illustrators that credit names. */
    val illustrators: List<String> = emptyList(),
    /** Version key → kind, in the card's order. */
    val versions: Map<String, String>,
)
