package com.pixel.pokecollect.data

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory

/** A database path in the simulator's temporary folder, with any leftover files from an earlier run deleted. */
fun freshDatabasePath(name: String): String = "${NSTemporaryDirectory()}$name".also(::deleteDatabaseFiles)

@OptIn(ExperimentalForeignApi::class)
fun deleteDatabaseFiles(path: String) {
    for (file in listOf(path, "$path-wal", "$path-shm")) {
        NSFileManager.defaultManager.removeItemAtPath(file, error = null)
    }
}
