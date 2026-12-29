package com.pixel.pokecollect.catalogue

import com.pixel.pokecollect.screens.FixtureCatalogue
import com.pixel.pokecollect.screens.FrenchFixtureCatalogue
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Another language's names file against the catalogue it belongs to: a half-named set never gets in. */
class CatalogueLanguagesTest {

    private suspend fun parse(text: String): LanguageNames {
        val index = CatalogueFiles.parseIndex(FixtureCatalogue.read("index.json"))
        val cards = index.sets.flatMap { CatalogueFiles.parseSet(it, FixtureCatalogue.read("${it.id}.json")) }
        return CatalogueLanguages.parseNames(CardLanguage.French, text, index.sets, cards)
    }

    private val names = FrenchFixtureCatalogue.names

    @Test
    fun everyCardOfItsSetsIsNamed() = runTest {
        val parsed = parse(FrenchFixtureCatalogue.namesFile(names))
        assertEquals(listOf("fx1", "fx1g"), parsed.sets.map { it.setId })
        assertEquals(15, parsed.cards.size)
        assertEquals("Salamèche", parsed.cards.single { it.cardId == "fx1-003" }.name)
    }

    @Test
    fun aSetWithACardMissingIsRefused() = runTest {
        val (name, cards) = names.getValue("fx1")
        val error = assertFailsWith<IllegalStateException> { parse(FrenchFixtureCatalogue.namesFile(names + ("fx1" to (name to cards - "007")))) }
        assertEquals("fx1 has cards without a French name: [fx1-007]", error.message)
    }

    @Test
    fun aSetComesWithItsSubsetsOrNotAtAll() = runTest {
        assertFailsWith<IllegalStateException> { parse(FrenchFixtureCatalogue.namesFile(names - "fx1g")) }
        assertFailsWith<IllegalStateException> { parse(FrenchFixtureCatalogue.namesFile(names - "fx1")) }
    }

    @Test
    fun aSetTheCatalogueDoesntHaveIsLeftOut() = runTest {
        val parsed = parse(FrenchFixtureCatalogue.namesFile(names + ("gone" to ("Partie" to mapOf("1" to "Pikachu")))))
        assertEquals(listOf("fx1", "fx1g"), parsed.sets.map { it.setId })
    }

    @Test
    fun anotherLanguagesFileIsRefused() = runTest {
        assertFailsWith<IllegalStateException> { parse(FrenchFixtureCatalogue.namesFile(names, language = "de")) }
    }

    @Test
    fun theIndexSaysWhichLanguagesThereAre() = runTest {
        assertEquals(emptyList(), CatalogueFiles.parseIndex(FixtureCatalogue.read("index.json")).languages)
        assertEquals(listOf(CardLanguage.French), CatalogueFiles.parseIndex(FrenchFixtureCatalogue.read("index.json")).languages)
        // One a newer build knows is left out, not refused.
        val newer = """{"version":"1","eras":[],"sets":[],"languages":["xx","fr"]}"""
        assertEquals(listOf(CardLanguage.French), CatalogueFiles.parseIndex(newer).languages)
    }

    @Test
    fun frenchLettersAreSearchedWithoutTheirAccents() {
        assertEquals(listOf("coeur", "de", "foret", "pole", "ou", "brulure"), searchWords("Cœur de Forêt, Pôle où Brûlure"))
        assertEquals(listOf("fondation", "aether"), searchWords("Fondation Æther"))
    }

    /** "ondine" finds "Psykokwak d'Ondine". An English apostrophe still joins: "ns" finds N's Pokémon. */
    @Test
    fun theWordAfterAFrenchElisionIsSearchedOnItsOwn() {
        assertEquals(listOf("psykokwak", "d", "ondine"), searchWords("Psykokwak d'Ondine"))
        assertEquals(listOf("necrozma", "ailes", "de", "l", "aurore", "gx"), searchWords("Necrozma Ailes de l’Aurore GX"))
        assertEquals(listOf("echange", "d", "energie"), searchWords("Échange d'Énergie"))
        assertEquals(listOf("ns", "zoroark", "ex"), searchWords("N's Zoroark ex"))
        assertEquals(listOf("galarian", "farfetchd"), searchWords("Galarian Farfetch’d"))
        assertEquals(listOf("champions", "path"), searchWords("Champion's Path"))
    }
}
