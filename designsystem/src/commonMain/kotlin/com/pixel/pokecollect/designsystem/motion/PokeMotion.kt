package com.pixel.pokecollect.designsystem.motion

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.geometry.Rect

/**
 * The app's motion between screens, in one place to tune: how shared things travel and how the rest
 * of a screen comes and goes. Plain and snappy (the plan's default, 2026-12-05): a firm spring with
 * almost no overshoot, and a quick fade-through around it.
 */
object PokeMotion {
    /**
     * How a shared thing's box moves and resizes. Settles in about 450 ms. Stiffness 700 (the first
     * try) covered 85% of the way in 100 ms, too quick to see on a phone.
     */
    internal val SharedBounds = BoundsTransform { _, _ ->
        spring(dampingRatio = 0.85f, stiffness = 380f, visibilityThreshold = Rect.VisibilityThreshold)
    }

    /**
     * A shared box arriving fades in on top of the leaving one, which stays solid underneath
     * ([BoxExit]) while its own content fades out ([BoxContentExit]). Fading both boxes at once let
     * the screen show through mid-flight; keeping the leaving content showed it through the arriving
     * box (both tried 2026-12-05 on the emulator).
     */
    internal val BoxEnter: EnterTransition = fadeIn(tween(durationMillis = 200, easing = LinearEasing))

    /** The leaving box doesn't fade: the arriving one, drawn above it, covers it. */
    internal val BoxExit: ExitTransition = ExitTransition.None

    /** What's inside the leaving box goes first, so the two contents never show at once. */
    internal val BoxContentExit: ExitTransition = fadeOut(tween(durationMillis = 90, easing = LinearEasing))

    /**
     * Shared text crossfades: the two copies may be cut short with "…" at different places, so the
     * leaving one can't stay under the arriving one.
     */
    internal val TextEnter: EnterTransition = fadeIn(tween(durationMillis = 150, easing = LinearEasing))

    internal val TextExit: ExitTransition = fadeOut(tween(durationMillis = 150, easing = LinearEasing))

    /**
     * A shared picture arriving fades in over most of the move, on top of the leaving one, so a dim
     * comes or goes gently.
     */
    internal val ImageEnter: EnterTransition = fadeIn(tween(durationMillis = 250, easing = LinearEasing))

    /**
     * The leaving picture stays solid underneath until the arriving one has faded in: its black frame
     * and shadow keep the moving image's edge black. Fading both let the frame go grey mid-flight, as
     * if the border came in late (Kevin on the iPhone, 2026-12-05). Then it goes, so its tighter
     * corners and smaller shadow (a thumbnail's) don't show as a double edge until the very end.
     */
    internal val ImageExit: ExitTransition = fadeOut(tween(durationMillis = 100, delayMillis = 250, easing = LinearEasing))

    /** A screen arriving, forwards or back: what isn't shared fades through. */
    val ScreenEnter: EnterTransition = fadeIn(tween(durationMillis = 220, delayMillis = 80, easing = FastOutSlowInEasing))

    /** A screen leaving. Shorter than [ScreenEnter], so the two barely overlap. */
    val ScreenExit: ExitTransition = fadeOut(tween(durationMillis = 100, easing = LinearEasing))
}
