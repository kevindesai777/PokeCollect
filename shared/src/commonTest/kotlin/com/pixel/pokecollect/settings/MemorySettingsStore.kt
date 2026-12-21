package com.pixel.pokecollect.settings

/** A settings store in memory, for tests that need a [SettingsRepository]. */
class MemorySettingsStore(val values: MutableMap<String, String> = mutableMapOf()) : SettingsStore {
    override fun getString(key: String): String? = values[key]

    override fun putString(key: String, value: String) {
        values[key] = value
    }
}
