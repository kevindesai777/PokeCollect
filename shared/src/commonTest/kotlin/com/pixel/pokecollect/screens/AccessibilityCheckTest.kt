package com.pixel.pokecollect.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

/** [assertAccessible] catches what it's for, so a screen passing it means something. */
@OptIn(ExperimentalTestApi::class)
class AccessibilityCheckTest {

    @Test
    fun aTargetWithNoNameFails() = runPhoneComposeUiTest(30.seconds) {
        setContent { Box(Modifier.size(48.dp).clickable {}) }
        val failure = assertFailsWith<AssertionError> { assertAccessible("test") }
        assertContains(failure.message.orEmpty(), "with no name")
    }

    @Test
    fun smallTargetsSideBySideFail() = runPhoneComposeUiTest(30.seconds) {
        setContent {
            Row {
                Box(Modifier.size(32.dp).semantics { contentDescription = "Left" }.clickable {})
                Box(Modifier.size(32.dp).semantics { contentDescription = "Right" }.clickable {})
            }
        }
        val failure = assertFailsWith<AssertionError> { assertAccessible("test") }
        assertContains(failure.message.orEmpty(), "“Left” (tappable, 32 × 32 dp) has “Right” inside its 48 dp touch area")
    }

    @Test
    fun aSmallTargetWithRoomAroundItAndANamePasses() = runPhoneComposeUiTest(30.seconds) {
        setContent { Box(Modifier.size(40.dp).semantics { contentDescription = "Alone" }.clickable {}) }
        assertAccessible("test")
    }
}
