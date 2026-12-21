package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import kotlin.time.Duration

/** The iPhone 16e's screen in points: the smaller of the two test phones, where most people using the app are. */
val PhoneWidth = 390.dp
val PhoneHeight = 844.dp

/**
 * Runs [block] on a phone-sized screen: on the JVM and in the iOS simulator a test window that size (Skia's test
 * runner), on the phone its own screen.
 */
@OptIn(ExperimentalTestApi::class)
expect fun runPhoneComposeUiTest(timeout: Duration, block: suspend ComposeUiTest.() -> Unit)
