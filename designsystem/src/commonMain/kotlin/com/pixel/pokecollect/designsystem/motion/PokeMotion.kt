package com.pixel.pokecollect.designsystem.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** How one screen replaces another. */
enum class ScreenChange {
    /**
     * Something travels (a card into its screen or its page): it lifts off, flies on a curve and lands
     * with a press; the old page drops back, and the new page's pieces are dealt around it.
     */
    Lift,

    /** Nothing travels: the new page slides over the old one with a black edge, and back slides it off. */
    Slide,

    /** The phone asks for less motion: a quick fade, and nothing travels. */
    Fade,
}

/**
 * The app's motion between screens, in one place to tune: "lift and land" (Kevin, 2026-12-08, from the
 * mockup in docs/research/shared-transitions/, with its "Softer" jump). A shared thing pops off the
 * page (its hard shadow grows), flies on a curve, then lands and sinks about half way into its shadow
 * like a press before it settles. The new page's pieces are dealt around it; a page with nothing
 * shared slides over. Times are ms.
 */
object PokeMotion {
    // The flight.

    /** The pause before a thing leaves, while it lifts. */
    internal const val FlyDelayMillis = 50f

    /** The travel, as progress along the curve. Settles in about 300 ms with a 2% overshoot. */
    internal val Fly = SpringCurve(damping = 0.78f, stiffness = 260f)

    /** The pop off the page: quick, no overshoot ("a little bit less jump", Kevin). */
    internal val Rise = SpringCurve(damping = 0.9f, stiffness = 1400f)

    /** The landing: through its rest into the shadow (about 10%, so a half press) and back. */
    internal val Land = SpringCurve(damping = 0.6f, stiffness = 900f)

    /** How much further the shadow falls in the air. The first mockup's 7 dp jumped too much. */
    internal val LiftBy = 4.dp

    /** How much bigger a thing is in the air. */
    internal const val LiftScale = 0.02f

    /** How far a landing sinks: below rest, the shadow shrinks this many times faster. */
    internal const val Sink = 4.3f

    /** How much a landing squashes it, at the bottom of the sink. */
    internal const val Squash = 0.025f

    /** Tilt in degrees per dp/ms of sideways speed, and the most it tilts. */
    internal const val TiltPerSpeed = 5f
    internal const val TiltMax = 4f

    /** A card image tips toward you in flight, most at mid-way: degrees about x and y. */
    internal const val TipX = 6f
    internal const val TipY = 9f

    /** How curved the path is: 0 is straight. */
    internal const val ArcLean = 0.4f

    /** Shared text crossfades this quickly: its copies may be cut short with "…" at different places. */
    internal const val TextFadeMillis = 110

    /** The opened box wipes in from the finger: after this, over [WipeMillis]. */
    internal const val WipeDelayMillis = 40f
    internal const val WipeMillis = 300f
    private val WipeEasing = CubicBezierEasing(0.6f, 0f, 0.3f, 1f)

    /** The shine across a card landing on its page. */
    internal const val GlintMillis = 520f

    /** The pressed box's content fades this quickly while its box stays. */
    internal const val BoxContentFadeMillis = 140

    /** The wipe's start plus its end: going back plays it backwards, mirrored about its middle. */
    private const val WipeMirrorMillis = 2 * WipeDelayMillis + WipeMillis

    /**
     * How much of the opened box shows [millis] into the flight, 0 to 1 (of the circle that covers
     * it): it grows from the finger as the box opens, and going back it shrinks into the same spot,
     * the opening played backwards. Going back, the pressed box under it never wiped: Kevin, 2026-12-08,
     * "animates like we clicked on it".
     */
    internal fun wipe(millis: Float, opening: Boolean): Float {
        val t = if (opening) millis else WipeMirrorMillis - millis
        return WipeEasing.transform(((t - WipeDelayMillis) / WipeMillis).coerceIn(0f, 1f))
    }

    /** The pressed box's own content: it fades as the box opens, and comes back as it closes again. */
    internal fun pressedContentAlpha(millis: Float, opening: Boolean): Float {
        val t = if (opening) millis else WipeMirrorMillis - millis
        return (1f - t / BoxContentFadeMillis).coerceIn(0f, 1f)
    }

    /** When the landing starts: 97% of the way there. */
    internal val LandAtMillis: Float = FlyDelayMillis + Fly.settleMillis(0.03f)

    /** When the glint starts: just before the landing. */
    internal val GlintAtMillis: Float = LandAtMillis - 40f

    /** The whole flight, the landing's settle and the shine included. */
    internal val FlightMillis: Int = maxOf(
        FlyDelayMillis + Fly.settleMillis(0.002f),
        LandAtMillis + Land.settleMillis(0.004f),
        GlintAtMillis + GlintMillis,
    ).roundToInt()

    /** A frame longer than this stalled: the flight counts it as one frame ([FlightTime]). */
    internal const val StallMillis = 50f
    internal const val FrameMillis = 1000f / 60f

    /**
     * The most a flight waits out stalled frames, in all: what a slow first frame takes in the
     * simulator (186 to 600 ms, 2026-12-08). The change doesn't run any longer for it: a flight that
     * waited lands as the change ends, its landing cut short if the wait was long. Running 600 ms past
     * the flight to finish it looked done long before it was, and a back in that time ran the opening
     * backwards: home came back a second late (Kevin, 2026-12-09).
     */
    internal const val StallAllowanceMillis = 600f

    /**
     * How much flight a whole back swipe is: the card follows the finger and is landing as the swipe
     * would end (a swipe lets go well before that, and the rest flies by the clock).
     */
    internal val SwipeMillis: Float = LandAtMillis

    /**
     * How long the pages take to change during a back swipe, so they follow the finger too: the
     * first half of the swipe. With the usual 150–340 ms they had swapped by a sixth of it.
     */
    private val SwipePageMillis: Int = (FlightMillis * 0.45f).roundToInt()

    /** Progress along the path [millis] into the flight. */
    internal fun flyProgress(millis: Float): Float = Fly.at(millis - FlyDelayMillis)

    private val LiftAtLanding: Float = Rise.at(LandAtMillis)

    /** How lifted a flying thing is: 0 at rest, 1 in the air, below 0 while it sinks on landing. */
    internal fun flightLift(millis: Float): Float =
        if (millis < LandAtMillis) Rise.at(millis) else LiftAtLanding * (1f - Land.at(millis - LandAtMillis))

    // Dealing the new page's pieces.

    /** The first piece starts here; each next one [DealGapMillis] later, up to [DealMax]. */
    internal const val DealStartMillis = 110f
    internal const val DealGapMillis = 32f
    internal const val DealMax = 9

    /** The order of a piece dealt after everything else (a screen's floating button). */
    const val LastDealt = DealMax

    /** A dealt piece hangs in the air this long, then lands. */
    internal const val DealHoldMillis = 40f
    internal val DealLift = 4.dp
    internal const val DealScale = 0.025f
    internal const val DealFadeMillis = 60f

    /** When the piece dealt as number [order] starts, and when it has settled. */
    internal fun dealStartMillis(order: Int): Float = DealStartMillis + order.coerceIn(0, DealMax) * DealGapMillis
    internal fun dealEndMillis(order: Int): Float = dealStartMillis(order) + DealHoldMillis + Land.settleMillis(0.004f)

    /** How lifted a dealt piece is [millis] after its start (as [flightLift]). */
    internal fun dealLift(millis: Float): Float = if (millis < DealHoldMillis) 1f else 1f - Land.at(millis - DealHoldMillis)

    /**
     * How much further a lifted box's shadow falls, for a box whose shadow is [basePx] and a lift of
     * [lift] ([liftByPx] in the air; sunk into it below 0, never past it).
     */
    internal fun shadowExtraPx(lift: Float, basePx: Float, liftByPx: Float): Float =
        if (lift >= 0f) lift * liftByPx else (basePx * lift * Sink).coerceAtLeast(-basePx)

    // Switching a screen's layout in place (a set's list and its binder page: SharedSwitch).

    /**
     * In a switch, each thing that travels takes off this much after the one above it (or before it
     * on its line), from the top: a card at a time, not all at once. Kevin picked it from the mockup
     * (2026-12-09, `binder-toggle-mockup.html`).
     */
    internal const val SwitchStaggerMillis = 24f

    /** How many steps the take-offs go to: things past it leave with the last step. */
    internal const val SwitchStaggerMax = 9

    /** When a thing that takes off [rank]th in a switch (0 first) leaves. */
    internal fun switchDelayMillis(rank: Int): Float = rank.coerceIn(0, SwitchStaggerMax) * SwitchStaggerMillis

    /**
     * A switch's change: a flight's, with room for the last thing to take off. Nothing shines in a
     * switch, so the last flight lands well inside it, and the rest absorbs a slow first frame as a
     * screen change does.
     */
    internal val SwitchMillis: Int = FlightMillis + switchDelayMillis(SwitchStaggerMax).roundToInt()

    /** The old layout's pieces fade this quickly as they drop back, each where it is... */
    internal const val DropBackFadeMillis = 150

    /** ...and shrink to [DropBackScale] in this long: as the page under a lifted card does ([DropBack]). */
    internal const val DropBackMillis = 280
    internal const val DropBackScale = 0.94f
    private val DropBackEasing = LinearOutSlowInEasing

    /** How a piece of the old layout looks [millis] into a switch: its alpha and its scale. */
    internal fun dropBackAlpha(millis: Float): Float = 1f - DropBackEasing.transform((millis / DropBackFadeMillis).coerceIn(0f, 1f))
    internal fun dropBackScale(millis: Float): Float =
        lerp(1f, DropBackScale, DropBackEasing.transform((millis / DropBackMillis).coerceIn(0f, 1f)))

    // Screens.

    private val SlideSpring = spring(dampingRatio = 0.88f, stiffness = 330f, visibilityThreshold = IntOffset.VisibilityThreshold)

    /** How far the page underneath moves while another slides over it. */
    private const val UnderShift = 0.28f

    /** The old page dropping back when something lifts off it. */
    private val DropBack: ExitTransition =
        fadeOut(tween(DropBackFadeMillis, easing = DropBackEasing)) + scaleOut(tween(DropBackMillis, easing = DropBackEasing), targetScale = DropBackScale)

    /** Back: the page behind coming forward again, and the one in front falling away. */
    private val ComeForward: EnterTransition =
        fadeIn(tween(200, delayMillis = 60, easing = LinearOutSlowInEasing)) +
            scaleIn(tween(340, delayMillis = 30, easing = LinearOutSlowInEasing), initialScale = 0.94f)
    private val FallAway: ExitTransition =
        fadeOut(tween(140, easing = LinearEasing)) + slideOutVertically(tween(220, easing = LinearOutSlowInEasing)) { (it * 0.022f).roundToInt() }

    /** Back by a swipe: the page behind comes forward, and the one in front shrinks away, with the finger. */
    private val SwipeComeForward: EnterTransition =
        fadeIn(tween(SwipePageMillis, easing = LinearEasing)) + scaleIn(tween(SwipePageMillis, easing = LinearEasing), initialScale = 0.94f)
    private val SwipeFallAway: ExitTransition =
        fadeOut(tween(SwipePageMillis, easing = LinearEasing)) + scaleOut(tween(SwipePageMillis, easing = LinearEasing), targetScale = 0.94f)

    /** By when a page leaving by a Lift or a Fade has faded away (the longest of [DropBack] and [FallAway]). */
    internal const val LeaveMillis = 280

    /** Less motion: what isn't shared fades through. */
    private val FadeIn: EnterTransition = fadeIn(tween(220, delayMillis = 80, easing = FastOutSlowInEasing))
    private val FadeOut: ExitTransition = fadeOut(tween(100, easing = LinearEasing))

    /**
     * How the screens themselves move for [change], [forward] or back, [swiping] when back is a
     * swipe the screens follow. A Lift's new page doesn't appear by itself: what travels lands on it
     * and its pieces are dealt ([arrival]).
     */
    fun screenTransform(change: ScreenChange, forward: Boolean, swiping: Boolean = false): ContentTransform = when (change) {
        ScreenChange.Fade -> FadeIn togetherWith FadeOut
        ScreenChange.Lift -> when {
            forward -> EnterTransition.None togetherWith DropBack
            swiping -> SwipeComeForward togetherWith SwipeFallAway
            else -> ComeForward togetherWith FallAway
        }
        ScreenChange.Slide -> if (forward) {
            slideInHorizontally(SlideSpring) { it } togetherWith slideOutHorizontally(SlideSpring) { -(it * UnderShift).roundToInt() }
        } else {
            // The page leaving stays on top as it slides off.
            ContentTransform(
                slideInHorizontally(SlideSpring) { -(it * UnderShift).roundToInt() },
                slideOutHorizontally(SlideSpring) { it },
                targetContentZIndex = -1f,
            )
        }
    }

    /** The black edge down a page sliding over another. */
    internal val SlideEdge = 3.dp
}
