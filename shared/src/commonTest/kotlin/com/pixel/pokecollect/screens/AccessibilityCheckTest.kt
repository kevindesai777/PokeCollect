package com.pixel.pokecollect.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

/** [assertAccessible] and [cutOffTexts] catch what they're for, so a screen passing them means something. */
@OptIn(ExperimentalTestApi::class)
class AccessibilityCheckTest {

    @Test
    fun aTargetWithNoNameFails() = runPhoneComposeUiTest(Phone, 30.seconds) {
        setContent { Box(Modifier.size(48.dp).clickable {}) }
        val failure = assertFailsWith<AssertionError> { assertAccessible("test") }
        assertContains(failure.message.orEmpty(), "with no name")
    }

    @Test
    fun smallTargetsSideBySideFail() = runPhoneComposeUiTest(Phone, 30.seconds) {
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
    fun aSmallTargetWithRoomAroundItAndANamePasses() = runPhoneComposeUiTest(Phone, 30.seconds) {
        setContent { Box(Modifier.size(40.dp).semantics { contentDescription = "Alone" }.clickable {}) }
        assertAccessible("test")
    }

    @Test
    fun cutOffTextsFindsTextCutShortAndOnlyThat() = runPhoneComposeUiTest(Phone, 30.seconds) {
        setContent {
            Column {
                Text("A name much too long for its box", Modifier.width(80.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Drawn past its box and never wrapped", Modifier.width(80.dp), softWrap = false)
                Text("Two short lines", Modifier.width(80.dp), maxLines = 2)
                Text("Fits", maxLines = 1)
            }
        }
        assertEquals(listOf("A name much too long for its box", "Drawn past its box and never wrapped"), cutOffTexts())
    }
}
