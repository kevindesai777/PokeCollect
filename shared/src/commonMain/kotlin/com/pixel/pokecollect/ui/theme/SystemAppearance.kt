package com.pixel.pokecollect.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.pixel.pokecollect.settings.Appearance

/** Whether [this] appearance means dark right now: the person's choice, or the phone's setting for System. */
@Composable
fun Appearance.isDark(): Boolean = when (this) {
    Appearance.System -> isSystemInDarkTheme()
    Appearance.Light -> false
    Appearance.Dark -> true
}

/**
 * Makes what the OS draws match the app's theme: status and navigation bar icons on Android; the
 * window's interface style on iOS (status bar, keyboard, system sheets).
 */
@Composable
internal expect fun SystemAppearance(appearance: Appearance, dark: Boolean)

/**
 * Whether the app sets the OS's appearance ([SystemAppearance]). Off in the screens' tests: their test window has no
 * bars or window style to set, and an iOS test binary has no UIApplication at all (reading its scenes crashed it).
 */
internal val LocalSetsSystemAppearance = staticCompositionLocalOf { true }
