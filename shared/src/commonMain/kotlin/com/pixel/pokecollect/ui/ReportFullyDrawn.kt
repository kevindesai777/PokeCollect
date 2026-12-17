package com.pixel.pokecollect.ui

import androidx.compose.runtime.Composable

/**
 * Tells Android the app's first screen is fully drawn once [ready] is true: its data is on screen, not just the blank
 * page the app opens on while it reads what's tracked. Startup benchmarks (:baselineprofile) read "time to full
 * display" from it. Only the first report after a launch counts, so screens opened later change nothing. Nothing on iOS.
 *
 * It also tells ART that startup is over (about 0.3 s after launch instead of its own guess, a few seconds), as
 * Google recommends: what runs after it (the catalogue load, card images) counts as post-startup in the profiles
 * the phone and Play's cloud profiles build.
 */
@Composable
internal expect fun ReportFullyDrawnWhen(ready: () -> Boolean)
