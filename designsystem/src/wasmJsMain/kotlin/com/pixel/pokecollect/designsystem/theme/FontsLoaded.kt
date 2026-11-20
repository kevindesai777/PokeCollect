package com.pixel.pokecollect.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont
import pokecollect.designsystem.generated.resources.Res
import pokecollect.designsystem.generated.resources.jetbrains_mono_bold
import pokecollect.designsystem.generated.resources.jetbrains_mono_medium
import pokecollect.designsystem.generated.resources.space_grotesk_bold
import pokecollect.designsystem.generated.resources.space_grotesk_medium
import pokecollect.designsystem.generated.resources.space_grotesk_regular

/**
 * Whether the bundled fonts have loaded. On the web they download only once the first frame asks
 * for them, so that frame would draw in a fallback font and the text jump a moment later; the
 * catalogue waits for this before drawing. Web only: `preloadFont` doesn't exist on Android or
 * iOS, where fonts load from the app's own files.
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun rememberFontsLoaded(): Boolean {
    val fonts = listOf(
        preloadFont(Res.font.space_grotesk_regular, FontWeight.Normal),
        preloadFont(Res.font.space_grotesk_medium, FontWeight.Medium),
        preloadFont(Res.font.space_grotesk_bold, FontWeight.Bold),
        preloadFont(Res.font.jetbrains_mono_medium, FontWeight.Medium),
        preloadFont(Res.font.jetbrains_mono_bold, FontWeight.Bold),
    )
    return fonts.all { it.value != null }
}
