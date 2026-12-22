package com.pixel.pokecollect.screenshots

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performMouseInput
import io.github.takahirom.roborazzi.captureRoboImage

/**
 * Checks the whole window, menus and dialogs included, against `shared/screenshots/[name].png`, or saves it there when
 * recording (`./gradlew :shared:jvmTest -Pscreenshots=record`; gradle/screenshot-tests.gradle.kts). A picture that
 * differs fails the test and leaves `[name]_compare.png` (saved, diff, new) in `shared/build/outputs/roborazzi/`.
 *
 * Only on the JVM, recorded and checked on the Mac (no CI, so no font drift between machines). The screens show
 * placeholders: no sprites, no card art (docs/research/testing/strategy.md, L2).
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.screenshot(name: String) {
    // Clicks here are a mouse's, and it stays where it clicked: on what's there now, a hover highlight a phone never
    // shows. It moves to the top left corner first, which is margin on every screen.
    onAllNodes(isRoot())[0].performMouseInput { moveTo(Offset(1f, 1f)) }
    waitForIdle()
    (this as SkikoComposeUiTest).captureToImage().captureRoboImage("$name.png")
}
