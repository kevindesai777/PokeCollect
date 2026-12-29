package com.pixel.pokecollect

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Transition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.designsystem.catcheffects.LocalCatchEffects
import com.pixel.pokecollect.designsystem.catcheffects.catchEffectsSupported
import com.pixel.pokecollect.designsystem.catcheffects.rememberSystemReducedMotion
import com.pixel.pokecollect.designsystem.motion.PokeMotion
import com.pixel.pokecollect.designsystem.motion.SharedTransitions
import com.pixel.pokecollect.designsystem.motion.ScreenChange
import com.pixel.pokecollect.designsystem.motion.ScreenTransition
import com.pixel.pokecollect.designsystem.theme.PokeCollectTheme
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.images.CardImages
import com.pixel.pokecollect.images.LocalCardImages
import com.pixel.pokecollect.ui.About
import com.pixel.pokecollect.ui.AboutScreen
import com.pixel.pokecollect.ui.Ask
import com.pixel.pokecollect.ui.AskScreen
import com.pixel.pokecollect.ui.AskViewModel
import com.pixel.pokecollect.ui.ChallengePreview
import com.pixel.pokecollect.ui.ChallengeSubject
import com.pixel.pokecollect.ui.ChooseIllustratorLevel
import com.pixel.pokecollect.ui.ChooseLevel
import com.pixel.pokecollect.ui.IllustratorPickerViewModel
import com.pixel.pokecollect.ui.PickIllustrator
import com.pixel.pokecollect.ui.PickIllustratorScreen
import com.pixel.pokecollect.ui.PreviewIllustrator
import com.pixel.pokecollect.ui.CollectionScreen
import com.pixel.pokecollect.ui.CollectionViewModel
import com.pixel.pokecollect.ui.DexChallenge
import com.pixel.pokecollect.ui.EraSets
import com.pixel.pokecollect.ui.EraSetsScreen
import com.pixel.pokecollect.ui.Home
import com.pixel.pokecollect.ui.HomeScreen
import com.pixel.pokecollect.ui.HomeViewModel
import com.pixel.pokecollect.ui.LevelScreen
import com.pixel.pokecollect.ui.LevelViewModel
import com.pixel.pokecollect.ui.PickSet
import com.pixel.pokecollect.ui.PickSetScreen
import com.pixel.pokecollect.ui.RootActions
import com.pixel.pokecollect.ui.Route
import com.pixel.pokecollect.ui.RouteSaving
import com.pixel.pokecollect.ui.PreviewSet
import com.pixel.pokecollect.ui.SetChallenge
import com.pixel.pokecollect.ui.BulkTick
import com.pixel.pokecollect.ui.BulkTickScreen
import com.pixel.pokecollect.ui.BulkTickViewModel
import com.pixel.pokecollect.analytics.BulkTickSource
import com.pixel.pokecollect.ui.SetRow
import com.pixel.pokecollect.ui.SetPreviewScreen
import com.pixel.pokecollect.ui.SetPreviewViewModel
import com.pixel.pokecollect.ui.SetScreen
import com.pixel.pokecollect.ui.SetViewModel
import com.pixel.pokecollect.ui.SettingsViewModel
import com.pixel.pokecollect.ui.StartViewModel
import com.pixel.pokecollect.ui.Track
import com.pixel.pokecollect.ui.TrackScreen
import com.pixel.pokecollect.ui.TrackUiState
import com.pixel.pokecollect.ui.TrackViewModel
import com.pixel.pokecollect.ui.theme.LocalSetsSystemAppearance
import com.pixel.pokecollect.ui.theme.SystemAppearance
import com.pixel.pokecollect.ui.theme.isDark
import com.pixel.pokecollect.data.ChallengeKind
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import com.pixel.pokecollect.designsystem.components.PokeCollectSnackbar
import com.pixel.pokecollect.ui.startRoutes
import com.pixel.pokecollect.ui.SetUiState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import com.pixel.pokecollect.ui.undoAboveMic
import com.pixel.pokecollect.ui.removedMessage
import com.pixel.pokecollect.ui.stackOnceDexStarted

@Composable
fun App() {
    val settings = koinViewModel<SettingsViewModel>()
    val appearance by settings.appearance.collectAsStateWithLifecycle()
    val dark = appearance.isDark()
    if (LocalSetsSystemAppearance.current) SystemAppearance(appearance, dark)
    val catchEffects by settings.catchEffects.collectAsStateWithLifecycle()
    val reducedMotion = rememberSystemReducedMotion()
    val playCatchEffects = catchEffectsSupported && catchEffects && !reducedMotion

    PokeCollectTheme(dark = dark) {
        CompositionLocalProvider(
            LocalCatchEffects provides playCatchEffects,
            LocalCardImages provides koinInject<CardImages>(),
        ) {
            val starter = koinViewModel<StartViewModel>()
            val start by starter.start.collectAsStateWithLifecycle()
            // Where the app opens depends on what's tracked: a database read of a few rows.
            val routes = start
            if (routes == null) {
                Box(Modifier.fillMaxSize().background(PokeColors.Background))
            } else {
                // Things on one screen travel into the next (docs/research/shared-transitions/plan.md);
                // not while the phone asks for less motion. The page colour behind the screens: mid-fade
                // neither is opaque, and iOS's window showed through black in dark mode (2026-12-05).
                SharedTransitions(enabled = !reducedMotion, Modifier.fillMaxSize().background(PokeColors.Background)) {
                    Navigation(routes, starter, reducedMotion)
                }
            }
        }
    }
}

/**
 * The back stack (Navigation 3): home → picker → era → level → set, with the Dex Challenge, Ask and
 * About as before. Each entry gets its own ViewModel store, so a set's ViewModel goes when it's left.
 * A screen whose card opens the next lifts it off and lands it there ([ScreenChange.Lift]); every other
 * screen slides over ([ScreenChange.Slide]); back goes the way it came ([PokeMotion]).
 */
@Composable
private fun Navigation(start: List<Route>, starter: StartViewModel, reducedMotion: Boolean) {
    val backStack = rememberNavBackStack(RouteSaving, *start.toTypedArray())
    val challenges by starter.challenges.collectAsStateWithLifecycle()
    val dexTracked = challenges.any { it.kind == ChallengeKind.Dex }
    // Ask keeps its ViewModel (and the model primed) for the whole visit, as before Navigation 3.
    val appViewModels = checkNotNull(LocalViewModelStoreOwner.current)
    val settings = koinViewModel<SettingsViewModel>()

    // What home's card showed of the challenge it opened, for that screen's first frame (ChallengePreview).
    val previews = remember { mutableMapOf<Route, ChallengePreview>() }

    // How each screen came in (back leaves the same way), and how the change on screen now moves.
    // Kept through a rotation: forgotten, back from a set opened from home slid instead of closing
    // into its card.
    val entrances = rememberSaveable(saver = EntrancesSaver) { mutableMapOf() }
    var move by remember { mutableStateOf(Move(ScreenChange.Slide, forward = true)) }
    fun moving(change: ScreenChange) = if (reducedMotion) ScreenChange.Fade else change

    /** How back from the top screen moves: the way it came in. */
    fun leavingTop() = moving((backStack.lastOrNull() as? Route)?.let { entrances[it] } ?: ScreenChange.Slide)

    // The screens whose change is still running (a back swipe's aside). Until it has settled nothing
    // navigates: a back during an opening ran the opening backwards, so home came back a second late
    // with its card already there (Kevin, 2026-12-09). An open or back that comes meanwhile waits for
    // it rather than being lost: much of a change is settling too little to see, and on the iPhone
    // every first tap went missing (Kevin, 2026-12-09). Only the latest one waits.
    val changing = remember { mutableStateMapOf<Any, Unit>() }
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }

    // A Dex Challenge opened for a look starts with its first card: from then on Back goes to home, which
    // now has it, not to the question or "Track something" it was opened from. Only what's under it changes.
    LaunchedEffect(dexTracked) {
        if (dexTracked) {
            stackOnceDexStarted(backStack.filterIsInstance<Route>())?.let { backStack.replaceWith(*it.toTypedArray()) }
        }
    }

    // The Undo after Remove from home: Material's host times it, queues it and hands it to screen
    // readers; PokeCollectSnackbar draws it.
    val snackbars = remember { SnackbarHostState() }
    // Whether the Dex Challenge shows its mic button, which the Undo sits above.
    var dexMicShown by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val accessibility = LocalAccessibilityManager.current

    val nav = object {
        /** [ScreenChange.Lift] when something on this screen travels into the next; else it slides over. */
        fun open(route: Route, change: ScreenChange = ScreenChange.Slide) {
            if (changing.isNotEmpty()) {
                waiting = { open(route, change) }
                return
            }
            // Already there: a double tap, or an open that waited.
            if (backStack.lastOrNull() == route) return
            entrances[route] = change
            move = Move(moving(change), forward = true)
            backStack.add(route)
        }

        /** Never the last screen: NavDisplay can't show an empty back stack. */
        fun back() {
            if (changing.isNotEmpty()) {
                waiting = { back() }
                return
            }
            if (backStack.size > 1) {
                move = Move(leavingTop(), forward = false)
                (backStack.removeLastOrNull() as? Route)?.let { entrances.remove(it) }
            }
        }
        fun isRoot(route: Route) = backStack.firstOrNull() == route
        // A set or an illustrator, and the Dex Challenge while it isn't tracked (Kevin, 2026-12-17): always the choices.
        fun track() = open(Track)

        /** A challenge just started: back goes to home from now on. */
        fun started(route: Route) {
            move = Move(moving(ScreenChange.Slide), forward = true)
            backStack.replaceWith(Home, route)
        }
        fun rootActions(route: Route) = if (isRoot(route)) RootActions(onTrack = ::track, onAbout = { open(About) }) else null

        /**
         * A challenge came off home (its progress stays): the back stack starts again from what's left,
         * by the launch rule (none → the first question, one → that one, more → home), with an Undo.
         */
        fun removeFromHome(challengeId: Long, title: String) {
            starter.removeFromHome(challengeId) { left ->
                move = Move(moving(ScreenChange.Slide), forward = false)
                backStack.replaceWith(*startRoutes(left).toTypedArray())
                scope.launch { offerUndo(removedMessage(title)) { putBack(challengeId) } }
            }
        }

        /**
         * [message] with Undo, for [UNDO_MILLIS] (longer when the phone's accessibility settings ask for
         * more time): after Remove from home, and after a bulk tick (Kevin, 2026-12-21). A new one replaces it.
         */
        suspend fun offerUndo(message: String, onUndo: () -> Unit) {
            snackbars.currentSnackbarData?.dismiss()
            val timeout = accessibility?.calculateRecommendedTimeoutMillis(
                UNDO_MILLIS,
                containsIcons = false,
                containsText = true,
                containsControls = true,
            ) ?: UNDO_MILLIS
            val result = withTimeoutOrNull(timeout) {
                snackbars.showSnackbar(message, "Undo", duration = SnackbarDuration.Indefinite)
            }
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }

        /** Undo: the challenge is back on home, and the back stack starts again, now counting it. */
        fun putBack(challengeId: Long) {
            starter.putBackOnHome(challengeId) { all ->
                move = Move(moving(ScreenChange.Slide), forward = false)
                backStack.replaceWith(*startRoutes(all).toTypedArray())
            }
        }
    }

    // What waited for a change to settle, done as soon as it has.
    LaunchedEffect(Unit) {
        snapshotFlow { changing.isEmpty() && waiting != null }.collect { settled ->
            if (settled) {
                val next = waiting
                waiting = null
                next?.invoke()
            }
        }
    }

    // Named, so the screen transitions can ask which entry the back stack's top is (see below).
    val entries = entryProvider<NavKey> {
        entry<Home> {
            val viewModel = koinViewModel<HomeViewModel>()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            DisposableEffect(viewModel) { onDispose { viewModel.left() } }
            HomeScreen(
                state = state,
                onOpen = { challenge ->
                    previews[challenge.route] = challenge.preview()
                    nav.open(challenge.route, ScreenChange.Lift)
                },
                onTrack = nav::track,
                onStartDex = { viewModel.openDexChallenge { started -> if (started) nav.started(DexChallenge) else nav.open(DexChallenge) } },
                onPickSet = { nav.open(PickSet) },
                onPickIllustrator = { nav.open(PickIllustrator) },
                onAbout = { nav.open(About) },
            )
        }
        entry<DexChallenge> { key ->
            val viewModel = koinViewModel<CollectionViewModel>()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            CollectionScreen(
                state = state,
                preview = previews[key],
                query = viewModel.query,
                onQueryChange = viewModel::search,
                onSelectGeneration = viewModel::selectGeneration,
                onShow = viewModel::show,
                onOrderChange = viewModel::setOrder,
                onCaughtChange = viewModel::setCaught,
                onAsk = { text ->
                    viewModel.search("") // the text moves to the Ask screen
                    nav.open(Ask(draft = text.trim()))
                },
                onVoice = { nav.open(Ask(listen = true)) },
                onHome = dexTracked,
                onRemoveFromHome = {
                    challenges.firstOrNull { it.kind == ChallengeKind.Dex }?.let { nav.removeFromHome(it.id, "Dex Challenge") }
                },
                onStartFresh = viewModel::startFresh,
                onBack = if (nav.isRoot(key)) null else nav::back,
                rootActions = nav.rootActions(key),
                onMicShownChange = { dexMicShown = it },
                onBackToTop = viewModel::backToTop,
            )
        }
        entry<Ask> { key ->
            val viewModel = koinViewModel<AskViewModel>(viewModelStoreOwner = appViewModels)
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            // The mic opens Ask listening once, not again after a rotation.
            var listenOnOpen by rememberSaveable { mutableStateOf(key.listen) }
            // A new question from the list, typed or about to be said, opens on a clean screen. Only once: after a
            // rotation, the answer on screen may be to this question.
            var startOver by rememberSaveable { mutableStateOf(key.draft.isNotEmpty() || key.listen) }
            // Until the ViewModel has read the collection again, its state is still the last question's.
            val lastState = remember { state.takeIf { startOver } }
            LaunchedEffect(Unit) {
                if (startOver) viewModel.startOver(key.draft)
                startOver = false
            }
            // Left when it's off the back stack, not when the screen goes: turning the phone makes it again, and what's
            // being said or answered goes on. At once, not after the slide: the next Ask can be open by then.
            val left = backStack.none { it is Ask }
            DisposableEffect(left) { onDispose { if (backStack.none { it is Ask }) viewModel.leave() } }
            DisposableEffect(Unit) { onDispose { viewModel.storeQuestionGone() } }
            LifecycleStartEffect(viewModel) {
                viewModel.seen()
                onStopOrDispose { viewModel.unseen() }
            }
            AskScreen(
                state = if (state === lastState) state.startedOver(key.draft) else state,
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
                onDownloadConfirmTapped = viewModel::downloadConfirmTapped,
                onDownloadConfirmed = viewModel::downloadConfirmed,
                onBack = nav::back,
            )
        }
        entry<About> {
            val appearance by settings.appearance.collectAsStateWithLifecycle()
            val catchEffects by settings.catchEffects.collectAsStateWithLifecycle()
            val shareUsage by settings.shareUsage.collectAsStateWithLifecycle()
            AboutScreen(
                appearance = appearance,
                onAppearanceChange = settings::setAppearance,
                catchEffects = catchEffects,
                onCatchEffectsChange = settings::setCatchEffects,
                shareUsage = shareUsage,
                onShareUsageChange = settings::setShareUsage,
                onBack = nav::back,
            )
        }
        entry<Track> {
            val viewModel = koinViewModel<TrackViewModel>()
            // The app's own list (StartViewModel), already read: the Dex Challenge choice is there from the first frame.
            TrackScreen(
                dexTracked = dexTracked,
                onBack = nav::back,
                onStartDex = { viewModel.openDexChallenge { started -> if (started) nav.started(DexChallenge) else nav.open(DexChallenge) } },
                onPickSet = { nav.open(PickSet) },
                onPickIllustrator = { nav.open(PickIllustrator) },
            )
        }
        entry<PickIllustrator> {
            val viewModel = koinViewModel<IllustratorPickerViewModel>()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            PickIllustratorScreen(
                state = state,
                query = viewModel.query,
                onQueryChange = viewModel::search,
                onOrderChange = viewModel::setOrder,
                onPick = { row -> nav.open(row.challengeId?.let { SetChallenge(it) } ?: ChooseIllustratorLevel(row.illustrator.id)) },
                onBack = nav::back,
            )
        }
        entry<ChooseIllustratorLevel> { key ->
            val viewModel = koinViewModel<LevelViewModel> { parametersOf(ChallengeSubject.OfIllustrator(key.illustratorId)) }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LevelScreen(
                state = state,
                onLevelChange = viewModel::setLevel,
                onSwitchChange = viewModel::setSwitch,
                onIncludesOpen = viewModel::includesOpened,
                onPreview = { nav.open(PreviewIllustrator(key.illustratorId)) },
                onConfirm = {
                    viewModel.confirm { challengeId, started ->
                        if (started) nav.started(SetChallenge(challengeId)) else nav.back()
                    }
                },
                onBack = nav::back,
            )
        }
        entry<PreviewIllustrator> { key ->
            val viewModel = koinViewModel<SetPreviewViewModel> { parametersOf(ChallengeSubject.OfIllustrator(key.illustratorId)) }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            SetPreviewScreen(
                state = state,
                query = viewModel.query,
                onQueryChange = viewModel::search,
                onOrderChange = viewModel::setOrder,
                onCardOpen = viewModel::cardOpened,
                onBackToTop = viewModel::backToTop,
                onBack = nav::back,
            )
        }
        entry<PickSet> {
            val viewModel = koinViewModel<TrackViewModel>()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            PickSetScreen(
                state = state,
                query = viewModel.query,
                onQueryChange = viewModel::search,
                onLanguageChange = viewModel::setLanguage,
                onOpenEra = { nav.open(EraSets(it)) },
                onPickSet = { nav.open(it.destination(state)) },
                onBack = nav::back,
            )
        }
        entry<EraSets> { key ->
            val viewModel = koinViewModel<TrackViewModel>()
            val state: TrackUiState by viewModel.uiState.collectAsStateWithLifecycle()
            EraSetsScreen(state, key.eraId, onPickSet = { nav.open(it.destination(state)) }, onBack = nav::back)
        }
        entry<ChooseLevel> { key ->
            val viewModel = koinViewModel<LevelViewModel> { parametersOf(ChallengeSubject.OfSet(key.setId, key.language)) }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LevelScreen(
                state = state,
                onLevelChange = viewModel::setLevel,
                onSwitchChange = viewModel::setSwitch,
                onIncludesOpen = viewModel::includesOpened,
                onPreview = { nav.open(PreviewSet(key.setId, key.language)) },
                onConfirm = {
                    viewModel.confirm { challengeId, started ->
                        if (started) nav.started(SetChallenge(challengeId)) else nav.back()
                    }
                },
                onBack = nav::back,
            )
        }
        entry<PreviewSet> { key ->
            val viewModel = koinViewModel<SetPreviewViewModel> { parametersOf(ChallengeSubject.OfSet(key.setId, key.language)) }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            SetPreviewScreen(
                state = state,
                query = viewModel.query,
                onQueryChange = viewModel::search,
                onOrderChange = viewModel::setOrder,
                onCardOpen = viewModel::cardOpened,
                onBackToTop = viewModel::backToTop,
                onBack = nav::back,
            )
        }
        entry<SetChallenge> { key ->
            val viewModel = koinViewModel<SetViewModel> { parametersOf(key.challengeId) }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            // To another screen (not the card page, which is part of this one): the note after a bulk tick goes.
            fun leaving(go: () -> Unit): () -> Unit = {
                viewModel.leftScreen()
                go()
            }
            SetScreen(
                challengeId = key.challengeId,
                state = state,
                preview = previews[key],
                query = viewModel.query,
                onQueryChange = viewModel::search,
                onShow = viewModel::show,
                onShowKind = viewModel::showKind,
                onOrderChange = viewModel::setOrder,
                onTick = viewModel::setTicked,
                onCardTick = viewModel::setCardTicked,
                onLayoutSwitch = viewModel::layoutSwitched,
                onCardOpen = viewModel::cardOpened,
                onBackToTop = viewModel::backToTop,
                onLevel = leaving {
                    (state as? SetUiState.Ready)?.let { ready ->
                        ready.setId?.let { nav.open(ChooseLevel(it, ready.language)) } ?: ready.illustratorId?.let { nav.open(ChooseIllustratorLevel(it)) }
                    }
                },
                onRemoveFromHome = { (state as? SetUiState.Ready)?.let { nav.removeFromHome(key.challengeId, it.title) } },
                onStartFresh = viewModel::startFresh,
                onBulkTick = { fromCard -> leaving { nav.open(BulkTick(key.challengeId, fromCard)) }() },
                onCloseBulkCard = viewModel::closeBulkCard,
                onBulkCardShown = viewModel::bulkCardShown,
                onBack = if (nav.isRoot(key)) null else nav::back,
                rootActions = nav.rootActions(key)?.let { root -> RootActions(onTrack = leaving(root.onTrack), onAbout = leaving(root.onAbout)) },
            )
        }
        entry<BulkTick> { key ->
            val source = if (key.fromCard) BulkTickSource.Card else BulkTickSource.Menu
            val viewModel = koinViewModel<BulkTickViewModel> { parametersOf(key.challengeId, source) }
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            BulkTickScreen(
                state = state,
                onToggle = viewModel::toggle,
                onConfirm = {
                    // Written before going back, so the set's rows never see the ticks arrive. The Undo outlives
                    // this screen, as Remove from home's does.
                    viewModel.confirm { result ->
                        // Back already (the write outlives the screen): don't go back from the set's screen too.
                        if (backStack.lastOrNull() == key) nav.back()
                        if (result.added > 0) scope.launch { nav.offerUndo(result.message) { starter.undoBulkTick(key.challengeId) } }
                    }
                },
                onBack = nav::back,
            )
        }
    }

    Box(Modifier.fillMaxSize()) {
    NavDisplay(
        backStack = backStack,
        onBack = { nav.back() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
            rememberScreenTransitionDecorator(backStack, changing, onBack = { nav.back() }) { entry, arriving ->
                // A back swipe shows the screen below before back() runs, while move is still the
                // last push's: the screen arriving isn't the top yet, and the one leaving still is.
                val top = backStack.lastOrNull()
                val isTop = top != null && entry.contentKey == entries(top).contentKey
                if (arriving != isTop) Move(leavingTop(), forward = false, swiping = true) else move
            },
        ),
        transitionSpec = { PokeMotion.screenTransform(move.change, forward = true) },
        popTransitionSpec = { PokeMotion.screenTransform(move.change, forward = false) },
        // A back gesture starts before back() runs: the screen leaves the way it came in, with the finger.
        predictivePopTransitionSpec = { _ -> PokeMotion.screenTransform(leavingTop(), forward = false, swiping = true) },
        entryProvider = entries,
    )
        // Over the Dex Challenge, above its mic button.
        val bottom = if (undoAboveMic(backStack.lastOrNull() as? Route, dexMicShown)) 112.dp else 24.dp
        SnackbarHost(
            snackbars,
            Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(start = 16.dp, end = 20.dp, bottom = bottom),
        ) { data ->
            // Material's host has no swipe; a swipe either way dismisses it.
            SwipeToDismissBox(
                state = rememberSwipeToDismissBoxState(),
                backgroundContent = {},
                onDismiss = { data.dismiss() },
            ) {
                PokeCollectSnackbar(data.visuals.message, data.visuals.actionLabel.orEmpty(), data::performAction)
            }
        }
    }
}

/** How long the Undo shows after a challenge comes off home (Kevin, 2026-12-10). */
private const val UNDO_MILLIS = 5_000L

/**
 * The screen change on screen now: how it moves, whether it goes deeper or back, and whether a back
 * swipe drives it (the screens follow the finger until it lets go).
 */
private data class Move(val change: ScreenChange, val forward: Boolean, val swiping: Boolean = false)

/**
 * Every screen's part in a screen change, so no screen wires it itself ([ScreenTransition]): its
 * navigation transition is what its shared things travel in, a screen arriving by a Lift has its
 * pieces dealt, and while it leaves it takes no taps (a quick second tap on a leaving back arrow
 * once emptied the back stack, 2026-12-05).
 */
@Composable
private fun rememberScreenTransitionDecorator(
    backStack: NavBackStack<NavKey>,
    changing: MutableMap<Any, Unit>,
    onBack: () -> Unit,
    move: (entry: NavEntry<NavKey>, arriving: Boolean) -> Move,
): NavEntryDecorator<NavKey> {
    // The latest of each: move reads the reduced-motion setting, which can change while the app runs.
    val latestMove = rememberUpdatedState(move)
    val latestBack = rememberUpdatedState(onBack)
    return remember(backStack, changing) { screenTransitionDecorator(latestMove, latestBack, changing) }
}

@OptIn(ExperimentalComposeUiApi::class) // BackHandler
private fun screenTransitionDecorator(
    move: State<(NavEntry<NavKey>, Boolean) -> Move>,
    back: State<() -> Unit>,
    changing: MutableMap<Any, Unit>,
) =
    NavEntryDecorator<NavKey> { entry ->
        val scope = LocalNavAnimatedContentScope.current
        val transition = scope.transition
        val now = move.value(entry, transition.targetState == EnterExitState.Visible)
        val running = isChanging(transition)
        // Still changing, and not by a back swipe: that one is the finger's to finish or let go.
        val settling = running && !now.swiping
        val key = entry.contentKey
        SideEffect { if (settling) changing[key] = Unit else changing.remove(key) }
        DisposableEffect(key) { onDispose { changing.remove(key) } }
        // Back, by the button or a swipe, waits too (it would run the change backwards), then goes.
        BackHandler(enabled = settling) { back.value() }
        ScreenTransition(scope, now.change, now.forward, now.swiping, changing = running) { entry.Content() }
    }

/**
 * Whether the screen in [transition] is still changing: its states apart. Except PostExit heading
 * Visible: in Navigation 3 1.2, a back swipe let go of leaves the screen it returns to like that for
 * good, with nothing to drive it (its parent change is over). Taken as changing, it blocked every tap
 * and back (Pixel 8, 2026-12-09); no screen heads back from PostExit otherwise, since nothing navigates
 * while a screen changes. And if a screen is left apart some other way, nothing waits on it for longer
 * than a change can take.
 *
 * TODO: Navigation 3 1.3 fixes the cancelled swipe (DeferredAnimatedContent, 1.3.0-alpha01). When
 *  JetBrains' build has it, drop the PostExit exception and see whether the limit ever fires.
 */
@Composable
private fun isChanging(transition: Transition<EnterExitState>): Boolean {
    val from = transition.currentState
    val to = transition.targetState
    val apart = from != to && !(from == EnterExitState.PostExit && to == EnterExitState.Visible)
    var overdue by remember { mutableStateOf(false) }
    LaunchedEffect(apart) {
        overdue = false
        if (apart) {
            delay(LONGEST_CHANGE_MILLIS)
            overdue = true
            println("PokeCollect.Screens a change ran past $LONGEST_CHANGE_MILLIS ms ($from to $to): taken as settled")
        }
    }
    return apart && !overdue
}

/** The longest a screen change takes, with room to spare: a Lift's flight plus a slow first frame. */
private const val LONGEST_CHANGE_MILLIS = 2000L

/** How each screen came in, saved as text: each route (JSON) and its change. */
internal val EntrancesSaver = Saver<MutableMap<Route, ScreenChange>, List<String>>(
    save = { entrances -> entrances.flatMap { (route, change) -> listOf(Json.encodeToString(Route.serializer(), route), change.name) } },
    restore = { saved ->
        saved.chunked(2).associateTo(mutableMapOf()) { (route, change) ->
            Json.decodeFromString(Route.serializer(), route) to ScreenChange.valueOf(change)
        }
    },
)

/** A tracked set opens; any other goes to the level step first. */
private fun SetRow.destination(state: TrackUiState): Route = challengeId?.let { SetChallenge(it) }
    ?: ChooseLevel(set.id, (state as? TrackUiState.Ready)?.language ?: CardLanguage.English)

/** Swaps the whole stack in one step, so the display never sees it empty. */
private fun NavBackStack<NavKey>.replaceWith(vararg routes: Route) {
    Snapshot.withMutableSnapshot {
        clear()
        addAll(routes)
    }
}
