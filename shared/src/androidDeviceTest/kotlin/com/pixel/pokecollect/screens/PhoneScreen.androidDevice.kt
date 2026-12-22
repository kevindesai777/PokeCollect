package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.time.Duration

/** The phone's own screen: the app is laid out in a box of [screen]'s size, and [ScreenTest] sets its text size. */
@OptIn(ExperimentalTestApi::class)
actual fun runPhoneComposeUiTest(screen: TestScreen, timeout: Duration, block: suspend ComposeUiTest.() -> Unit) =
    runComposeUiTest(testTimeout = timeout) { block() }
