package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.time.Duration

/**
 * A screen to test on: its size in points and the text size the person chose (1 is the system's default; Android goes
 * to 2, iOS's Dynamic Type further). [name] goes into a screenshot's file name.
 */
data class TestScreen(val name: String, val width: Dp, val height: Dp, val fontScale: Float = 1f) {
    fun withFontScale(scale: Float) = copy(name = "$name-text${(scale * 100).toInt()}", fontScale = scale)
}

/** The iPhone 16e's screen in points: the smaller of the two test phones, where most people using the app are. */
val Phone = TestScreen("phone", 390.dp, 844.dp)

/** The narrowest Android phones the app is for (four sleeves fit there; docs/research/testing/strategy.md, L5). */
val SmallPhone = TestScreen("small", 360.dp, 640.dp)

/** A large Android phone (the Pixel 11 Pro's size class). */
val LargePhone = TestScreen("large", 412.dp, 915.dp)

/** [LargePhone] turned on its side. */
val Landscape = TestScreen("landscape", 915.dp, 412.dp)

/** A tablet, or an open foldable: Material's "expanded" width starts at 840. */
val Tablet = TestScreen("tablet", 840.dp, 1200.dp)

val PhoneWidth = Phone.width
val PhoneHeight = Phone.height

/**
 * Runs [block] on a [screen]-sized window: on the JVM and in the iOS simulator a test window that size (Skia's test
 * runner), on the phone its own screen (the app is laid out in a box of [screen]'s size there).
 */
@OptIn(ExperimentalTestApi::class)
expect fun runPhoneComposeUiTest(screen: TestScreen, timeout: Duration, block: suspend ComposeUiTest.() -> Unit)
