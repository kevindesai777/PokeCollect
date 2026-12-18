package com.pixel.pokecollect.ui

import com.pixel.pokecollect.data.RarityGroups
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Set includes": each rarity group's switch has a label of its own. */
class RarityGroupLabelTest {

    @Test
    fun everyGroupHasItsOwnLabel() {
        val labels = RarityGroups.map { rarityGroupLabel(it) }
        assertEquals(labels.size, labels.toSet().size)
        // A group the app doesn't know gets a label made from its ID. None of ours is left to that.
        val madeUp = RarityGroups.filter { rarityGroupLabel(it) == it.replace('-', ' ').replaceFirstChar { c -> c.uppercase() } }
        assertEquals(emptyList(), madeUp)
        assertEquals("Shiny foil", rarityGroupLabel("shiny-foil"), "one from a newer catalogue still reads")
    }

    @Test
    fun sunAndMoonsAndSwordAndShieldsGroups() {
        assertEquals(
            listOf("Alt arts", "Character rares", "Rainbow rares", "Alt art secret rares", "Secret rares"),
            listOf("alt-art", "character", "rainbow", "alt-art-secret", "secret").map { rarityGroupLabel(it) },
        )
    }
}
