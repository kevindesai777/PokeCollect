package com.pixel.pokecollect.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** What "Set includes" says while it's closed. */
class RaritySummaryTest {

    private fun options(vararg on: Boolean) =
        listOf("Double rares", "Illustration rares", "Full arts", "Special illustration rares", "Secret rares")
            .zip(on.toList()) { label, isOn -> SwitchOption("rarity:$label", label, "1 card", isOn) }

    @Test
    fun aClosedSectionSaysWhatIsLeftOut() {
        assertEquals("Every card", raritySummary(options(true, true, true, true, true)))
        assertEquals("Left out: Special illustration rares", raritySummary(options(true, true, true, false, true)))
        assertEquals("Left out: Special illustration rares and Secret rares", raritySummary(options(true, true, true, false, false)))
        assertEquals("Left out: 3 of 5 groups", raritySummary(options(true, true, false, false, false)))
    }
}
