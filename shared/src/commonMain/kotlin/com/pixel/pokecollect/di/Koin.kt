package com.pixel.pokecollect.di

import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.BulkTickSource
import com.pixel.pokecollect.catalogue.CatalogueDatabase
import com.pixel.pokecollect.catalogue.CatalogueLoader
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.data.AppDatabase
import com.pixel.pokecollect.data.ChallengeRepository
import com.pixel.pokecollect.data.CollectionRepository
import com.pixel.pokecollect.query.QueryPlanner
import com.pixel.pokecollect.settings.SettingsRepository
import com.pixel.pokecollect.ui.AskViewModel
import com.pixel.pokecollect.ui.BulkTickViewModel
import com.pixel.pokecollect.ui.CollectionViewModel
import com.pixel.pokecollect.ui.SettingsViewModel
import com.pixel.pokecollect.ui.StartViewModel
import com.pixel.pokecollect.ui.HomeViewModel
import com.pixel.pokecollect.ui.TrackViewModel
import com.pixel.pokecollect.ui.ChallengeSubject
import com.pixel.pokecollect.ui.IllustratorPickerViewModel
import com.pixel.pokecollect.ui.LevelViewModel
import com.pixel.pokecollect.ui.SetPreviewViewModel
import com.pixel.pokecollect.ui.SetViewModel
import org.koin.core.module.dsl.viewModel
import com.pixel.pokecollect.voice.CardResolver
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

/**
 * Provides the [AppDatabase], the [com.pixel.pokecollect.catalogue.CatalogueDatabase], the
 * [com.pixel.pokecollect.model.LocalModel], its
 * [com.pixel.pokecollect.model.ModelDelivery], the [com.pixel.pokecollect.voice.SpeechToText] and
 * the [com.pixel.pokecollect.settings.SettingsStore] and the [com.pixel.pokecollect.analytics.Analytics]:
 * the things only a platform can build.
 */
expect val platformModule: Module

val dataModule = module {
    single { get<AppDatabase>().pokemonDao() }
    single { get<AppDatabase>().challengeDao() }
    single { get<CatalogueDatabase>().catalogueDao() }
    singleOf(::CollectionRepository)
    // explicit: singleOf can't use the constructors' default arguments
    single { CatalogueLoader(get()) }
    single { CatalogueRepository(get(), get()) }
    single { ChallengeRepository(get(), get()) }
    single { QueryPlanner(get()) } // explicit: singleOf can't use the constructor's default argument
    singleOf(::CardResolver)
    singleOf(::SettingsRepository)
}

val viewModelModule = module {
    viewModelOf(::StartViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::TrackViewModel)
    viewModelOf(::IllustratorPickerViewModel)
    viewModel { (subject: ChallengeSubject) -> LevelViewModel(subject, get(), get(), get()) }
    viewModel { (subject: ChallengeSubject) -> SetPreviewViewModel(subject, get(), get()) }
    viewModel { (challengeId: Long) -> SetViewModel(challengeId, get(), get(), get(), get()) }
    viewModel { (challengeId: Long, source: BulkTickSource) -> BulkTickViewModel(challengeId, source, get(), get(), get(), get()) }
    viewModelOf(::CollectionViewModel)
    viewModelOf(::AskViewModel)
    viewModelOf(::SettingsViewModel)
}

/** Call once at process start: from the Application on Android, from the SwiftUI App on iOS. */
fun initKoin(config: KoinAppDeclaration = {}) {
    val koin = startKoin {
        config()
        modules(platformModule, dataModule, viewModelModule)
    }.koin
    // Analytics start with the process, so the SDK sees the app open.
    koin.get<Analytics>()
    // The card catalogue loads in the background from the start; the Dex Challenge doesn't wait for it.
    koin.get<CatalogueRepository>().loadInBackground()
}
