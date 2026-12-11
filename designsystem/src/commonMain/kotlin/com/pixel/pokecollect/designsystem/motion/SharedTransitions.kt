package com.pixel.pokecollect.designsystem.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.ShadowLift
import com.pixel.pokecollect.designsystem.theme.shadowLift
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.lerp as lerpDp

/**
 * Names one thing that moves from one screen to another: the same key on both screens is what pairs
 * them. Make each kind of thing a data class (or a data object), so both screens build equal keys
 * from the same facts, `ChallengePart(route, Part.Title)`, and a typo is a compile error.
 */
interface SharedKey

/** The [SharedTransitions] in charge; null when there is none or it's off. */
private val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** What the two copies of each shared thing know about its flight. */
private val LocalSharedFlights = staticCompositionLocalOf<SharedFlights?> { null }

/**
 * One change around some content: its [clock], whether that content's pieces are dealt as it arrives,
 * whether the change is under way, whether it follows a back swipe's finger now, and whether things
 * travel in it (the last three read when used).
 */
private class VisibilityEntry(
    val scope: AnimatedVisibilityScope,
    val dealt: Boolean,
    val clock: ChangeClock,
    val changing: () -> Boolean,
    val swiping: () -> Boolean,
    val travels: () -> Boolean,
    /** One of a [SharedSwitch]'s layouts, not a screen or a stage. */
    val switch: Boolean,
    /** Whether its switch is on: from just before the change starts until it's over ([SharedSwitch]). */
    val switching: () -> Boolean,
    /** How long this content has been leaving, in ms, stalls left out: what its pieces drop back by. */
    val leavingMillis: () -> Float,
    /** How long its change runs, in ms: [ChangeClock]'s length. */
    val lengthMillis: Int,
)

/** What is appearing or leaving around this content: the screen's change, then any stages inside it. */
private val LocalSharedVisibilityScopes = compositionLocalOf<List<VisibilityEntry>> { emptyList() }

/**
 * Where shared things can travel: once around the app's screens, or around a catalogue demo. With
 * [enabled] false (the phone asks for less motion) nothing travels and nothing is dealt: every shared
 * key and [arrival] does nothing. The layout stays either way, so turning it off doesn't rebuild what's inside.
 */
@Composable
fun SharedTransitions(enabled: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SharedTransitionLayout(modifier) {
        val flights = remember { SharedFlights() }
        CompositionLocalProvider(
            LocalSharedTransitionScope provides if (enabled) this else null,
            LocalSharedFlights provides flights,
            content = content,
        )
    }
}

/**
 * Says what is appearing or leaving around [content]: a screen's change ([ScreenTransition]) or a
 * [SharedStage]. A shared thing travels when one copy is leaving and the other arriving; with
 * [dealt], [content]'s pieces are dealt as it arrives; [changing] while the change is under way;
 * [swiping] while a back swipe drives it, so what travels follows the finger. [travels] false for a
 * change where nothing does (a slide): the shared things then add nothing to its length. Stages nest
 * inside screens (a card's page inside a set's screen), so each keeps the ones around it: see
 * [currentEntry].
 */
@Composable
private fun SharedVisibility(
    scope: AnimatedVisibilityScope,
    dealt: Boolean,
    changing: Boolean,
    swiping: Boolean,
    travels: Boolean,
    leaving: State<Float>,
    switching: (() -> Boolean)?,
    content: @Composable () -> Unit,
) {
    val outer = LocalSharedVisibilityScopes.current
    // Read when used, so the entry stays the same as these change (the finger lets go mid-change).
    val change = rememberUpdatedState(changing)
    val swipe = rememberUpdatedState(swiping)
    val travel = rememberUpdatedState(travels)
    val changingNow = remember { { change.value } }
    val swipingNow = remember { { swipe.value } }
    val travelsNow = remember { { travel.value } }
    val switch = switching != null
    val length = if (switch) PokeMotion.SwitchMillis else PokeMotion.FlightMillis
    val clock = rememberChangeClock(scope.transition, length.toFloat(), changingNow, swipingNow, travelsNow)
    // One time for the whole of this content's leaving, fed by every piece that drops back.
    val leaveTime = remember(leaving) { FlightTime() }
    val leavingMillis = remember(leaving) { { leaveTime.of(leaving.value * PokeMotion.LeaveMillis) } }
    val scopes = remember(outer, scope, dealt, clock, switching) {
        outer + VisibilityEntry(scope, dealt, clock, changingNow, swipingNow, travelsNow, switch, switching ?: { false }, leavingMillis, length)
    }
    CompositionLocalProvider(LocalSharedVisibilityScopes provides scopes, content = content)
}

/**
 * The change a shared thing here travels with: the innermost one that's running, else the innermost.
 * A set's title is inside the set screen's stage, but it travels with the screen's change from home;
 * a card's image travels with the stage's change into its page. Without this the stage, idle while
 * the screen changes, hid the screen's change and the title didn't travel.
 */
@Composable
private fun currentEntry(): VisibilityEntry? {
    val scopes = LocalSharedVisibilityScopes.current
    return scopes.lastOrNull { it.changing() } ?: scopes.lastOrNull()
}

/**
 * One screen's part in a screen change, so no screen wires it itself (the app wraps every screen in
 * it): what's shared travels in [scope]; a screen arriving [forward] by a [ScreenChange.Lift] has its
 * pieces dealt ([arrival]); a page sliding over the other gets the page colour and its black edge; and
 * while it leaves it takes no taps. Without that, a quick second tap landed on the screen going away:
 * its back arrow emptied the back stack (a crash, 2026-12-05). The screen arriving takes taps at once,
 * except on its pieces not dealt in yet. [swiping] while a back swipe drives the change (its [forward]
 * is then false): what travels follows the finger.
 *
 * [changing] says whether the change is under way, by default while [scope]'s states are apart. A
 * navigation library that can leave them apart with nothing to drive them says otherwise: taken as a
 * change, a screen like that would wait for ever.
 *
 * Screens draw no page colour of their own: [SharedTransitions] has it behind them all, so a page
 * dropping back can be seen through the one arriving.
 */
@Composable
fun ScreenTransition(
    scope: AnimatedVisibilityScope,
    change: ScreenChange,
    forward: Boolean,
    swiping: Boolean = false,
    changing: Boolean = scope.transition.currentState != scope.transition.targetState,
    content: @Composable () -> Unit,
) = ChangeContent(scope, change, forward, swiping, changing, switching = null, content = content)

/** [ScreenTransition], or with [switching] one of a [SharedSwitch]'s layouts (that switch's mode). */
@Composable
private fun ChangeContent(
    scope: AnimatedVisibilityScope,
    change: ScreenChange,
    forward: Boolean,
    swiping: Boolean,
    changing: Boolean,
    switching: (() -> Boolean)?,
    refuseTaps: Boolean = false,
    content: @Composable () -> Unit,
) {
    val transition = scope.transition
    val arriving = transition.targetState == EnterExitState.Visible
    // The page on top of a slide: the one arriving, or going back, the one leaving.
    val slidingOver = change == ScreenChange.Slide && changing && arriving == forward
    val page = PokeColors.Background
    val edge = Modifier.drawBehind {
        val width = PokeMotion.SlideEdge.toPx()
        drawRect(PokeColors.Ink, Offset(-width, 0f), Size(width, size.height))
    }
    // Once a page that fades away has faded, it takes no taps at all, so the screen under it gets them:
    // NavDisplay keeps the page leaving on top when going back, and a flight lasts most of a second
    // (a tap on home did nothing until the card had landed, 2026-12-08).
    val leaving = transition.animateFloat(
        transitionSpec = { tween(PokeMotion.LeaveMillis, easing = LinearEasing) },
        label = "leave",
    ) { if (it == EnterExitState.PostExit) 1f else 0f }
    val faded by remember(leaving) { derivedStateOf { leaving.value >= 1f } }
    val gone = !arriving && change != ScreenChange.Slide && faded
    Box(
        when {
            slidingOver -> edge.background(page)
            // Clipped to nothing: out of hit testing. What it shares is drawn in the overlay, untouched.
            gone -> Modifier.graphicsLayer { clip = true; shape = NothingShape }
            else -> Modifier
        },
    ) {
        // Decided once, as the screen first appears. Worked out again on every change, a back swipe
        // let go of (cancelled) dealt the set screen anew from nothing: a blank page (Pixel 8, 2026-12-09).
        // A switch deals its own way ([arrival]'s switch).
        val dealt = remember { change == ScreenChange.Lift && forward && arriving && switching == null }
        SharedVisibility(scope, dealt, changing, swiping, travels = change == ScreenChange.Lift, leaving, switching, content)
        // On top of the screen leaving, so taps stop here until it has faded. The screen arriving takes
        // them: its pieces that aren't dealt in yet don't ([arrival]). Blocking all of it for all of its
        // change (about a second, much of it settling too little to see) lost every first tap, and a
        // fixed first moment still lost quick ones (iPhone, 2026-12-09).
        if ((!arriving && !gone) || refuseTaps) {
            Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
        }
    }
}

/**
 * Swaps [content] for each [targetState] with shared things travelling between the old and the new,
 * like a screen change that isn't navigation: a card opening into its page. It's a [ScreenChange.Lift]
 * both ways: [forward] says which way is in (deeper) and which is back.
 *
 * Scrolling anything inside (a list, a binder page, the card pager) ends a change still under way:
 * the person has moved on. A shared thing whose place scrolled mid-flight was re-aimed by Compose's
 * own spring, not its flight, and drawn in the wrong place: a card closing back into a list that was
 * being scrolled flashed over the top bar, its pocket empty for a second (iPhone, 2026-12-09).
 */
@Composable
fun <S> SharedStage(
    targetState: S,
    modifier: Modifier = Modifier,
    forward: (from: S, to: S) -> Boolean = { _, _ -> true },
    content: @Composable (S) -> Unit,
) {
    val change = if (LocalSharedTransitionScope.current == null) ScreenChange.Fade else ScreenChange.Lift
    val stage = remember { SeekableTransitionState(targetState) }
    LaunchedEffect(targetState) { stage.animateTo(targetState) }
    val scope = rememberCoroutineScope()
    val settleOnScroll = remember(stage) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (stage.currentState != stage.targetState) scope.launch { stage.snapTo(stage.targetState) }
                return Offset.Zero
            }
        }
    }
    val transition = rememberTransition(stage, label = "SharedStage")
    val goingIn = forward(transition.currentState, transition.targetState)
    // Its own page colour behind: the page dropping back shrinks, and what's behind may not be the page.
    transition.AnimatedContent(
        modifier = modifier.background(PokeColors.Background).nestedScroll(settleOnScroll),
        transitionSpec = { PokeMotion.screenTransform(change, forward(initialState, targetState)) },
    ) { state ->
        ScreenTransition(this, change, goingIn) { content(state) }
    }
}

/**
 * Lays [content] out as [targetState] says, and on a change switches it in place: the same screen in
 * another layout (a set's list and its binder page). What's shared in both travels, one thing after
 * another from the top; the old layout's pieces drop back where they are and the new one's are dealt
 * from the first one on screen ([arrival]); pieces that are the same in both ([OnSwitch.Stays]) don't
 * move. Kevin picked it from the mockup, over dealing the new layout alone (2026-12-09).
 *
 * [content] gets whether the switch is on: from just before its change starts until it's over. That's
 * when to put keys on what should travel: never while a change runs, which would move a thing in
 * flight (2026-12-09). For the same reason a switch waits for every change around it to end (the
 * screen opening, a card closing into its row), and one asked for during a switch comes after it.
 * Scrolling ends a switch, as it ends a [SharedStage]'s change. When the phone asks for less motion
 * it switches at once.
 *
 * [beforeSwitch] is called as a switch begins, before the new layout is composed: the moment to
 * scroll it to where the old one is, and to note what's on screen.
 */
@Composable
fun <S> SharedSwitch(
    targetState: S,
    modifier: Modifier = Modifier,
    beforeSwitch: (from: S, to: S) -> Unit = { _, _ -> },
    content: @Composable (state: S, switching: Boolean) -> Unit,
) {
    val prepare = rememberUpdatedState(beforeSwitch)
    val travels = LocalSharedTransitionScope.current != null
    val around = rememberUpdatedState(LocalSharedVisibilityScopes.current)
    val target = rememberUpdatedState(targetState)
    val stage = remember { SeekableTransitionState(targetState) }
    var switching by remember { mutableStateOf(false) }
    LaunchedEffect(stage, travels) {
        switching = false
        while (true) {
            snapshotFlow { target.value != stage.currentState && around.value.none { it.changing() } }.first { it }
            val next = target.value
            prepare.value(stage.currentState, next)
            if (!travels) {
                stage.snapTo(next)
                continue
            }
            switching = true
            // The keys go on in one frame and are laid out where they are, and the change starts in the next.
            withFrameNanos { }
            withFrameNanos { }
            // On its own job: a scroll snaps the stage to its end, which cancels the animation, not this loop.
            coroutineScope { launch { stage.animateTo(next) }.join() }
            switching = false
        }
    }
    val scope = rememberCoroutineScope()
    val settleOnScroll = remember(stage) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (stage.currentState != stage.targetState) scope.launch { stage.snapTo(stage.targetState) }
                return Offset.Zero
            }
        }
    }
    val transition = rememberTransition(stage, label = "SharedSwitch")
    transition.AnimatedContent(
        modifier = modifier.background(PokeColors.Background).nestedScroll(settleOnScroll),
        // Neither layout moves as a whole: their pieces do.
        transitionSpec = { ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null) },
    ) { state ->
        val changing = this.transition.currentState != this.transition.targetState
        // The layout asked to go takes no taps from then on. Before its change started (two frames and
        // more), a card tapped on it opened its page mid-switch (2026-12-09).
        val asked = target.value != state
        ChangeContent(this, ScreenChange.Lift, forward = true, swiping = false, changing = changing, switching = { switching }, refuseTaps = asked) {
            content(state, switching)
        }
    }
}

/**
 * How a shared thing travels. Each design-system component has one, and puts it right after the
 * caller's modifier, so both copies of a pair are built the same way (a different modifier order on
 * the two screens makes the thing jump). All of them lift off, fly on the same curve and land
 * together ([PokeMotion]).
 */
internal enum class SharedRole {
    /**
     * A box you press that opens into another box: a challenge's card into its screen's card. Both
     * copies move and resize together; the pressed box's content fades while its box stays, and the
     * opened box wipes in over it from where the finger pressed, edge to edge, so nothing framed ever
     * fades. Going back plays it backwards: the opened box shrinks into that spot over the pressed
     * box, whose content comes back.
     */
    Box,

    /** The same thing on both screens, a tag or a bar: only the arriving copy is drawn, moving and resizing. */
    Element,

    /**
     * The same picture, looking different on each side: a card's art dimmed in a list (not had yet),
     * full on its page. Only the arriving copy is drawn: one frame flies, changing from the other
     * copy's corners, border, shadow and dim into its own ([FrameLook]), so its black edge never
     * fades. Crossfading two framed copies turned the edge grey mid-flight (Kevin, 2026-12-05). It
     * tips toward you on the way, and shines when it lands on its page.
     */
    Image,

    /** Text that changes size: laid out at its own size and scaled, so it never rewraps; the two crossfade. */
    Text,
}

/**
 * One copy of a shared thing, for its component: the [modifier] that makes it travel, and what the
 * component draws differently while it does (an image's changing frame, its empty pocket, its shine).
 * A [SharedRole.Box] puts [content] on what's inside it, not on the box: the pressed box's content
 * fades while its box stays.
 */
internal class SharedPart(
    val modifier: Modifier,
    val content: Modifier,
    private val self: Any?,
    private val flight: Flight?,
    private val active: () -> Boolean,
    private val arriving: () -> Boolean,
    private val millis: () -> Float,
    /** False in a switch: the shine is for a card landing on its own page, and a dozen at once is noise. */
    private val shines: Boolean = true,
) {
    /** True while this thing is travelling. Read while drawing. */
    fun inFlight(): Boolean = flight != null && active()

    /** The look to draw now: [own], or in flight, on its way from the other copy's look into [own]. */
    fun look(own: FrameLook): FrameLook {
        if (flight == null || self == null || !active() || !arriving()) return own
        val other = flight.lookOtherThan(self) ?: return own
        return lerp(other, own, PokeMotion.flyProgress(millis()).coerceIn(0f, 1f))
    }

    /** How far the shine has crossed a card landing on its page (0 to 1), or null when it isn't shining. */
    fun glint(): Float? {
        if (flight == null || !shines || !active() || !arriving() || flight.to.width <= flight.from.width) return null
        return ((millis() - PokeMotion.GlintAtMillis) / PokeMotion.GlintMillis).takeIf { it in 0f..1f }
    }

    companion object {
        val None = SharedPart(Modifier, Modifier, null, null, { false }, { false }, { 0f })
    }
}

/**
 * Whether shared parts are matched now: always while nothing changes (a Lift that starts finds them),
 * during a change only if something travels in it. Never during a Slide.
 */
internal fun matchesDuring(changing: Boolean, travels: Boolean): Boolean = !changing || travels

/**
 * Makes this the copy of [key] on this screen, travelling as [role]. [look] is an image's frame (for
 * the other copy to fly from); [recordsTap] is the box you press, so the box it opens into wipes in
 * from the finger (and back out into it). Does nothing without a key, a [SharedTransitions] that's
 * on, or a [SharedVisibility]: catalogue pages, previews and tests.
 */
@Composable
internal fun sharedPart(key: SharedKey?, role: SharedRole, look: FrameLook? = null, recordsTap: Boolean = false): SharedPart {
    if (key == null) return SharedPart.None
    val transitions = LocalSharedTransitionScope.current ?: return SharedPart.None
    val flights = LocalSharedFlights.current ?: return SharedPart.None
    val entry = currentEntry() ?: return SharedPart.None
    // A slide moves nothing between the pages (ScreenChange.Slide), so nothing is matched while one
    // runs. Matched, two copies jumped to each other mid-slide: starting a challenge puts its card on
    // home underneath, and the new screen's title and progress flew from it (Pixel 8, 2026-12-10).
    // An idle screen keeps its parts, so a Lift that starts from it finds them.
    if (!matchesDuring(changing = entry.changing(), travels = entry.travels())) return SharedPart.None
    val visibility = entry.scope
    val flight = flights.of(key)
    DisposableEffect(flights, key, flight) {
        flights.hold(key, flight)
        onDispose { flights.release(key, flight) }
    }
    val self = remember { Any() }
    if (look != null) {
        SideEffect { flight.looks[self] = look }
        DisposableEffect(flight) { onDispose { flight.looks.remove(self) } }
    }
    val clock = pieceClock(entry, entry.lengthMillis.toFloat())
    val state = with(transitions) { rememberSharedContentState(key) }
    val active = { transitions.isTransitionActive && state.isMatchFound }
    val arriving = { clock.arriving }
    // In a switch the things that travel take off in turn, from the top: the arriving copy's time
    // starts when its turn comes. Only the ones travelling now count (a card on screen in one layout
    // has its key too, and nothing to fly to).
    val switch = entry.switch
    if (switch) {
        DisposableEffect(clock, flight) {
            clock.flights[flight] = active
            onDispose { clock.flights.remove(flight) }
        }
    }
    // Both copies keep the arriving copy's time. It starts once the new screen has drawn, which on a
    // slow first frame (500 ms in the simulator) is later than the leaving copy's: on their own, the
    // two copies of a card were out of step for the whole flight. A leaving copy on its own has landed.
    val ownMillis = remember(clock, flight, switch) {
        {
            when {
                !clock.arriving -> entry.lengthMillis.toFloat()
                switch -> clock.millis() - clock.takeOffMillis(flight)
                else -> clock.millis()
            }
        }
    }
    SideEffect {
        if (clock.arriving) {
            flight.arrivingMillis = ownMillis
            flight.lengthMillis = entry.lengthMillis
        }
    }
    DisposableEffect(flight, ownMillis) { onDispose { if (flight.arrivingMillis === ownMillis) flight.arrivingMillis = null } }
    val millis = { (flight.arrivingMillis ?: ownMillis)() }
    val bounds = remember(flight) {
        BoundsTransform { from, to ->
            flight.from = from
            flight.to = to
            flight.spec
        }
    }

    val travel = with(transitions) {
        when (role) {
            SharedRole.Box -> Modifier.sharedBounds(
                state,
                visibility,
                enter = EnterTransition.None,
                exit = ExitTransition.None,
                boundsTransform = bounds,
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                // The pressed box under the box it opens into, both ways. By default the copy arriving
                // is on top, so going back the pressed box wiped in again as if pressed (2026-12-08).
                zIndexInOverlay = if (recordsTap) PressedBoxZ else 0f,
            )
            SharedRole.Element, SharedRole.Image -> Modifier.sharedElement(state, visibility, boundsTransform = bounds)
            SharedRole.Text -> Modifier.sharedBounds(
                state,
                visibility,
                enter = fadeIn(tween(PokeMotion.TextFadeMillis, easing = LinearEasing)),
                exit = fadeOut(tween(PokeMotion.TextFadeMillis, easing = LinearEasing)),
                boundsTransform = bounds,
                // By height: a title cut short with "…" on one screen is narrower than its text.
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillHeight, Alignment.CenterStart),
            )
        }
    }
    val pose = Modifier.graphicsLayer {
        if (!active()) return@graphicsLayer
        val t = millis()
        val lift = PokeMotion.flightLift(t)
        // Up and left by as much as the shadow grows, so the shadow stays put on the page.
        val shift = -PokeMotion.shadowExtraPx(lift, NominalShadow.toPx(), PokeMotion.LiftBy.toPx())
        translationX = shift
        translationY = shift
        val scale = 1f + PokeMotion.LiftScale * max(lift, 0f)
        val squash = if (t >= PokeMotion.LandAtMillis) PokeMotion.Squash * max(-lift, 0f) else 0f
        scaleX = scale + squash
        scaleY = scale - squash
        rotationZ = tilt(flight, t, density) * if (role == SharedRole.Image) 0.4f else 1f
        if (role == SharedRole.Image) {
            val q = PokeMotion.flyProgress(t).coerceIn(0f, 1f)
            val bump = 4f * q * (1f - q)
            val growing = flight.to.width >= flight.from.width
            val sideways = sign(flight.to.center.x - flight.from.center.x).takeIf { it != 0f } ?: 1f
            rotationX = (if (growing) 1f else -1f) * PokeMotion.TipX * bump
            rotationY = -sideways * PokeMotion.TipY * bump
            cameraDistance = 12f * density
        }
    }
    val lift = ShadowLift { base, density ->
        if (!active()) 0f else PokeMotion.shadowExtraPx(PokeMotion.flightLift(millis()), base, PokeMotion.LiftBy.value * density)
    }
    val modifier = when (role) {
        SharedRole.Box -> travel
            .then(pose)
            .shadowLift(lift)
            .then(if (recordsTap) Modifier.pointerInput(flight) { recordTap(flight) } else wipe(flight, active, arriving, millis))
        SharedRole.Image -> travel.then(pose).shadowLift(lift)
        SharedRole.Element, SharedRole.Text -> travel.then(pose)
    }
    // The pressed box is the one leaving when it opens: it opens with the other copy arriving.
    val content = if (role == SharedRole.Box && recordsTap) {
        Modifier.graphicsLayer { if (active()) alpha = PokeMotion.pressedContentAlpha(millis(), opening = !arriving()) }
    } else {
        Modifier
    }
    return SharedPart(modifier, content, self, flight, active, arriving, millis, shines = !switch)
}

/** An outline with nothing in it: a layer clipped to it draws nothing and takes no touches. */
private val NothingShape = GenericShape { _, _ -> }

/**
 * The pressed box's place in the overlay: under everything. Compose draws a shared thing at 0 that
 * isn't inside another as −1, and ones inside another (a card's title) at their own 0, after it.
 */
private const val PressedBoxZ = -2f

/** The shadow the shift is measured against: a Lifted box's, the usual size of what flies. */
private val NominalShadow = 4.dp

/**
 * The time of one change, in ms from its start ([PokeMotion.FlightMillis] for a screen's change), read
 * while drawing: what travels, its shine and the pieces dealt around it all keep it, so they move
 * together. It comes from one timeline on [transition] that runs [length] long (only where something
 * travels: else it snaps), stalls left out and a back swipe's finger followed ([FlightTimeline]). A
 * swipe's progress is read off that timeline, which is right while nothing in the change runs longer
 * than it (Compose's own progress is library-only API): keep everything else in a Lift within
 * [PokeMotion.FlightMillis].
 *
 * Every arrival starts from 0: a screen that has left is back at the start of its timeline. A card
 * closed before it had landed (in a [SharedStage]) brought its list back from PostExit, and with the
 * timeline past its end there the card had already landed: it snapped into its row (2026-12-09).
 */
internal class ChangeClock(
    private val transition: Transition<EnterExitState>,
    private val timeline: State<Float>,
    private val length: Float,
    private val changing: () -> Boolean,
    private val swiping: () -> Boolean,
) {
    /** A fresh one for each arrival: the one before may have stalled, or been a swipe. */
    private var time = FlightTimeline(length)

    /** In a switch, the flights arriving by this clock, each with whether it travels now: they take off in turn. */
    val flights = mutableMapOf<Flight, () -> Boolean>()

    /** In a switch, the [arrival] orders of the pieces dealt by this clock: each is dealt by its place among them. */
    val dealt = mutableListOf<Int>()

    /** When [flight], arriving by this clock in a switch, takes off ([takeOffRank]). */
    fun takeOffMillis(flight: Flight): Float =
        PokeMotion.switchDelayMillis(takeOffRank(flight, flights.filterValues { it() }.keys))

    fun restart() {
        time = FlightTimeline(length)
    }

    /** Whether what this clock times is arriving (else leaving). */
    val arriving: Boolean get() = transition.targetState == EnterExitState.Visible

    fun millis(): Float = time.millis(timeline.value, swiping())

    /** Whether its timeline has moved: a piece that appears after that came late. */
    fun started(): Boolean = timeline.value > 0f

    /** Whether the change has run its course here: arrived, or not arriving at all. */
    fun over(): Boolean = !arriving || timeline.value >= 1f || !changing()
}

/** A [ChangeClock] on [transition], restarted as each arrival starts. */
@Composable
private fun rememberChangeClock(
    transition: Transition<EnterExitState>,
    length: Float,
    changing: () -> Boolean,
    swiping: () -> Boolean,
    travels: () -> Boolean,
): ChangeClock {
    val timeline = transition.animateFloat(
        transitionSpec = {
            // Only a change where something travels runs this long. On a slide it made the change
            // 1.4 s, and a back swipe had the page slid off by a third of the way (Pixel 8, 2026-12-09).
            if (targetState == EnterExitState.PostExit || !travels()) snap() else tween(length.roundToInt(), easing = LinearEasing)
        },
        label = "change",
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    val clock = remember(transition, timeline, length) { ChangeClock(transition, timeline, length, changing, swiping) }
    remember(clock, transition.targetState) { if (transition.targetState == EnterExitState.Visible) clock.restart() }
    return clock
}

/**
 * The clock a piece keeps: its change's, or if it appeared while that was under way (a set's rows,
 * once the set has loaded), one of its own from then, [length] long, so it isn't joined part way
 * through. Compose starts an animation added to a running change when it's added.
 */
@Composable
private fun pieceClock(entry: VisibilityEntry, length: Float): ChangeClock {
    val late = remember(entry.clock) { Snapshot.withoutReadObservation { entry.clock.started() && !entry.clock.over() } }
    return if (late) rememberChangeClock(entry.scope.transition, length, entry.changing, entry.swiping, entry.travels) else entry.clock
}

/** The tilt from sideways speed, in degrees: a card leans the way it's thrown. */
private fun tilt(flight: Flight, millis: Float, density: Float): Float {
    val before = arcRect(flight.from, flight.to, PokeMotion.flyProgress(millis - 16f), PokeMotion.ArcLean).center.x
    val now = arcRect(flight.from, flight.to, PokeMotion.flyProgress(millis), PokeMotion.ArcLean).center.x
    val speed = (now - before) / 16f / density
    return (speed * PokeMotion.TiltPerSpeed).coerceIn(-PokeMotion.TiltMax, PokeMotion.TiltMax)
}

/**
 * The opened box, drawn only inside a circle around where the other box was pressed (its centre if
 * that's not known): opening, its fill, border, shadow and content wipe in over the pressed box with a
 * hard edge; going back, they shrink away into the same spot ([PokeMotion.wipe]).
 */
private fun wipe(flight: Flight, active: () -> Boolean, arriving: () -> Boolean, millis: () -> Float) =
    Modifier.drawWithContent {
        if (!active()) {
            drawContent()
            return@drawWithContent
        }
        val w = PokeMotion.wipe(millis(), opening = arriving())
        if (w >= 1f) {
            drawContent()
            return@drawWithContent
        }
        val origin = flight.tap ?: Offset(0.5f, 0.5f)
        val o = Offset(origin.x * size.width, origin.y * size.height)
        // Far enough to cover the furthest corner and the lifted shadow beyond it.
        val margin = 12.dp.toPx()
        val reach = hypot(max(o.x, size.width - o.x) + margin, max(o.y, size.height - o.y) + margin)
        val radius = w * reach
        if (radius <= 0f) return@drawWithContent
        clipPath(Path().apply { addOval(Rect(o, radius)) }) { this@drawWithContent.drawContent() }
    }

/** Remembers where this box was last pressed, as a fraction of its size, without taking the touch. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.recordTap(flight: Flight) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (size.width > 0 && size.height > 0) {
            flight.tap = Offset(down.position.x / size.width, down.position.y / size.height)
        }
    }
}

private fun lerp(a: FrameLook, b: FrameLook, t: Float) = FrameLook(
    corner = lerpDp(a.corner, b.corner, t),
    border = lerpDp(a.border, b.border, t),
    shadow = lerpDp(a.shadow, b.shadow, t),
    fill = lerp(a.fill, b.fill, t),
    artAlpha = lerp(a.artAlpha, b.artAlpha, t),
    ink = lerp(a.ink, b.ink, t),
)

/** Makes this the copy of [key] on this screen, travelling as [role] (a component with nothing to draw differently). */
@Composable
internal fun Modifier.shared(key: SharedKey?, role: SharedRole): Modifier = this.then(sharedPart(key, role).modifier)

/**
 * A screen's own text (a title) as the copy of [key]: it grows or shrinks into the other copy
 * without rewrapping. Put it on the `Text` itself, after anything that places it, and keep the text
 * as wide as its words (no `fillMaxWidth`), or the scaling reads the empty space as text.
 */
@Composable
fun Modifier.sharedText(key: SharedKey?): Modifier = shared(key, SharedRole.Text)

/** What a piece does when the layout around it switches ([SharedSwitch]). */
enum class OnSwitch {
    /** It's laid out anew (a card, a section's label): it drops back in the layout leaving and is dealt in the one arriving. */
    Deals,

    /**
     * It's the same in both layouts (a screen's header): shown at once in the layout arriving, and
     * hidden at once in the one leaving, under it, so it doesn't move at all.
     */
    Stays,
}

/**
 * Makes this one of the pieces dealt onto a screen arriving by a [ScreenChange.Lift], number [order]
 * from the top (0 first): it drops in lifted a beat after the one before, then lands with a half
 * press, timed so the first ones land with what travels. Nothing on other changes, on the screen
 * leaving, or once it has settled. Put it on each block of a screen (its title bar, search field,
 * each row), not on what's inside them. A shared thing can have one too: it's dealt when it has
 * nothing to travel from (a card's name, opened from the binder).
 *
 * In a [SharedSwitch] it does what [onSwitch] says. Dealt pieces are dealt by their place among the
 * ones dealt there, so the first on screen goes first however far down the list it is: counted from
 * the top, every card past the ninth would drop at once.
 */
@Composable
fun Modifier.arrival(order: Int, onSwitch: OnSwitch = OnSwitch.Deals): Modifier {
    if (LocalSharedTransitionScope.current == null) return this
    val entry = currentEntry() ?: return this
    if (entry.switch) return switchPiece(entry, order, onSwitch)
    if (!entry.dealt) return this
    // Appeared once its screen had settled (a row scrolled in): nothing to deal, so nothing to add.
    val afterwards = remember(entry.clock) { Snapshot.withoutReadObservation { entry.clock.over() } }
    if (afterwards) return this
    // Once the change is over it needs nothing more: no layer, no tap check (a long list keeps its rows
    // while they're on screen), and none put back as the screen leaves. Not as each piece lands: taken
    // off while the change still ran (rows that came late keep it going), the shared things inside
    // were drawn a row too high until it ended (2026-12-09).
    val done = remember(entry) { mutableStateOf(false) }
    if (done.value) return this
    LaunchedEffect(entry) {
        snapshotFlow { !entry.changing() }.first { it }
        done.value = true
    }
    val start = PokeMotion.dealStartMillis(order)
    val end = PokeMotion.dealEndMillis(order)
    val clock = pieceClock(entry, end)
    val millis = { clock.millis() - start }
    // A piece that has landed stays put; so does one on a screen not arriving (a back swipe from it),
    // or one whose change is over however its time stands.
    val settled = { clock.over() || millis() >= end - start }
    return dealt(clock, millis, settled)
}

/**
 * A piece's part in a [SharedSwitch]: only while the switch is on, which starts before its change
 * and ends after it, so nothing here is added or taken off while a change runs.
 */
@Composable
private fun Modifier.switchPiece(entry: VisibilityEntry, order: Int, onSwitch: OnSwitch): Modifier {
    if (!entry.switching()) return this
    val clock = entry.clock
    val leaving = { !clock.arriving }
    if (onSwitch == OnSwitch.Stays) return graphicsLayer { if (leaving()) alpha = 0f }
    // Dealt in the layout arriving; the one there as the switch began only drops back.
    val arrives = remember(clock) { Snapshot.withoutReadObservation { clock.arriving && !clock.over() } }
    if (arrives) {
        DisposableEffect(clock, order) {
            clock.dealt += order
            onDispose { clock.dealt.remove(order) }
        }
    }
    // By its place among the pieces dealt: read while drawing, once they have all been composed.
    val start = { PokeMotion.dealStartMillis(clock.dealt.count { it < order }) }
    val millis = { clock.millis() - start() }
    val settled = { !arrives || clock.over() || millis() >= PokeMotion.dealEndMillis(0) - PokeMotion.dealStartMillis(0) }
    return this
        .graphicsLayer {
            // Read before the change as well, so a slow first frame counts as one frame.
            val gone = entry.leavingMillis()
            if (leaving()) {
                alpha = PokeMotion.dropBackAlpha(gone)
                val scale = PokeMotion.dropBackScale(gone)
                scaleX = scale
                scaleY = scale
            }
        }
        .dealt(clock, millis, settled)
}

/**
 * The deal itself, [millis] into this piece's turn: it takes no taps until it shows, drops in lifted
 * and lands with a half press. Nothing once [settled].
 */
@Composable
private fun Modifier.dealt(clock: ChangeClock, millis: () -> Float, settled: () -> Boolean): Modifier {
    // Not there yet, so not to be tapped: a quick second tap on a card opened the menu being dealt
    // where the card had been (Pixel 8, 2026-12-09). Taken before what's inside sees it.
    val shown = rememberUpdatedState { settled() || millis() >= PokeMotion.DealFadeMillis }
    return this
        .pointerInput(clock) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (!shown.value()) event.changes.forEach { it.consume() }
                }
            }
        }
        .graphicsLayer {
            if (settled()) return@graphicsLayer
            val t = millis()
            if (t < 0f) {
                alpha = 0f
                return@graphicsLayer
            }
            alpha = (t / PokeMotion.DealFadeMillis).coerceIn(0f, 1f)
            val lift = PokeMotion.dealLift(t)
            val shift = -PokeMotion.shadowExtraPx(lift, NominalShadow.toPx(), PokeMotion.DealLift.toPx())
            translationX = shift
            translationY = shift
            val scale = 1f + PokeMotion.DealScale * max(lift, 0f)
            val squash = if (t >= PokeMotion.DealHoldMillis) PokeMotion.Squash * 0.8f * max(-lift, 0f) else 0f
            scaleX = scale + squash
            scaleY = scale - squash
        }
        .shadowLift { base, density ->
            val t = millis()
            // A box with no shadow of its own (Flat: a thumbnail, a tick box) stays flat.
            if (settled() || t < 0f || base <= 0f) 0f else PokeMotion.shadowExtraPx(PokeMotion.dealLift(t), base, PokeMotion.DealLift.value * density)
        }
}
