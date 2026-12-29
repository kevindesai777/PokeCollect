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
            // One this app doesn't know is left out.
            languages = CardLanguage.entries.filter { it != CardLanguage.English && it.code in index.languages },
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

/**
 * The other languages' names, beside the catalogue: index.json's `languages` says which there are, and each has a file ("names-fr.json") of the sets printed in it, with every card's name by the card's ID. The same cards and
 * versions as English: a print a language never had needs more than this file.
 */
object CatalogueLanguages {

    private val json = Json { ignoreUnknownKeys = true }

    fun fileName(language: CardLanguage) = "names-${language.code}.json"

    /**
     * One language's names, checked against the English [sets] and [cards]: every card of a set it has is named, so a
     * set never shows two languages at once. A set or card the catalogue doesn't have is left out.
     */
    fun parseNames(language: CardLanguage, text: String, sets: List<CardSet>, cards: List<CatalogueCard>): LanguageNames {
        val file = json.decodeFromString<NamesFile>(text)
        check(file.language == language.code) { "${fileName(language)} is for ${file.language}" }
        val byId = sets.associateBy { it.id }
        val bySet = cards.groupBy { it.setId }
        val named = file.sets.filterKeys { it in byId }
        for ((setId, set) in named) {
            val unnamed = bySet[setId].orEmpty().filter { set.cards[it.id].isNullOrBlank() }.map { it.id }
            check(unnamed.isEmpty()) { "$setId has cards without a ${language.label} name: $unnamed" }
            val parent = byId.getValue(setId).parentSetId
            check(parent == null || parent in named) { "$setId is in ${language.label} without its set $parent" }
        }
        // A challenge counts a set with all its subsets: one left out would be counted under its English name.
        for (set in sets) {
            if (set.parentSetId in named) check(set.id in named) { "${set.parentSetId} is in ${language.label} without ${set.id}" }
        }
        return LanguageNames(
            sets = named.map { (setId, set) -> SetNameEntity(language.code, setId, set.name) },
            cards = named.flatMap { (setId, set) ->
                bySet[setId].orEmpty().map { CardNameEntity(language.code, it.id, setId, set.cards.getValue(it.id)) }
            },
        )
    }
}

class LanguageNames(val sets: List<SetNameEntity>, val cards: List<CardNameEntity>)

@Serializable
private class NamesFile(val language: String, val sets: Map<String, NamedSet>)

/** [cards]: card ID ("swsh12-001") → name. */
@Serializable
private class NamedSet(val name: String, val cards: Map<String, String>)

class CatalogueIndex(
    val version: String,
    val eras: List<Era>,
    val sets: List<CardSet>,
    val illustrators: List<Illustrator>,
    /** The languages with a names file ([CatalogueLanguages]), beside English. */
    val languages: List<CardLanguage> = emptyList(),
)

@Serializable
private class IndexFile(
    val version: String,
    val eras: List<EraLine>,
    val sets: List<SetLine>,
    val illustrators: List<IllustratorLine> = emptyList(),
    /** The codes of the languages with a names file; none in a catalogue with English alone. New names are a new [version]. */
    val languages: List<String> = emptyList(),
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
