package com.pixel.pokecollect.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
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
