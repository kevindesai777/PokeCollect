package com.pixel.pokecollect.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** How a challenge's switches are stored in pokecollect.db: one text column, as it has been since 1.3. */
class ChallengeConvertersTest {

    private val converters = ChallengeConverters()

    @Test
    fun switchesStoredBeforeRarityGroupsStillRead() {
        assertEquals(emptySet(), converters.textToSwitches(""))
        assertEquals(setOf("reverse", "reverse-masterball", "swsh9tg"), converters.textToSwitches("reverse,reverse-masterball,swsh9tg"))
        assertEquals(setOf("1st-edition", "shadowless"), converters.textToSwitches("1st-edition,shadowless"))
    }

    @Test
    fun aRaritySwitchIsStoredBesideTheOthers() {
        val switches = setOf("swsh9tg", raritySwitch("special-illustration"), "reverse-masterball", raritySwitch("secret"))
        val text = converters.switchesToText(switches)
        assertEquals("rarity:secret,rarity:special-illustration,reverse-masterball,swsh9tg", text)
        assertEquals(switches, converters.textToSwitches(text))
        // No group's ID has the comma that separates the switches.
        assertEquals(emptyList(), RarityGroups.filter { ',' in it })
    }
}
