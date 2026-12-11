package com.pixel.pokecollect.ui

import androidx.lifecycle.ViewModel
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.AnalyticsEvent
import com.pixel.pokecollect.analytics.Setting
import com.pixel.pokecollect.settings.Appearance
import com.pixel.pokecollect.settings.SettingsRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * App-wide settings: the theme for every screen, whether catching a card plays its effect, and the
 * controls on the About screen. No Loading state: settings are read synchronously, so the first
 * frame already has them.
 */
class SettingsViewModel(private val settings: SettingsRepository, private val analytics: Analytics) : ViewModel() {
    val appearance: StateFlow<Appearance> = settings.appearance

    fun setAppearance(value: Appearance) {
        settings.setAppearance(value)
        analytics.track(AnalyticsEvent.SettingChanged(Setting.Theme, value.name.lowercase()))
    }

    val catchEffects: StateFlow<Boolean> = settings.catchEffects

    fun setCatchEffects(on: Boolean) {
        settings.setCatchEffects(on)
        analytics.track(AnalyticsEvent.SettingChanged(Setting.CatchEffects, on.toString()))
    }

    val shareUsage: StateFlow<Boolean> = settings.shareUsage

    /** Switching off sends nothing about it: no "opted out" event. */
    fun setShareUsage(on: Boolean) {
        settings.setShareUsage(on)
        analytics.setSharing(on)
    }
}
