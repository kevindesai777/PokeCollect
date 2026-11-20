package com.pixel.pokecollect.designsystem.catcheffects

import androidx.compose.runtime.Composable

/** Skia runs the same SkSL in the browser as on iOS. */
actual val catchEffectsSupported: Boolean = true

/** The browser's prefers-reduced-motion isn't read: only the catalogue runs here (Kevin, 2026-11-19). */
@Composable
internal actual fun rememberReducedMotionCheck(): () -> Boolean = { false }
