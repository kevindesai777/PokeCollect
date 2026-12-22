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
        /**
         * A top-level public function named like a component: at the start of a line, perhaps after `@Composable` or
         * `public`, perhaps generic. Internal and private ones start with their modifier, so they don't match.
         */
        val PublicComponent = Regex("""^(?:@Composable\s+)?(?:public\s+)?fun\s+(?:<[^>]+>\s+)?(PokeCollect\w+)\(""", RegexOption.MULTILINE)
    }
}
