package com.pixel.pokecollect.catalogue

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import java.io.File

/**
 * In the no-backup folder, not the database folder: data_extraction_rules.xml backs up the whole
 * database domain (for pokecollect.db), which would otherwise take this file too.
 */
fun catalogueDatabaseBuilder(context: Context): RoomDatabase.Builder<CatalogueDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<CatalogueDatabase>(
        context = appContext,
        name = File(appContext.noBackupFilesDir, CATALOGUE_DATABASE_NAME).absolutePath,
    )
}
