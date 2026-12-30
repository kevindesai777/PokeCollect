package com.pixel.pokecollect.catalogue

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.MissingResourceException

/**
 * Loads the bundled catalogue into catalogue.db, like DatasetSeeder does for the species list.
 *
 * Reads only index.json when the stored version matches, so most starts cost one small file. When
 * it differs (a new install, or an app update with new card data), every set is read and swapped in
 * in one transaction. A bad file throws before anything is written, and the next start tries again. Not another
 * language's names, though: without them the catalogue loads in English, which is most people's.
 */
class CatalogueLoader(
    private val dao: CatalogueDao,
    private val source: CatalogueSource = BundledCatalogue,
) {

    /** Returns true if it loaded, false if the catalogue was already this version or isn't in the build. */
    suspend fun loadIfNeeded(): Boolean {
        val indexText = try {
            source.read("index.json")
        } catch (_: MissingResourceException) {
            // A build from the public repository: the card catalogue is private and not in it. The app runs with no
            // sets, and a phone keeps the catalogue it has. A release can't ship like this: the release lane stops it.
            return false
        }
        val index = CatalogueFiles.parseIndex(indexText)
        if (dao.version() == index.version) return false
        val (cards, names) = withContext(Dispatchers.Default) {
            val cards = index.sets.flatMap { set -> CatalogueFiles.parseSet(set, source.read("${set.id}.json")) }
            cards to index.languages.mapNotNull { names(it, index.sets, cards) }
        }
        dao.replaceAll(
            version = index.version,
            eras = index.eras.map { EraEntity(it.id, it.name, it.sortOrder) },
            sets = index.sets.map { it.toEntity() },
            totals = index.sets.flatMap { set -> set.totals.map { (kind, total) -> SetTotalEntity(set.id, kind, total) } },
            cards = cards.map { it.toEntity() },
            versions = cards.flatMap { card ->
                card.versions.mapIndexed { position, v -> VersionEntity(v.id, v.cardId, v.setId, v.kind, position, v.rarityGroup) }
            },
            illustrators = index.illustrators.map { IllustratorEntity(it.id, it.name) },
            cardIllustrators = cards.flatMap { card -> card.illustratorIds.distinct().map { CardIllustratorEntity(it, card.id) } },
            setNames = names.flatMap { it.sets },
            cardNames = names.flatMap { it.cards },
        )
        // Housekeeping: gives back the disk space the swap left in the WAL. A failure costs only that space, so it
        // never fails the load.
        try {
            dao.truncateWal()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        return true
    }

    /**
     * One language's names, or null when its file isn't there or doesn't fit: that language isn't offered until the next
     * catalogue version, and its challenges show English names. CatalogueFilesTest and scripts/check_bundle.sh stop a
     * build like that before it's released.
     */
    private suspend fun names(language: CardLanguage, sets: List<CardSet>, cards: List<CatalogueCard>): LanguageNames? = try {
        CatalogueLanguages.parseNames(language, source.read(CatalogueLanguages.fileName(language)), sets, cards)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

private fun CardSet.toEntity() = CardSetEntity(
    id = id, eraId = eraId, serie = serie, name = name, code = code, kind = kind.code, parentSetId = parentSetId,
    releaseDate = releaseDate, printedTotal = printedTotal, cardCount = cardCount, masterCount = masterCount,
    aliases = aliases,
)

private fun CatalogueCard.toEntity() = CardEntity(
    id = id, setId = setId, fromSetId = fromSetId, number = number, sortKey = sortKey, printedNumber = printedNumber, name = name,
    suffix = suffix, rarity = rarity, category = category.code, types = types, subtype = subtype, dexIds = dexIds,
    illustrator = illustrator, illustratorIds = illustratorIds,
)
