package com.pixel.pokecollect.images

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import coil3.Image
import coil3.toBitmap

internal actual fun Image.toImageBitmap(): ImageBitmap = toBitmap().asComposeImageBitmap()
