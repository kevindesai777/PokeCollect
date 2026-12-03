package com.pixel.pokecollect.images

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import coil3.Image
import coil3.toBitmap
import kotlinx.cinterop.ExperimentalForeignApi
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask

internal actual fun Image.toImageBitmap(): ImageBitmap = toBitmap().asComposeImageBitmap()

/** In Caches/card_images: not backed up, and iOS may clear it when storage runs low. */
@OptIn(ExperimentalForeignApi::class)
fun cardImageCacheDirectory(): Path {
    val caches = NSFileManager.defaultManager.URLForDirectory(
        directory = NSCachesDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    return "${requireNotNull(caches?.path)}/card_images".toPath()
}

/**
 * On unless the app is launched with `-cardImages NO` (launch arguments land in the user defaults'
 * argument domain), for store screenshots without card art.
 */
fun cardImagesEnabled(): Boolean =
    NSUserDefaults.standardUserDefaults.objectForKey("cardImages")?.let { NSUserDefaults.standardUserDefaults.boolForKey("cardImages") } ?: true
