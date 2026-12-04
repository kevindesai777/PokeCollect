package com.pixel.pokecollect.di

import com.pixel.pokecollect.catalogue.buildCatalogueDatabase
import com.pixel.pokecollect.catalogue.catalogueDatabaseBuilder
import com.pixel.pokecollect.data.buildDatabase
import com.pixel.pokecollect.images.CardImages
import com.pixel.pokecollect.images.cardImageCacheDirectory
import com.pixel.pokecollect.data.databaseBuilder
import com.pixel.pokecollect.model.AiPackModelDelivery
import com.pixel.pokecollect.model.LiteRtLmModel
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.model.ModelDelivery
import com.pixel.pokecollect.settings.SettingsStore
import com.pixel.pokecollect.settings.SharedPreferencesSettingsStore
import com.pixel.pokecollect.voice.AndroidSpeechToText
import com.pixel.pokecollect.voice.SpeechToText
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single { buildDatabase(databaseBuilder(androidContext())) }
    single { buildCatalogueDatabase(catalogueDatabaseBuilder(androidContext())) }
    // The app passes its build's switch as the "cardImages" property (off in the benchmark build).
    single { CardImages.build(getProperty("cardImages", true), androidContext(), cardImageCacheDirectory(androidContext())) }
    single { AiPackModelDelivery(androidContext()) }
    single<ModelDelivery> { get<AiPackModelDelivery>() }
    single<LocalModel> { LiteRtLmModel(androidContext(), modelFile = get<AiPackModelDelivery>()::modelFile) }
    single<SpeechToText> { AndroidSpeechToText(androidContext()) }
    single<SettingsStore> { SharedPreferencesSettingsStore(androidContext()) }
}
