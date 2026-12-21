package com.pixel.pokecollect.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** The bulk tick screen names a set's regular cards by their rarity (Kevin, 2026-12-21). */
class BulkTickLabelTest {
    @Test
    fun aRarityRowIsNamedInThePlural() {
        assertEquals("Commons", rarityRowLabel("Common"))
        assertEquals("Uncommons", rarityRowLabel("Uncommon"))
        assertEquals("Rares", rarityRowLabel("Rare"))
        assertEquals("Holo rares", rarityRowLabel("Holo Rare"))
        assertEquals("ACE SPEC rares", rarityRowLabel("ACE SPEC Rare"))
        assertEquals("Radiant rares", rarityRowLabel("Radiant Rare"))
        assertEquals("Promos", rarityRowLabel("Promo"))
        assertEquals("Cards", rarityRowLabel(null), "McDonald's cards have no rarity")
    }
}
