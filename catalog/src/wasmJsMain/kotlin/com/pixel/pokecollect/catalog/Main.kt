package com.pixel.pokecollect.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeViewport
import com.pixel.pokecollect.designsystem.theme.rememberFontsLoaded
import kotlinx.browser.window
import kotlinx.coroutines.delay

/**
 * Opens on the page named in the URL fragment (…/#colours) and keeps the fragment in step, so a
 * reviewer can link to a page. `?theme=light` or `?theme=dark` picks the theme; otherwise it
 * follows the browser. `?timing` logs load timings to the console.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val params = window.location.search.removePrefix("?").split("&").associate { it.substringBefore("=") to it.substringAfter("=", "") }
    val timing = "timing" in params
    if (timing) println("[timing] main() at ${now()} ms")
    val initial = Page.fromSlug(window.location.hash.removePrefix("#")) ?: Page.entries.first()
    val dark = when (params["theme"]) {
        "light" -> false
        "dark" -> true
        else -> null
    }
    ComposeViewport {
        // Until the fonts are in, the page shows only its background (index.html sets it), rather
        // than a frame of fallback text that jumps when Space Grotesk arrives. If they never come
        // (headless Chrome with a fresh profile never gets them: Compose's loader waits on the
        // Cache Storage API first), draw anyway after 2 s rather than stay blank.
        val fontsLoaded = rememberFontsLoaded()
        var gaveUp by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            delay(2_000)
            gaveUp = true
        }
        if (fontsLoaded || gaveUp) {
            if (timing) {
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    println("[timing] first frame at ${now()} ms, " + if (fontsLoaded) "with fonts" else "WITHOUT fonts")
                }
            }
            Catalog(initialPage = initial, initialDark = dark, onPageChange = { window.location.hash = it.slug })
        } else {
            Box(Modifier.fillMaxSize())
        }
    }
}

/** Milliseconds since the page started loading. */
private fun now(): Int = js("Math.round(performance.now())")
