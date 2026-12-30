package com.pixel.pokecollect.catalogue

import androidx.room.useReaderConnection
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.ownPrint
import com.pixel.pokecollect.data.rarityGroups
import com.pixel.pokecollect.data.setProgress
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.MissingResourceException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.measureTime
import kotlin.time.measureTimedValue

/**
 * Loading the real catalogue into catalogue.db, and reading it back through [CatalogueRepository].
 * Room needs a platform, so this runs in the iOS simulator and on the phone.
 */
abstract class CatalogueStorageTest {

    /** A fresh catalogue.db on disk, built the way the app builds it. */
    protected abstract fun openCatalogueDatabase(): CatalogueDatabase

    /** The size of catalogue.db-wal on disk (0 when there's none). */
    protected abstract fun walBytes(): Long

    private val files = CatalogueSource { catalogueFileText(it) }
    private val index = CatalogueFiles.parseIndex(catalogueFileText("index.json"))

    /** The same catalogue under another version, as an app update with new card data brings it. */
    private val nextVersion = CatalogueSource { name ->
        files.read(name).let { if (name == "index.json") it.replaceFirst(Regex("\"version\":\"[^\"]+\""), "\"version\":\"next\"") else it }
    }

    private val db by lazy { openCatalogueDatabase() }
    private val dao by lazy { db.catalogueDao() }

    @AfterTest
    fun close() = db.close()

    @Test
    fun loadsTheWholeCatalogueOnce() = runTest {
        val parse = measureTime {
            index.sets.forEach { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        }
        val (loaded, took) = measureTimedValue { CatalogueLoader(dao, files).loadIfNeeded() }
        assertTrue(loaded)
        assertEquals(index.version, dao.version())
        assertEquals(index.sets.sumOf { it.cardCount }, dao.cardCount())
        assertEquals(index.sets.sumOf { it.masterCount }, dao.versionCount())
        println("catalogue: loaded ${dao.cardCount()} cards, ${dao.versionCount()} versions in $took (reading the files alone: $parse); ${databaseBytes()} bytes")

        val again = measureTimedValue { CatalogueLoader(dao, files).loadIfNeeded() }
        assertFalse(again.value, "the same version doesn't load again")
        println("catalogue: start with the catalogue already loaded: ${again.duration}")
    }

    @Test
    fun aNewVersionReplacesEverything() = runTest {
        CatalogueLoader(dao, files).loadIfNeeded()

        assertTrue(CatalogueLoader(dao, nextVersion).loadIfNeeded())
        assertEquals("next", dao.version())
        assertEquals(index.sets.sumOf { it.cardCount }, dao.cardCount(), "replaced, not added")
        assertEquals(index.sets.sumOf { it.masterCount }, dao.versionCount())
    }

    /**
     * A build from the public repository has no catalogue (it's private): nothing loads, reads see no sets instead
     * of an error, and a catalogue already loaded stays.
     */
    @Test
    fun aBuildWithoutTheCatalogueLoadsNothing() = runTest {
        assertFailsWith<MissingResourceException>("what the app's resources throw for a file they don't have") {
            BundledCatalogue.read("no-such-file.json")
        }
        val none = CatalogueSource { throw MissingResourceException("files/catalogue/$it") }

        assertFalse(CatalogueLoader(dao, none).loadIfNeeded())
        assertEquals(null, dao.version())
        assertEquals(emptyList(), CatalogueRepository(dao, CatalogueLoader(dao, none), backgroundScope).sets())

        CatalogueLoader(dao, files).loadIfNeeded()
        assertFalse(CatalogueLoader(dao, none).loadIfNeeded())
        assertEquals(index.version, dao.version(), "what was loaded stays")
        assertEquals(index.sets.sumOf { it.masterCount }, dao.versionCount())
    }

    /** Another language's names missing or wrong cost that language, never the catalogue: every set is there in English. */
    @Test
    fun aLanguageWhoseNamesDontFitIsLeftOut() = runTest {
        val indexText = JsonObject(
            (Json.parseToJsonElement(files.read("index.json")) as JsonObject) +
                mapOf("version" to JsonPrimitive("no-names"), "languages" to JsonArray(listOf(JsonPrimitive("fr")))),
        ).toString()
        val unnamed = """{"language":"fr","sets":{"${index.sets.first().id}":{"name":"Sans cartes","cards":{}}}}"""
        for (names in listOf(null, "not JSON", unnamed)) {
            dao.replaceAll("before", emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
            val loader = CatalogueLoader(dao, CatalogueSource { name ->
                when (name) {
                    "index.json" -> indexText
                    "names-fr.json" -> names ?: throw MissingResourceException("files/catalogue/$name")
                    else -> files.read(name)
                }
            })
            assertTrue(loader.loadIfNeeded(), "$names")
            assertEquals("no-names", dao.version())
            assertEquals(index.sets.sumOf { it.cardCount }, dao.cardCount())
            assertEquals(emptyList(), dao.languages())
        }
    }

    /** A load swaps the whole catalogue through the WAL; the loader truncates it after, so the space isn't kept. */
    @Test
    fun aLoadLeavesTheWalEmpty() = runTest {
        assertTrue(CatalogueLoader(dao, files).loadIfNeeded())
        assertEquals(0L, walBytes(), "catalogue.db-wal after the first load")
        assertTrue(CatalogueLoader(dao, nextVersion).loadIfNeeded())
        assertEquals(0L, walBytes(), "catalogue.db-wal after an update")
        assertEquals(index.sets.sumOf { it.cardCount }, dao.cardCount())
    }

    @Test
    fun theRepositoryReadsSetsCardsAndVersions() = runTest {
        val repository = CatalogueRepository(dao, CatalogueLoader(dao, files), backgroundScope)

        assertEquals(listOf("base", "gym", "neo", "lc", "ecard", "ex", "pop", "dp", "pl", "hgss", "bw", "xy", "sm", "swsh", "sv", "me"), repository.eras().map { it.id })
        assertEquals(index.sets.size, repository.sets().size)
        assertEquals(
            mapOf("normal" to 79, "holo" to 101, "reverse" to 100, "reverse-pokeball" to 100, "reverse-masterball" to 67),
            repository.set("sv08.5")?.totals,
        )
        assertEquals(listOf("swsh9tg"), repository.subsets("swsh9").map { it.id })

        val brilliantStars = repository.cards("swsh9")
        assertEquals(216, brilliantStars.size)
        assertEquals("001", brilliantStars.first().number)
        assertEquals(List(186) { "swsh9" } + List(30) { "swsh9tg" }, brilliantStars.map { it.setId }, "the set, then its gallery")
        assertEquals("TG01", brilliantStars[186].number)
        assertEquals(listOf("sv08.5-001:normal", "sv08.5-001:reverse", "sv08.5-001:reverse-pokeball", "sv08.5-001:reverse-masterball"),
            repository.cards("sv08.5").first().versions.map { it.id })

        val versions = repository.versions("sv08.5")
        assertEquals(447, setProgress(versions, emptySet(), ChallengeLevel.Master, emptySet()).total)
        // A card's rarity group comes back from the database, on the counting read and the cards' own.
        assertEquals(listOf("double-rare" to 25, "full-art" to 12, "special-illustration" to 32, "secret" to 5), rarityGroups(versions))
        assertEquals("special-illustration", repository.cards("sv08.5").single { it.number == "161" }.versions.single().rarityGroup)
    }

    @Test
    fun theRepositoryListsIllustratorsAndTheirCards() = runTest {
        val repository = CatalogueRepository(dao, CatalogueLoader(dao, files), backgroundScope)

        val fromFiles = index.sets.flatMap { CatalogueFiles.parseSet(it, catalogueFileText("${it.id}.json")) }
        val illustrators = repository.illustrators()
        assertEquals(index.illustrators.toSet(), illustrators.toSet())
        // A to Z by letters: the quote mark doesn't put "Big Mama" Tagawa first, nor the accent Mékayu last of the Ms.
        val order = illustrators.map { it.id }
        assertTrue(order.indexOf("big-mama-tagawa") in order.indexOf("atsuko-nishida")..order.indexOf("chibi"))
        assertTrue(order.indexOf("mekayu") in order.indexOf("megumi-mizutani")..order.indexOf("midori-harada"))

        // Everyone's cards and versions are the ones the files list under them, nobody's more or fewer.
        for (illustrator in illustrators) {
            val expected = fromFiles.filter { illustrator.id in it.illustratorIds }
            val cards = repository.illustratorCards(illustrator.id)
            assertEquals(expected.map { it.id }.toSet(), cards.map { it.id }.toSet(), illustrator.id)
            assertEquals(expected.size, cards.size, "${illustrator.id}: each card once")
            assertEquals(expected.flatMap { it.versions }.map { it.id }.toSet(), cards.flatMap { it.versions }.map { it.id }.toSet(), illustrator.id)
            assertEquals(expected.sumOf { it.versions.size }, dao.illustratorVersions(illustrator.id).size, illustrator.id)
        }

        val morii = repository.illustratorCards("yuka-morii")
        assertEquals("neo2-37", morii.first().id, "oldest set first")
        assertTrue(morii.all { it.illustratorIds == listOf("yuka-morii") && it.illustrator == "Yuka Morii" })
        assertEquals(morii.first().versions, repository.cards("neo2").single { it.id == "neo2-37" }.versions, "a card's versions, in its order")

        // A jointly credited card is the same card under each artist: same ID, same versions.
        val eba = repository.illustratorCards("sachiko-eba")
        val higuchi = repository.illustratorCards("shinji-higuchi")
        assertTrue(eba.isNotEmpty() && higuchi.size > eba.size)
        assertTrue(higuchi.containsAll(eba))
        assertEquals(listOf("shinji-higuchi", "sachiko-eba"), eba.first().illustratorIds)
        assertEquals("Shinji Higuchi + Sachiko Eba", eba.first().illustrator)
        assertEquals(listOf("hgss2-90:holo"), eba.first().versions.map { it.id })

        // A set's cards carry them too; a card nobody is credited for has none; nobody's list is somebody else's.
        assertEquals(listOf("shinji-higuchi", "sachiko-eba"), repository.cards("hgss2").single { it.number == "90" }.illustratorIds)
        val uncredited = fromFiles.first { it.illustrator == null }
        assertEquals(emptyList(), repository.cards(uncredited.setId).single { it.id == uncredited.id }.illustratorIds, "${uncredited.id}: nobody credited")
        assertEquals(emptyList(), repository.illustratorCards("nobody"))
        assertEquals(emptyList(), dao.illustratorVersions("nobody"))

        // An update replaces them like everything else.
        assertTrue(CatalogueLoader(dao, nextVersion).loadIfNeeded())
        assertEquals(index.illustrators.size, dao.illustrators().size)
        assertEquals(morii.size, dao.illustratorCards("yuka-morii").size)
        assertEquals(morii.sumOf { it.versions.size }, dao.illustratorVersions("yuka-morii").size)
    }

    @Test
    fun cardsCountInTheSetWhosePacksTheyComeFrom() = runTest {
        val repository = CatalogueRepository(dao, CatalogueLoader(dao, files), backgroundScope)
        fun master(versions: List<CatalogueVersion>) = setProgress(versions, emptySet(), ChallengeLevel.Master, emptySet()).total

        val celebration = repository.cards("30th")
        val energies = celebration.filter { it.fromSetId == "mee" }
        assertEquals((9..16).map { "mee-${it.toString().padStart(3, '0')}" }, energies.map { it.id })
        assertEquals(energies, celebration.filter { it.setId == "30th" }.takeLast(8), "after the set's own cards")
        assertEquals(listOf("30th", "30th-c", "30th-rgb"), celebration.map { it.setId }.distinct(), "then its subsets")

        assertEquals(199, master(repository.versions("30th")), "TCG Watchtower's count")
        assertEquals(16, master(repository.versions("mee")))
        assertEquals((1..8).map { it.toString().padStart(3, '0') }, repository.cards("mee").map { it.number })
    }

    @Test
    fun aPrintWithACorrectedFinishKeepsItsId() = runTest {
        // Every 30th Celebration card is holo. The catalogue had 86 of them as non-holos until TCGdex corrected them
        // (December 2026), so people's ticks are on "30th-001:normal". The ID stays; the app shows a holo.
        val repository = CatalogueRepository(dao, CatalogueLoader(dao, files), backgroundScope)
        val own = repository.versions("30th").filter { it.setId == "30th" }
        assertEquals(setOf("holo"), own.map { it.kind }.toSet())
        assertEquals(86, own.count { it.id.endsWith(":normal") })

        // Ticks as a phone has them from before: one of the 86, and one that was a holo all along.
        val ticks = setOf("30th-001:normal", "mee-009:holo")
        for (level in ChallengeLevel.entries) {
            val progress = setProgress(own, ticks, level, emptySet())
            assertEquals(2 to 166, progress.ticked to progress.total, "$level")
        }
        val exeggcute = repository.cards("30th").single { it.id == "30th-001" }
        assertEquals(CatalogueVersion("30th-001:normal", "30th-001", "30th", "holo"), exeggcute.versions.single())
        assertEquals(exeggcute.versions.single(), exeggcute.ownPrint(emptySet()), "what a tick at the Set level records")
    }

    @Test
    fun legendaryTreasuresAndItsRadiantCollection() = runTest {
        val repository = CatalogueRepository(dao, CatalogueLoader(dao, files), backgroundScope)
        val versions = repository.versions("bw11")
        fun master(off: Set<String>) = setProgress(versions, emptySet(), ChallengeLevel.Master, off).total

        assertEquals(listOf("rc"), repository.subsets("bw11").map { it.id })
        val cards = repository.cards("bw11")
        assertEquals(List(115) { "bw11" } + List(25) { "rc" }, cards.map { it.setId }, "the set, then its Radiant Collection")
        assertEquals("rc-RC1:holo", cards[115].versions.single().id)
        assertEquals(241, master(emptySet()), "TCG Collector's count")
        assertEquals(216, master(setOf("rc")))
        assertEquals(190, setProgress(repository.versions("bw4"), emptySet(), ChallengeLevel.Master, emptySet()).total, "Next Destinies")
    }

    @Test
    fun theRgbMewsAreASubsetThatCanBeSwitchedOff() = runTest {
        val repository = CatalogueRepository(dao, CatalogueLoader(dao, files), backgroundScope)
        val versions = repository.versions("30th")
        fun master(off: Set<String>) = setProgress(versions, emptySet(), ChallengeLevel.Master, off).total

        val mews = repository.cards("30th").filter { it.setId == "30th-rgb" }
        // Their TCGdex IDs, so ticks made when they were in the main set still count.
        assertEquals(listOf("30th-R:holo", "30th-G:holo", "30th-B:holo"), mews.flatMap { it.versions }.map { it.id })
        assertEquals(listOf("30th"), mews.map { it.fromSetId }.distinct())
        assertEquals(listOf("30th-c", "30th-rgb"), repository.subsets("30th").map { it.id })
        assertEquals(199, master(emptySet()))
        assertEquals(196, master(setOf("30th-rgb")))
    }

    @Test
    fun searchFindsSetsByNameCodeAndAlias() = runTest {
        val repository = CatalogueRepository(dao, CatalogueLoader(dao, files), backgroundScope)
        suspend fun ids(query: String) = repository.search(query).map { it.id }

        assertEquals(listOf("me03"), ids("por"))
        assertEquals(listOf("me03"), ids("Perfect Order"))
        assertEquals(listOf("2024sv"), ids("2025"))
        assertEquals(listOf("2024sv"), ids("dragon disc"))
        assertEquals(listOf("swsh10.5"), ids("Pokémon GO"))
        assertEquals(listOf("swsh10.5"), ids("pokemon go"))
        assertEquals(listOf("sv03.5"), ids("151"))
        // A subset brings its parent.
        assertEquals(listOf("swsh12", "swsh11", "swsh10", "swsh9"), ids("trainer gallery"))
        assertEquals(emptyList(), ids("  "))
    }

    private suspend fun databaseBytes(): Long = db.useReaderConnection { connection ->
        val pages = connection.usePrepared("PRAGMA page_count") { it.step(); it.getLong(0) }
        val size = connection.usePrepared("PRAGMA page_size") { it.step(); it.getLong(0) }
        pages * size
    }
}
