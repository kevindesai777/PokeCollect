package com.pixel.pokecollect.designsystem.catcheffects

import androidx.compose.runtime.Composable

// The JVM target is for tests only (docs/research/testing/strategy.md). Skia runs the same SkSL here as on iOS.
actual val catchEffectsSupported: Boolean = true

/** No system setting to read on the test JVM. */
@Composable
internal actual fun rememberReducedMotionCheck(): () -> Boolean = { false }
