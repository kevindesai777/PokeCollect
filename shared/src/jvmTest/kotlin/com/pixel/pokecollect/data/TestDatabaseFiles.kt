package com.pixel.pokecollect.data

import java.io.File
import java.nio.file.Files

/** A database path in a fresh temporary folder. */
fun freshDatabasePath(name: String): String = File(Files.createTempDirectory("pokecollect-test").toFile(), name).path

fun deleteDatabaseFiles(path: String) {
    for (file in listOf(path, "$path-wal", "$path-shm")) File(file).delete()
}
