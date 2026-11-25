package com.pixel.pokecollect.catalogue

import kotlinx.coroutines.runBlocking

// On the phone the catalogue is in the app's resources, where the app reads it.
actual fun catalogueFileText(name: String): String = runBlocking { BundledCatalogue.read(name) }
