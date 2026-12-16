package com.pixel.pokecollect.di

import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.PostHogAnalytics
import com.pixel.pokecollect.catalogue.buildCatalogueDatabase
import com.pixel.pokecollect.catalogue.catalogueDatabaseBuilder
import coil3.PlatformContext
import com.pixel.pokecollect.data.buildDatabase
import com.pixel.pokecollect.images.CardImages
import com.pixel.pokecollect.images.cardImageCacheDirectory
import com.pixel.pokecollect.images.cardImagesEnabled
import com.pixel.pokecollect.data.databaseBuilder
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.model.ModelDelivery
import com.pixel.pokecollect.model.NativeLanguageModel
import com.pixel.pokecollect.model.NothingToDeliver
import com.pixel.pokecollect.model.SwiftLocalModel
import com.pixel.pokecollect.settings.SettingsRepository
import com.pixel.pokecollect.settings.SettingsStore
import com.pixel.pokecollect.settings.UserDefaultsSettingsStore
import com.pixel.pokecollect.voice.NativeSpeechRecognizer
import com.pixel.pokecollect.voice.SpeechToText
import com.pixel.pokecollect.voice.SwiftSpeechToText
import com.posthog.kmp.PostHogContext
import org.koin.core.module.Module
import platform.Foundation.NSBundle
import org.koin.dsl.module

actual val platformModule: Module = module {
    single { buildDatabase(databaseBuilder()) }
    single { buildCatalogueDatabase(catalogueDatabaseBuilder()) }
    single { CardImages.build(cardImagesEnabled(), PlatformContext.INSTANCE, cardImageCacheDirectory(), get()) }
    single<ModelDelivery> { NothingToDeliver }
    single<SettingsStore> { UserDefaultsSettingsStore() }
    // PostHogToken and PostHogHost come from Info.plist (Config.xcconfig; the key is in the gitignored
    // Analytics.xcconfig, Release only). No key sends nothing.
    single<Analytics> {
        PostHogAnalytics.start(
            token = infoString("PostHogToken"),
            host = infoString("PostHogHost"),
            context = PostHogContext(),
            sharing = get<SettingsRepository>().shareUsage.value,
        )
    }
}

private fun infoString(key: String): String = NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String ?: ""

/**
 * Swift entry point: `KoinIosKt.doInitKoinForIos(model: FoundationModelsBridge(), speech: SpeechRecognizerBridge())`.
 * The class name comes from this file name; default arguments do not cross into Swift. The model and
 * the recognizer are passed in because Swift drives Foundation Models and the Speech framework.
 */
fun initKoinForIos(model: NativeLanguageModel, speech: NativeSpeechRecognizer) = initKoin {
    modules(
        module {
            single<LocalModel> { SwiftLocalModel(model) }
            single<SpeechToText> { SwiftSpeechToText(speech) }
        },
    )
}
