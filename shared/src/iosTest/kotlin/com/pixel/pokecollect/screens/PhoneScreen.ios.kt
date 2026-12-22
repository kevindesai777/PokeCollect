package com.pixel.pokecollect.screens

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import kotlin.time.Duration

/** Skia's test window, [screen]-sized, at [TestScreen.density]: menus and dialogs get the same text size. */
@OptIn(ExperimentalTestApi::class)
actual fun runPhoneComposeUiTest(screen: TestScreen, timeout: Duration, block: suspend ComposeUiTest.() -> Unit) {
    val density = screen.density()
    val size = with(density) { Size(screen.width.toPx(), screen.height.toPx()) }
    runSkikoComposeUiTest(size = size, density = density, testTimeout = timeout) { block() }
}
