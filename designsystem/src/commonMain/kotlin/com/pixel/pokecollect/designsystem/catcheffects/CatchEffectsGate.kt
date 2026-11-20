package com.pixel.pokecollect.designsystem.catcheffects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Whether this device plays catch effects at all: Android 13 (API 33) and newer, iOS, and the web.
 * Some effects need runtime shaders, which arrived in API 33; rather than keep simpler copies for
 * Android 12, older phones keep the plain fill and the About screen doesn't offer the switch.
 */
expect val catchEffectsSupported: Boolean

/**
 * Reads the device's "less motion" setting: Remove animations on Android, Reduce Motion on iOS.
 * The web doesn't ask the browser (Kevin, 2026-11-19): only the catalogue runs there.
 */
@Composable
internal expect fun rememberReducedMotionCheck(): () -> Boolean

/**
 * True while the phone asks apps for less motion. Read again each time the app comes back to the
 * foreground, which is where someone changing the setting returns from.
 */
@Composable
fun rememberSystemReducedMotion(): Boolean {
    val check = rememberReducedMotionCheck()
    var reduced by remember { mutableStateOf(check()) }
    LifecycleResumeEffect(check) {
        reduced = check()
        onPauseOrDispose {}
    }
    return reduced
}

/**
 * Whether ticking a card plays its effect. Off unless provided: the app provides it once, from the
 * device ([catchEffectsSupported]), its own switch and [rememberSystemReducedMotion]; the catalogue
 * turns it on.
 */
val LocalCatchEffects = staticCompositionLocalOf { false }
