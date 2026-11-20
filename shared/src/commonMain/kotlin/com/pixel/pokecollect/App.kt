package com.pixel.pokecollect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pixel.pokecollect.ui.AboutScreen
import com.pixel.pokecollect.ui.AskScreen
import com.pixel.pokecollect.ui.AskViewModel
import com.pixel.pokecollect.ui.CollectionScreen
import com.pixel.pokecollect.ui.CollectionViewModel
import com.pixel.pokecollect.ui.SettingsViewModel
import com.pixel.pokecollect.designsystem.catcheffects.LocalCatchEffects
import com.pixel.pokecollect.designsystem.catcheffects.catchEffectsSupported
import com.pixel.pokecollect.designsystem.catcheffects.rememberSystemReducedMotion
import com.pixel.pokecollect.designsystem.theme.PokeCollectTheme
import com.pixel.pokecollect.ui.theme.SystemAppearance
import com.pixel.pokecollect.ui.theme.isDark
import org.koin.compose.viewmodel.koinViewModel

private enum class Screen { Collection, Ask, About }

@OptIn(ExperimentalComposeUiApi::class) // BackHandler
@Composable
fun App() {
    // Three screens; a navigation library would be more ceremony than it saves here.
    var screen by rememberSaveable { mutableStateOf(Screen.Collection) }
    // What was typed in the Collection screen's search bar when Ask was tapped.
    var askDraft by rememberSaveable { mutableStateOf("") }
    // The mic button opens Ask already listening; the search bar's Ask button opens it ready to type.
    var listenOnOpen by rememberSaveable { mutableStateOf(false) }

    val settings = koinViewModel<SettingsViewModel>()
    val appearance by settings.appearance.collectAsStateWithLifecycle()
    val dark = appearance.isDark()
    SystemAppearance(appearance, dark)
    val catchEffects by settings.catchEffects.collectAsStateWithLifecycle()
    val reducedMotion = rememberSystemReducedMotion()
    val playCatchEffects = catchEffectsSupported && catchEffects && !reducedMotion

    PokeCollectTheme(dark = dark) {
        CompositionLocalProvider(LocalCatchEffects provides playCatchEffects) {
            when (screen) {
                Screen.Collection -> {
                    val viewModel = koinViewModel<CollectionViewModel>()
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    CollectionScreen(
                        state = state,
                        query = viewModel.query,
                        onQueryChange = viewModel::search,
                        onSelectGeneration = viewModel::selectGeneration,
                        onShow = viewModel::show,
                        onOrderChange = viewModel::setOrder,
                        onCaughtChange = viewModel::setCaught,
                        onAsk = { text ->
                            askDraft = text.trim()
                            viewModel.search("") // the text moves to the Ask screen
                            screen = Screen.Ask
                        },
                        onVoice = {
                            askDraft = ""
                            listenOnOpen = true
                            screen = Screen.Ask
                        },
                        onAbout = { screen = Screen.About },
                    )
                }
                Screen.About -> {
                    BackHandler { screen = Screen.Collection }
                    AboutScreen(
                        appearance = appearance,
                        onAppearanceChange = settings::setAppearance,
                        catchEffects = catchEffects,
                        onCatchEffectsChange = settings::setCatchEffects,
                        onBack = { screen = Screen.Collection },
                    )
                }
                Screen.Ask -> {
                    val viewModel = koinViewModel<AskViewModel>()
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    BackHandler { screen = Screen.Collection }
                    DisposableEffect(Unit) { onDispose { viewModel.leave() } }
                    AskScreen(
                        state = state,
                        initialQuestion = askDraft,
                        listenOnOpen = listenOnOpen,
                        onListenOnOpenHandled = { listenOnOpen = false },
                        onAsk = viewModel::ask,
                        onStartListening = viewModel::startListening,
                        onStopListening = viewModel::stopListening,
                        onMicrophoneDenied = viewModel::microphoneDenied,
                        onToggleCard = viewModel::toggleCard,
                        onChooseCard = viewModel::chooseCard,
                        onMarkCaught = viewModel::markCaught,
                        onCaughtChange = viewModel::setCaught,
                        onRetryDownload = viewModel::retryDownload,
                        onBack = { screen = Screen.Collection },
                    )
                }
            }
        }
    }
}
