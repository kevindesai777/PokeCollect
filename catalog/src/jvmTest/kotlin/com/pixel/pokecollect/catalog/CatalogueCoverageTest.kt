package com.pixel.pokecollect.catalog

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every public component of the design system is shown somewhere in the catalogue, so its pictures
 * ([ComponentPagesScreenshotTest]) cover it, and reviewers can find it (docs/research/testing/strategy.md, L2). All 24
 * were on 2026-12-21; nothing kept it so before.
 */
class CatalogueCoverageTest {

    @Test
    fun everyComponentIsInTheCatalogue() {
        val components = File("../designsystem/src/commonMain/kotlin").walk().filter { it.extension == "kt" }
            .flatMap { file -> PublicComponent.findAll(file.readText()).map { it.groupValues[1] } }
            .toSortedSet()
        assertTrue(components.size >= 20, "Found only ${components.size} components: has the design system moved?")
        val catalogue = File("src/commonMain/kotlin").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertEquals(emptyList(), components.filter { "$it(" !in catalogue }, "Components the catalogue never shows")
    }

    private companion object {
        /** A top-level function with no visibility modifier (public), named like a component. */
        val PublicComponent = Regex("""^fun (PokeCollect\w+)\(""", RegexOption.MULTILINE)
    }
}
