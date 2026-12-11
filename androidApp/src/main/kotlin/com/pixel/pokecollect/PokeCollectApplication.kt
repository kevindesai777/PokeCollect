package com.pixel.pokecollect

import android.app.Application
import com.pixel.pokecollect.analytics.startAnalytics
import com.pixel.pokecollect.di.initKoin
import org.koin.android.ext.koin.androidContext

class PokeCollectApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startAnalytics(this, BuildConfig.POSTHOG_TOKEN, BuildConfig.POSTHOG_HOST, debug = BuildConfig.DEBUG)
        initKoin {
            androidContext(this@PokeCollectApplication)
            properties(mapOf("cardImages" to BuildConfig.CARD_IMAGES))
        }
    }
}
