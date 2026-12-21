package com.pixel.pokecollect.screens

import com.pixel.pokecollect.catalogue.CatalogueDatabase
import com.pixel.pokecollect.data.AppDatabase

// Room's bundled driver has no library for the Mac on the Android host, so the screens' tests run on the JVM target
// instead (shared/build.gradle.kts leaves them out here).
actual fun openTestDatabases(): Pair<AppDatabase, CatalogueDatabase> =
    error("The screens' tests don't run on the Android host: run :shared:jvmTest")
