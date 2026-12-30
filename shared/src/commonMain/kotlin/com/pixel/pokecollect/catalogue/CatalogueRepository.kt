package com.pixel.pokecollect.catalogue

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The only class that knows about catalogue.db. Every read waits for the bundled catalogue to be
 * loaded (once per process, and a real load only after an install or an update with new data).
 * [loadInBackground] starts that at app start, so the Dex Challenge never waits for it.
 */
class CatalogueRepository(
    private val dao: CatalogueDao,
    private val loader: CatalogueLoader,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val loadLock = Mutex()
    private var loaded = false

    private val setsLock = Mutex()
    private var setsCache: List<CardSet>? = null

    /** Per language: the names of the sets printed in it, by set ID. */
    private val setNamesCache = mutableMapOf<CardLanguage, Map<String, String>>()

    /** Starts the load without waiting for it. A failure is retried by the next read. */
    fun loadInBackground() {
        scope.launch {
            try {
                ensureLoaded()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Nothing to show here: the set screens call ensureLoaded() and see the error.
            }
        }
    }

    suspend fun ensureLoaded() {
        loadLock.withLock {
            if (!loaded) {
                loader.loadIfNeeded()
                loaded = true
            }
        }
    }

    /** Oldest first. */
    suspend fun eras(): List<Era> {
        ensureLoaded()
        return dao.eras().map { Era(it.id, it.name, it.sortOrder) }
    }

    /** Every set, subsets included, newest first. */
    suspend fun sets(): List<CardSet> {
        ensureLoaded()
        return setsLock.withLock {
            setsCache ?: run {
                val totals = dao.totals().groupBy({ it.setId }, { it.kind to it.total })
                dao.sets()
                    .map { it.toCardSet(totals[it.id].orEmpty().toMap()) }
                    .sortedWith(compareByDescending<CardSet> { it.releaseDate }.thenBy { it.id })
                    .also { setsCache = it }
            }
        }
    }

    /** English, then every language this build has names for. Just English until a names file is in the build. */
    suspend fun languages(): List<CardLanguage> {
        ensureLoaded()
        val there = dao.languages()
        return CardLanguage.entries.filter { it == CardLanguage.English || it.code in there }
    }

    /**
     * Every set, as [sets], under its name in [language]. A set not printed in it (or a build without that language)
     * keeps its English name: a challenge always has something to show. [printedIn] is what's offered to track.
     */
    suspend fun sets(language: CardLanguage): List<CardSet> {
        val names = setNames(language)
        return if (names.isEmpty()) sets() else sets().map { set -> names[set.id]?.let { set.copy(name = it, englishName = set.name) } ?: set }
    }

    /** The sets printed in [language], under their names in it, newest first: every set, in English. */
    suspend fun printedIn(language: CardLanguage): List<CardSet> {
        if (language == CardLanguage.English) return sets()
        val names = setNames(language)
        return sets(language).filter { it.id in names }
    }

    private suspend fun setNames(language: CardLanguage): Map<String, String> {
        if (language == CardLanguage.English) return emptyMap()
        ensureLoaded()
        return setsLock.withLock {
            setNamesCache.getOrPut(language) { dao.setNames(language.code).associate { it.setId to it.name } }
        }
    }

    suspend fun set(id: String, language: CardLanguage = CardLanguage.English): CardSet? = sets(language).firstOrNull { it.id == id }

    /** A set's subsets (Trainer Gallery…), oldest first. Empty for most sets. */
    suspend fun subsets(setId: String, language: CardLanguage = CardLanguage.English): List<CardSet> =
        sets(language).filter { it.parentSetId == setId }.sortedWith(compareBy({ it.releaseDate }, { it.id }))

    /**
     * Trackable sets whose name, code or search aliases match every word of [query] (each a word's
     * start, ignoring case, accents and punctuation), newest first. A subset that matches ("trainer
     * gallery") brings its parent. In another [language], the sets printed in it, by that name or the English one.
     */
    suspend fun search(query: String, language: CardLanguage = CardLanguage.English): List<CardSet> {
        val words = searchWords(query)
        if (words.isEmpty()) return emptyList()
        val all = printedIn(language)
        val byId = all.associateBy { it.id }
        return all
            .filter { set ->
                val haystack = searchWords(listOfNotNull(set.name, set.englishName, set.code).plus(set.aliases).joinToString(" "))
                words.all { word -> haystack.any { it.startsWith(word) } }
            }
            .mapNotNull { if (it.isTrackable) it else byId[it.parentSetId] }
            .distinct()
    }

    /**
     * What a challenge on [setId] covers: the set's cards, then each subset's, each in number order. Their names are
     * [language]'s, where it has them; the cards and versions are the same in every language.
     */
    suspend fun cards(setId: String, language: CardLanguage = CardLanguage.English): List<CatalogueCard> {
        val setIds = challengeSetIds(setId)
        val names = if (language == CardLanguage.English) emptyMap() else dao.cardNames(language.code, setIds).associate { it.cardId to it.name }
        val versions = dao.versions(setIds).groupBy { it.cardId }
        val order = setIds.withIndex().associate { (i, id) -> id to i }
        return dao.cards(setIds)
            .sortedWith(compareBy({ order.getValue(it.setId) }, { it.sortKey }))
            .map { it.toCard(versions[it.id].orEmpty()) }
            .map { card -> names[card.id]?.let { card.copy(name = it, englishName = card.name) } ?: card }
    }

    /** Just the versions of [cards]: what counting needs, without the cards. */
    suspend fun versions(setId: String): List<CatalogueVersion> =
        dao.versions(challengeSetIds(setId)).map { CatalogueVersion(it.id, it.cardId, it.setId, it.kind, it.rarityGroup) }

    /**
     * Everyone a card is credited to, people and studios, A to Z by the letters and digits of the name: "Big Mama"
     * Tagawa is under B and Mékayu between Megumi and Midori, whatever their case, accents and quote marks.
     */
    suspend fun illustrators(): List<Illustrator> {
        ensureLoaded()
        return dao.illustrators()
            .map { searchWords(it.name).joinToString(" ") to Illustrator(it.id, it.name) }
            .sortedWith(compareBy({ it.first }, { it.second.id }))
            .map { it.second }
    }

    suspend fun illustrator(id: String): Illustrator? = illustrators().firstOrNull { it.id == id }

    /** Everyone in [illustrators], with their numbers for the picker. */
    suspend fun illustratorSummaries(): List<IllustratorSummary> {
        val stats = run { ensureLoaded(); dao.illustratorStats() }.associateBy { it.illustratorId }
        return illustrators().mapNotNull { illustrator ->
            stats[illustrator.id]?.let {
                IllustratorSummary(illustrator, it.cards, it.versions, it.firstRelease.take(4), it.lastRelease.take(4))
            }
        }
    }

    /**
     * The numbers of [setIds]' own cards, by set: what [com.pixel.pokecollect.images.TcgdexAssets.imageFolder] needs
     * to place a subset's image, when only some of its parent's cards are on screen (an illustrator's).
     */
    suspend fun ownNumbers(setIds: Collection<String>): Map<String, Set<String>> {
        if (setIds.isEmpty()) return emptyMap()
        ensureLoaded()
        return dao.ownNumbers(setIds.distinct()).groupBy({ it.setId }, { it.number }).mapValues { it.value.toSet() }
    }

    /**
     * Every card listed under an illustrator, oldest set first and in number order inside a set. A jointly credited
     * card is in each of its illustrators' lists.
     */
    suspend fun illustratorCards(illustratorId: String): List<CatalogueCard> {
        val released = sets().associate { it.id to it.releaseDate }
        val versions = dao.illustratorVersions(illustratorId).groupBy { it.cardId }
        return dao.illustratorCards(illustratorId)
            .sortedWith(compareBy({ released[it.setId].orEmpty() }, { it.setId }, { it.sortKey }))
            .map { it.toCard(versions[it.id].orEmpty()) }
    }

    private suspend fun challengeSetIds(setId: String): List<String> = listOf(setId) + subsets(setId).map { it.id }
}

private fun CardSetEntity.toCardSet(totals: Map<String, Int>) = CardSet(
    id = id, eraId = eraId, serie = serie, name = name, code = code, kind = SetKind.of(kind), parentSetId = parentSetId,
    releaseDate = releaseDate, printedTotal = printedTotal, cardCount = cardCount, masterCount = masterCount,
    aliases = aliases, totals = totals,
)

private fun CardEntity.toCard(versions: List<VersionEntity>) = CatalogueCard(
    id = id, setId = setId, fromSetId = fromSetId, number = number, sortKey = sortKey, printedNumber = printedNumber, name = name,
    suffix = suffix, rarity = rarity, category = CardCategory.of(category), types = types, subtype = subtype,
    dexIds = dexIds, illustrator = illustrator, illustratorIds = illustratorIds,
    versions = versions.map { CatalogueVersion(it.id, it.cardId, it.setId, it.kind, it.rarityGroup) },
)

private val accents = mapOf(
    'á' to 'a', 'à' to 'a', 'â' to 'a', 'ä' to 'a', 'é' to 'e', 'è' to 'e', 'ê' to 'e', 'ë' to 'e',
    'í' to 'i', 'ï' to 'i', 'î' to 'i', 'ó' to 'o', 'ö' to 'o', 'ô' to 'o', 'ú' to 'u', 'ü' to 'u', 'ù' to 'u', 'û' to 'u', 'ñ' to 'n', 'ç' to 'c',
)

/** Lower case without accents, for comparing and sorting names: "Échange" → "echange", "Œuf" → "oeuf". The rest stays. */
internal fun foldAccents(text: String): String =
    text.lowercase()
        .replace("œ", "oe")
        .replace("æ", "ae")
        .map { accents[it] ?: it }
        .joinToString("")

/** French "d'" and "l'" at the start of a word: a word of their own, so "ondine" finds "Psykokwak d'Ondine". Not "N's". */
private val elision = Regex("(^|[^a-z0-9'’])([dl])['’]")

/**
 * "Pokémon GO" → [pokemon, go]; "Champion's Path" → [champions, path]; "BRS:TG" → [brs, tg];
 * "Psykokwak d'Ondine" → [psykokwak, d, ondine].
 */
internal fun searchWords(text: String): List<String> =
    foldAccents(text)
        .replace(elision) { "${it.groupValues[1]}${it.groupValues[2]} " }
        .filter { it != '\'' && it != '’' }
        .split(Regex("[^a-z0-9]+"))
        .filter { it.isNotEmpty() }
