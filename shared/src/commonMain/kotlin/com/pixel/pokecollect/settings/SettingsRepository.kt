package com.pixel.pokecollect.settings

import com.pixel.pokecollect.catalogue.CardLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Light or dark: follow the phone, or the person's choice. */
enum class Appearance { System, Light, Dark }

/**
 * Where a set challenge's "Already collecting this set?" card stands (tick in bulk, Kevin 2026-12-21). It shows
 * while [New] or [Offered] and the set is under 5% ticked; [Closed] (its ×) and [Used] hide it for good, until Start
 * fresh makes it [New] again. Stored by name: never rename.
 */
enum class BulkCard {
    /** Never shown yet: the first showing is reported. */
    New,
    Offered,
    Closed,
    Used,
}

/**
 * A few small values kept across launches: SharedPreferences on Android, NSUserDefaults on iOS.
 * Read synchronously, so the first frame already has the right theme (DataStore is asynchronous,
 * and Room would need its first migration for one value).
 */
interface SettingsStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

/**
 * The person's settings: the appearance, whether catching a card plays its type's effect, and whether
 * usage stats are shared.
 */
class SettingsRepository(private val store: SettingsStore) {
    private val _appearance = MutableStateFlow(
        store.getString(APPEARANCE)?.let { saved -> Appearance.entries.firstOrNull { it.name == saved } } ?: Appearance.System,
    )
    val appearance: StateFlow<Appearance> = _appearance.asStateFlow()

    fun setAppearance(value: Appearance) {
        store.putString(APPEARANCE, value.name)
        _appearance.value = value
    }

    // On unless it was switched off: only a saved "false" turns it off.
    private val _catchEffects = MutableStateFlow(store.getString(CATCH_EFFECTS) != false.toString())

    /** Whether ticking a card plays the effect for its type. On by default. */
    val catchEffects: StateFlow<Boolean> = _catchEffects.asStateFlow()

    fun setCatchEffects(on: Boolean) {
        store.putString(CATCH_EFFECTS, on.toString())
        _catchEffects.value = on
    }

    private val _shareUsage = MutableStateFlow(store.getString(SHARE_USAGE) != false.toString())

    /** Whether usage stats go to PostHog. On by default (Kevin, 2026-12-11); only a saved "false" turns it off. */
    val shareUsage: StateFlow<Boolean> = _shareUsage.asStateFlow()

    fun setShareUsage(on: Boolean) {
        store.putString(SHARE_USAGE, on.toString())
        _shareUsage.value = on
    }

    private val _setLanguage = MutableStateFlow(store.getString(SET_LANGUAGE)?.let(CardLanguage::of) ?: CardLanguage.English)

    /** The language the set picker lists, kept for the next visit: someone who collects French sets keeps to them. */
    val setLanguage: StateFlow<CardLanguage> = _setLanguage.asStateFlow()

    fun setSetLanguage(language: CardLanguage) {
        store.putString(SET_LANGUAGE, language.code)
        _setLanguage.value = language
    }

    /**
     * Android: the usage stats have the model's download as asked for, and not as delivered yet. Kept across launches,
     * because Google Play often finishes it while the app is closed. Not a setting: only the usage stats read it.
     */
    var modelDownloadPending: Boolean
        get() = store.getString(MODEL_DOWNLOAD_PENDING) == true.toString()
        set(pending) = store.putString(MODEL_DOWNLOAD_PENDING, pending.toString())

    // Each challenge's, read once and then kept here: the store has no change listener.
    private val bulkCards = MutableStateFlow<Map<Long, BulkCard>>(emptyMap())

    /**
     * Where [challengeId]'s bulk tick card stands. In the settings store, not pokecollect.db: no migration, and if
     * it's ever lost the card just shows again. Challenge IDs are never reused (challenges are never deleted).
     */
    fun bulkCard(challengeId: Long): Flow<BulkCard> =
        bulkCards.map { it[challengeId] ?: readBulkCard(challengeId) }.distinctUntilChanged()

    /** [bulkCard] now. */
    fun bulkCardNow(challengeId: Long): BulkCard = bulkCards.value[challengeId] ?: readBulkCard(challengeId)

    fun setBulkCard(challengeId: Long, state: BulkCard) {
        store.putString(bulkCardKey(challengeId), state.name)
        bulkCards.update { it + (challengeId to state) }
    }

    private fun readBulkCard(challengeId: Long): BulkCard =
        store.getString(bulkCardKey(challengeId))?.let { saved -> BulkCard.entries.firstOrNull { it.name == saved } } ?: BulkCard.New

    private companion object {
        const val APPEARANCE = "appearance"
        const val CATCH_EFFECTS = "catch_effects"
        const val SHARE_USAGE = "share_usage"
        const val SET_LANGUAGE = "set_language"
        const val MODEL_DOWNLOAD_PENDING = "model_download_pending"

        fun bulkCardKey(challengeId: Long) = "bulk_card_$challengeId"
    }
}
