package com.pixel.pokecollect.catalogue

import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

/**
 * In Application Support/catalogue/, marked excluded from backup: Apple's storage guidelines for
 * data the app can re-create. The mark is on the folder, so it covers SQLite's -wal and -shm files.
 */
fun catalogueDatabaseBuilder(): RoomDatabase.Builder<CatalogueDatabase> =
    Room.databaseBuilder<CatalogueDatabase>(name = "${catalogueDirectory().path}/$CATALOGUE_DATABASE_NAME")

@OptIn(ExperimentalForeignApi::class)
private fun catalogueDirectory(): NSURL {
    val files = NSFileManager.defaultManager
    val support = requireNotNull(
        files.URLForDirectory(
            directory = NSApplicationSupportDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        ),
    )
    val directory = requireNotNull(support.URLByAppendingPathComponent("catalogue", isDirectory = true))
    files.createDirectoryAtURL(directory, withIntermediateDirectories = true, attributes = null, error = null)
    directory.setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null)
    return directory
}
