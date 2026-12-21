package com.pixel.pokecollect.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.pixel.pokecollect.App
import com.pixel.pokecollect.analytics.Analytics
import com.pixel.pokecollect.analytics.RecordingAnalytics
import com.pixel.pokecollect.catalogue.CatalogueLoader
import com.pixel.pokecollect.catalogue.CatalogueRepository
import com.pixel.pokecollect.catalogue.CatalogueSource
import com.pixel.pokecollect.di.dataModule
import com.pixel.pokecollect.di.viewModelModule
import com.pixel.pokecollect.images.CardImages
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.model.ModelDelivery
import com.pixel.pokecollect.model.NothingToDeliver
import com.pixel.pokecollect.query.RulesOnlyModel
import com.pixel.pokecollect.settings.MemorySettingsStore
import com.pixel.pokecollect.settings.SettingsStore
import com.pixel.pokecollect.ui.LocalSpritesShown
import com.pixel.pokecollect.ui.theme.LocalSetsSystemAppearance
import com.pixel.pokecollect.voice.SpeechToText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The real app on in-memory databases, for the screens' tests (docs/research/testing/strategy.md, E1). Koin gets the
 * app's own data and ViewModel modules, plus what a platform would provide: the test's databases, settings in memory,
 * [RecordingAnalytics], the rules-only model, a silent recognizer, no card images and no sprites. The catalogue is
 * [catalogue] (the test fixture unless a test says otherwise).
 *
 * Runs on the JVM, in the iOS simulator and on the phone ([openTestDatabases]); never on the Android host, which
 * can't open Room (shared/build.gradle.kts leaves the screens package out there).
 */
@OptIn(ExperimentalTestApi::class)
abstract class ScreenTest {

    protected val analytics = RecordingAnalytics()
    protected val settingsStore = MemorySettingsStore()

    /** Where the catalogue comes from: the committed test fixture (no private data, no network). */
    protected open val catalogue: CatalogueSource = FixtureCatalogue

    /**
     * Starts Koin, runs [given] (set up the data through the app's own repositories), shows [App], then runs [test].
     * Everything is closed afterwards, whatever happens.
     */
    protected fun runAppTest(
        timeout: Duration = 60.seconds,
        given: suspend Koin.() -> Unit = {},
        test: suspend ComposeUiTest.(Koin) -> Unit,
    ) {
        val (appDb, catalogueDb) = openTestDatabases()
        val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val koin = startKoin {
            allowOverride(true)
            modules(
                module {
                    single { appDb }
                    single { catalogueDb }
                    single<SettingsStore> { settingsStore }
                    single<Analytics> { analytics }
                    single<ModelDelivery> { NothingToDeliver }
                    single<LocalModel> { RulesOnlyModel() }
                    single<SpeechToText> { SilentSpeech }
                    // Off, as in the benchmark build: the placeholder shows, nothing is fetched.
                    single { CardImages(enabled = false, fetch = null, inMemory = { null }, isOnline = { true }, analytics = get(), now = { 0L }) }
                },
                dataModule,
                // After dataModule: the loader reads the test's catalogue, not the app's bundled one, in a scope the
                // test stops before it closes the databases.
                module {
                    single { CatalogueLoader(get(), catalogue) }
                    single { CatalogueRepository(get(), get(), background) }
                },
                viewModelModule,
            )
        }.koin
        val owner = TestOwner()
        try {
            runPhoneComposeUiTest(timeout) {
                koin.given()
                analytics.clear() // what the setup reported isn't what the test checks
                setContent { Hosted(owner) { App() } }
                test(koin)
            }
        } finally {
            owner.close()
            runBlocking { background.coroutineContext.job.cancelAndJoin() }
            stopKoin()
            appDb.close()
            catalogueDb.close()
        }
    }
}

/**
 * What an Activity or a UIViewController gives the app: a ViewModel store and a resumed lifecycle. Provided on every
 * platform, so each test starts with a fresh store. No sprites: they're artwork and never in a test image. No system
 * appearance: there's no window to set.
 */
@Composable
private fun Hosted(owner: TestOwner, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalViewModelStoreOwner provides owner,
        LocalLifecycleOwner provides owner,
        LocalSpritesShown provides false,
        LocalSetsSystemAppearance provides false,
    ) {
        // A phone's screen on every platform: on the phone, a 16e-sized box inside its own screen.
        Box(Modifier.requiredSize(PhoneWidth, PhoneHeight)) { content() }
    }
}

private class TestOwner : ViewModelStoreOwner, LifecycleOwner {
    override val viewModelStore = ViewModelStore()
    private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    override val lifecycle: Lifecycle get() = registry

    fun close() {
        registry.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
    }
}

/** A recognizer that never hears anything: the screens' tests type. */
private object SilentSpeech : SpeechToText {
    override val displayName = "silent"

    override fun listen(phrases: List<String>): Flow<String> = emptyFlow()

    override fun stop() {}
}
