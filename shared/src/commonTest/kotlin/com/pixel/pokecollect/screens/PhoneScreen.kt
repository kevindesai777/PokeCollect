package com.pixel.pokecollect.screens

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.time.Duration

/**
 * A screen to test on: its size in points and the text size the person chose (1 is the system's default). [name] goes
 * into a screenshot's file name.
 */
data class TestScreen(val name: String, val width: Dp, val height: Dp, val fontScale: Float = 1f) {
    /**
     * The text at [percent] %, scaled evenly, as Compose on iOS scales Dynamic Type (its accessibility sizes go past
     * 300 %). Android 14 and later scale big text less than this (at 200 %, 24 sp becomes 36 dp, not 48), and Skia's
     * test window can't do that: titles here are cut sooner than on an Android phone, body text about as soon.
     */
    fun withText(percent: Int) = copy(name = "$name-text$percent", fontScale = percent / 100f)

    /** The test window's density: 3 pixels a point, like the test phones, and this screen's text size. */
    fun density() = Density(3f, fontScale)
}

/** The iPhone 16e's screen in points: the smaller of the two test phones, where most people using the app are. */
val Phone = TestScreen("phone", 390.dp, 844.dp)

/** The narrowest Android phones the app is for (four sleeves fit there; docs/research/testing/strategy.md, L5). */
val SmallPhone = TestScreen("small", 360.dp, 640.dp)

/** A large Android phone (the Pixel 8's width: 412 dp). */
val LargePhone = TestScreen("large", 412.dp, 915.dp)

/** [LargePhone] turned on its side. */
val Landscape = TestScreen("landscape", 915.dp, 412.dp)

/** A tablet, or an open foldable: Material's "expanded" width starts at 840. */
val Tablet = TestScreen("tablet", 840.dp, 1200.dp)

val PhoneWidth = Phone.width
val PhoneHeight = Phone.height

/**
 * Runs [block] on a [screen]-sized window: on the JVM and in the iOS simulator a test window that size and density
 * (Skia's test runner), on the phone its own screen (the app is laid out in a box of [screen]'s size there, at the
 * phone's own text size).
 */
@OptIn(ExperimentalTestApi::class)
expect fun runPhoneComposeUiTest(screen: TestScreen, timeout: Duration, block: suspend ComposeUiTest.() -> Unit)
