package com.pixel.pokecollect.catalogue

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile
import platform.posix.getenv

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual fun catalogueFileText(name: String): String {
    val dir = requireNotNull(getenv("CATALOGUE_DIR")?.toKString()) { "CATALOGUE_DIR isn't set" }
    return requireNotNull(NSString.stringWithContentsOfFile("$dir/$name", NSUTF8StringEncoding, null)) { "can't read $dir/$name" }
}
