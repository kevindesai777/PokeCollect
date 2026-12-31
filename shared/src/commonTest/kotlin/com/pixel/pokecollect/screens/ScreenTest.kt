package com.pixel.pokecollect.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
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
import com.pixel.pokecollect.catalogue.CatalogueSource
import com.pixel.pokecollect.di.dataModule
import com.pixel.pokecollect.di.viewModelModule
import com.pixel.pokecollect.images.CardImages
import com.pixel.pokecollect.model.LocalModel
import com.pixel.pokecollect.model.ModelDelivery
import com.pixel.pokecollect.model.NothingToDeliver
import com.pixel.pokecollect.query.QueryPlanner
import com.pixel.pokecollect.query.RulesOnlyModel
import com.pixel.pokecollect.settings.Appearance
import com.pixel.pokecollect.settings.MemorySettingsStore
import com.pixel.pokecollect.settings.SettingsRepository
import com.pixel.pokecollect.settings.SettingsStore
import com.pixel.pokecollect.ui.LocalSpritesShown
import com.pixel.pokecollect.ui.theme.LocalSetsSystemAppearance
import com.pixel.pokecollect.voice.SpeechToText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/**
 * The real app on in-memory databases, for the screens' tests (docs/research/testing/strategy.md, E1). Koin gets the
 * app's own data and ViewModel modules, plus what a platform would provide: the test's databases, settings in memory,
 * [RecordingAnalytics], the rules-only model, a silent recognizer, no card images and no sprites. The catalogue is
 * [catalogue] (the test fixture unless a test says otherwise).
 *
 * Runs on the JVM, in the iOS simulator and on the phone ([openTestDatabases]); never on the Android host, which
 * can't open Room (shared/build.gradle.kts leaves the screens package out there).
 *
 * Room answers on its own threads, so wait for what a screen shows (`waitForText`), never a fixed time. Each wait moves
 * the test's clock on a frame at a time, faster than real time (about 9×, measured 2026-12-21): a timer on screen, like
 * the Undo's 5 s, runs out sooner than it would for a person while a test waits for the database.
 */
@OptIn(ExperimentalTestApi::class)
abstract class ScreenTest {

    protected val analytics = RecordingAnalytics()
    protected val settingsStore = MemorySettingsStore()

    /** Where the catalogue comes from: the committed test fixture (no private data, no network). */
    protected open val catalogue: CatalogueSource = FixtureCatalogue

    /** Where the model comes from: already there, unless a test is about its download. */
    protected open val delivery: ModelDelivery = NothingToDeliver

    /** What hears the person: nothing, unless a test is about talking. */
    protected open val speech: SpeechToText = SilentSpeech

    /** Off, as in the benchmark build, unless a test is about them: the placeholder shows, nothing is fetched. */
    protected open fun cardImages(): CardImages =
        CardImages(enabled = false, fetch = null, inMemory = { null }, isOnline = { true }, analytics = analytics, now = { 0L })

    private var appShown by mutableStateOf(true)
    private var owner = TestOwner()

    /** The screens are made again from what they saved, as when the phone turns. The ViewModels stay. */
    protected fun ComposeUiTest.turnThePhone() = showAgain()

    /** Android ended the app while it was away, and it's opened again: only what the screens saved is left. */
    protected fun ComposeUiTest.endTheApp() = showAgain { owner.viewModelStore.clear() }

    private fun ComposeUiTest.showAgain(meanwhile: () -> Unit = {}) {
        leaveTheApp()
        appShown = false
        waitForIdle()
        runOnUiThread(meanwhile)
        appShown = true
        comeBack()
    }

    /** Home, or another app: the screens stay, but nobody sees them. */
    protected fun ComposeUiTest.leaveTheApp() {
        runOnUiThread { owner.moveTo(Lifecycle.State.CREATED) }
        waitForIdle()
    }

    protected fun ComposeUiTest.comeBack() {
        runOnUiThread { owner.moveTo(Lifecycle.State.RESUMED) }
        waitForIdle()
    }

    /**
     * Starts Koin, runs [given] (set up the data through the app's own repositories), shows [App] on [screen] in
     * [appearance], then runs [test]. Everything is closed afterwards, whatever happens.
     */
    protected fun runAppTest(
        timeout: Duration = 60.seconds,
        screen: TestScreen = Phone,
        appearance: Appearance = Appearance.Light,
        given: suspend Koin.() -> Unit = {},
        test: suspend ComposeUiTest.(Koin) -> Unit,
    ) {
        // A fresh install every run, even a second one in the same test: nothing saved but the appearance, chosen in
        // About as a person would (the test window has no system theme to follow).
        settingsStore.values.clear()
        analytics.clear()
        SettingsRepository(settingsStore).setAppearance(appearance)
        val (appDb, catalogueDb) = openTestDatabases()
        val koin = startKoin {
            allowOverride(true)
            modules(
                module {
                    single { appDb }
                    single { catalogueDb }
                    single<SettingsStore> { settingsStore }
                    single<Analytics> { analytics }
                    single<ModelDelivery> { delivery }
                    single<LocalModel> { RulesOnlyModel() }
                    single<SpeechToText> { speech }
                    single { cardImages() }
                },
                dataModule,
                // After dataModule: the loader reads the test's catalogue, not the app's bundled one, and the model's
                // time on the Ask screen always reads 0 ms (a picture of it is checked pixel for pixel).
                module {
                    single { CatalogueLoader(get(), catalogue) }
                    single { QueryPlanner(get(), clock = TestTimeSource()) }
                },
                viewModelModule,
            )
        }.koin
        val owner = TestOwner().also { owner = it }
        appShown = true
        try {
            runPhoneComposeUiTest(screen, timeout) {
                koin.given()
                analytics.clear() // what the setup reported isn't what the test checks
                setContent {
                    val saved = rememberSaveableStateHolder()
                    Hosted(owner, screen) { if (appShown) saved.SaveableStateProvider("app") { App() } }
                }
                test(koin)
            }
        } finally {
            owner.close()
            stopKoin()
            // The databases stay open, in memory, until they're collected: the screens' ViewModels are only cancelled,
            // and closing a database while one of their queries still runs could crash native SQLite (iOS).
        }
    }
}

/**
 * What an Activity or a UIViewController gives the app: a ViewModel store and a resumed lifecycle. Provided on every
 * platform, so each test starts with a fresh store. No sprites: they're artwork and never in a test image. No system
 * appearance: there's no window to set.
 */
@Composable
private fun Hosted(owner: TestOwner, screen: TestScreen, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalViewModelStoreOwner provides owner,
        LocalLifecycleOwner provides owner,
        LocalSpritesShown provides false,
        LocalSetsSystemAppearance provides false,
    ) {
        // The same screen on every platform: on the phone, a box of that size inside its own screen.
        Box(Modifier.requiredSize(screen.width, screen.height)) { content() }
    }
}

private class TestOwner : ViewModelStoreOwner, LifecycleOwner {
    override val viewModelStore = ViewModelStore()
    private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    override val lifecycle: Lifecycle get() = registry

    fun moveTo(state: Lifecycle.State) {
        registry.currentState = state
    }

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
