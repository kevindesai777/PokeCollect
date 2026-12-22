package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.time.Duration

/**
 * The phone's own screen: the app is laid out in a box of [screen]'s size. Its text size is the phone's: a menu or a
 * dialog opens a window of its own, which takes the phone's density whatever the test sets, so other sizes are for
 * the test window only (the JVM and the iOS simulator).
 */
@OptIn(ExperimentalTestApi::class)
actual fun runPhoneComposeUiTest(screen: TestScreen, timeout: Duration, block: suspend ComposeUiTest.() -> Unit) {
    require(screen.fontScale == 1f) { "Text sizes other than the phone's are tested in the test window, not here" }
    runComposeUiTest(testTimeout = timeout) { block() }
}
