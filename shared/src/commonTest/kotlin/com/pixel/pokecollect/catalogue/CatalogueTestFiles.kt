package com.pixel.pokecollect.catalogue

/**
 * A file of the bundled catalogue (files/catalogue/), as text. Tests read the real files, so a data
 * update runs them against the new catalogue. The JVM reads the source tree, the iOS simulator the
 * folder in CATALOGUE_DIR (shared/build.gradle.kts), the phone the app's resources.
 */
expect fun catalogueFileText(name: String): String

/** Every set's versions, its subsets' included, as counting sees them. */
fun catalogueVersions(vararg setIds: String): List<CatalogueVersion> {
    val index = CatalogueFiles.parseIndex(catalogueFileText("index.json"))
    return setIds.flatMap { id ->
        val set = index.sets.first { it.id == id }
        CatalogueFiles.parseSet(set, catalogueFileText("$id.json")).flatMap { it.versions }
    }
}
