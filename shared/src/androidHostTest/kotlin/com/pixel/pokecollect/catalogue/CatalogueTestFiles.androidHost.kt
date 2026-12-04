package com.pixel.pokecollect.catalogue

import java.io.File

// Gradle runs host tests in the module folder (shared/).
actual fun catalogueFileText(name: String): String =
    File("src/commonMain/composeResources/files/catalogue/$name").readText()
