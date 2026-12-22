package com.pixel.pokecollect.screens

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import kotlin.time.Duration

/** Skia's test window, [screen]-sized, at 3 pixels a point like the test phones. */
@OptIn(ExperimentalTestApi::class)
actual fun runPhoneComposeUiTest(screen: TestScreen, timeout: Duration, block: suspend ComposeUiTest.() -> Unit) {
    val density = Density(3f, screen.fontScale)
    val size = with(density) { Size(screen.width.toPx(), screen.height.toPx()) }
    runSkikoComposeUiTest(size = size, density = density, testTimeout = timeout) { block() }
}
