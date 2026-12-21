package com.pixel.pokecollect.settings

import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsRepositoryTest {
    private class MapStore(val values: MutableMap<String, String> = mutableMapOf()) : SettingsStore {
        override fun getString(key: String) = values[key]
        override fun putString(key: String, value: String) {
            values[key] = value
        }
    }

    @Test
    fun followsThePhoneUntilSomethingIsChosen() {
        assertEquals(Appearance.System, SettingsRepository(MapStore()).appearance.value)
    }

    @Test
    fun theChoiceSurvivesARestart() {
        val store = MapStore()
        SettingsRepository(store).setAppearance(Appearance.Dark)
        assertEquals(Appearance.Dark, SettingsRepository(store).appearance.value)
    }

    @Test
    fun anUnknownSavedValueFallsBackToSystem() {
        val store = MapStore(mutableMapOf("appearance" to "Sepia"))
        assertEquals(Appearance.System, SettingsRepository(store).appearance.value)
    }

    @Test
    fun catchEffectsAreOnByDefault() {
        assertTrue(SettingsRepository(MapStore()).catchEffects.value)
    }

    @Test
    fun catchEffectsStayOffAfterARestart() {
        val store = MapStore()
        SettingsRepository(store).setCatchEffects(false)
        assertFalse(SettingsRepository(store).catchEffects.value)
    }

    @Test
    fun catchEffectsComeBackOn() {
        val store = MapStore()
        SettingsRepository(store).setCatchEffects(false)
        SettingsRepository(store).setCatchEffects(true)
        assertTrue(SettingsRepository(store).catchEffects.value)
    }

    @Test
    fun usageStatsAreSharedUntilSwitchedOff() {
        val store = MapStore()
        assertTrue(SettingsRepository(store).shareUsage.value)
        SettingsRepository(store).setShareUsage(false)
        assertFalse(SettingsRepository(store).shareUsage.value)
        SettingsRepository(store).setShareUsage(true)
        assertTrue(SettingsRepository(store).shareUsage.value)
    }

    /** Tick in bulk's card (Kevin, 2026-12-21): kept per challenge across launches, new until it's shown. */
    @Test
    fun eachChallengesBulkCardIsKept() = kotlinx.coroutines.test.runTest {
        val store = MapStore()
        val settings = SettingsRepository(store)
        assertEquals(BulkCard.New, settings.bulkCard(7).first())
        settings.setBulkCard(7, BulkCard.Closed)
        assertEquals(BulkCard.Closed, settings.bulkCard(7).first())
        assertEquals(BulkCard.New, settings.bulkCard(8).first(), "another challenge's")
        assertEquals(BulkCard.Closed, SettingsRepository(store).bulkCard(7).first(), "after a restart")
        assertEquals(BulkCard.New, SettingsRepository(MapStore(mutableMapOf("bulk_card_7" to "Gone"))).bulkCard(7).first())
    }

    @Test
    fun anUnknownSavedValueLeavesCatchEffectsOn() {
        val store = MapStore(mutableMapOf("catch_effects" to "maybe"))
        assertTrue(SettingsRepository(store).catchEffects.value)
    }
}
