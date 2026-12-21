package com.pixel.pokecollect

// The JVM target is for tests only, never shipped (docs/research/testing/strategy.md).
class JvmPlatform : Platform {
    override val name: String = "JVM " + System.getProperty("java.version")
}

actual fun getPlatform(): Platform = JvmPlatform()
