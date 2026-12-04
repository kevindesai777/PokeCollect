package com.pixel.pokecollect.images

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil3.Image
import coil3.toBitmap
import okio.Path
import okio.Path.Companion.toOkioPath

internal actual fun Image.toImageBitmap(): ImageBitmap = toBitmap().asImageBitmap()

/** In the app's cache folder: Android may clear it when storage runs low, which is fine. */
fun cardImageCacheDirectory(context: Context): Path = context.cacheDir.resolve("card_images").toOkioPath()
