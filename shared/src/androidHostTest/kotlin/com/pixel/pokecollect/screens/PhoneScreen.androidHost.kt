package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import kotlin.time.Duration

// Not run here: see TestDatabases.androidHost.kt.
@OptIn(ExperimentalTestApi::class)
actual fun runPhoneComposeUiTest(screen: TestScreen, timeout: Duration, block: suspend ComposeUiTest.() -> Unit): Unit =
    error("The screens' tests don't run on the Android host: run :shared:jvmTest")
