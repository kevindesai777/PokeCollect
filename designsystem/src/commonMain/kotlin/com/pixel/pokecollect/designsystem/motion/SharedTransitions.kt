package com.pixel.pokecollect.designsystem.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.pixel.pokecollect.designsystem.theme.PokeColors

/**
 * Names one thing that moves from one screen to another: the same key on both screens is what pairs
 * them. Make each kind of thing a data class (or a data object), so both screens build equal keys
 * from the same facts, `ChallengePart(route, Part.Title)`, and a typo is a compile error.
 */
interface SharedKey

/** The [SharedTransitions] in charge; null when there is none or it's off. */
private val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** What is appearing or leaving around this content: the screen's change, then any stages inside it. */
private val LocalSharedVisibilityScopes = compositionLocalOf<List<AnimatedVisibilityScope>> { emptyList() }

/**
 * Where shared things can travel: once around the app's screens, or around a catalogue demo. With
 * [enabled] false (the phone asks for less motion) nothing travels: every shared key does nothing.
 * The layout stays either way, so turning it off doesn't rebuild what's inside.
 */
@Composable
fun SharedTransitions(enabled: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SharedTransitionLayout(modifier) {
        CompositionLocalProvider(LocalSharedTransitionScope provides if (enabled) this else null, content = content)
    }
}

/**
 * Says what is appearing or leaving around [content]: a screen's navigation transition (the app
 * provides it once for every screen) or a [SharedStage]. A shared thing travels when one copy is
 * leaving and the other arriving. Stages nest inside screens (a card's page inside a set's screen),
 * so each keeps the ones around it: see [currentVisibility].
 */
@Composable
fun SharedVisibility(scope: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    val outer = LocalSharedVisibilityScopes.current
    val scopes = remember(outer, scope) { outer + scope }
    CompositionLocalProvider(LocalSharedVisibilityScopes provides scopes, content = content)
}

/**
 * The change a shared thing here travels with: the innermost one that's running, else the innermost.
 * A set's title is inside the set screen's stage, but it travels with the screen's change from home;
 * a card's image travels with the stage's change into its page. Without this the stage, idle while
 * the screen changes, hid the screen's change and the title didn't travel.
 */
@Composable
private fun currentVisibility(): AnimatedVisibilityScope? {
    val scopes = LocalSharedVisibilityScopes.current
    return scopes.lastOrNull { it.transition.currentState != it.transition.targetState } ?: scopes.lastOrNull()
}

/**
 * Swaps [content] for each [targetState] with shared things travelling between the old and the new,
 * like a screen change that isn't navigation: a card opening into its page. What isn't shared fades
 * through, as between screens.
 */
@Composable
fun <S> SharedStage(targetState: S, modifier: Modifier = Modifier, content: @Composable (S) -> Unit) {
    // Its own page colour: mid-fade neither stage is opaque, and what's behind may not be the page.
    AnimatedContent(
        targetState = targetState,
        modifier = modifier.background(PokeColors.Background),
        transitionSpec = { PokeMotion.ScreenEnter togetherWith PokeMotion.ScreenExit },
        label = "SharedStage",
    ) { state ->
        SharedVisibility(this) { content(state) }
    }
}

/**
 * How a shared thing travels. Each design-system component has one, and puts it right after the
 * caller's modifier, so both copies of a pair are built the same way (a different modifier order on
 * the two screens makes the thing jump).
 */
internal enum class SharedRole {
    /**
     * A box that becomes another box: a card that opens into a screen's card. The box moves and
     * resizes, its border and shadow with it, while the old content fades out and the new fades in.
     */
    Box,

    /** The same thing on both screens, a tag or a bar: only the arriving copy is drawn, moving and resizing. */
    Element,

    /**
     * The same picture, looking different on each side: a card's art dimmed in a list (not had yet),
     * full on its page. Both copies are drawn while they move: the leaving one solid underneath, the
     * arriving one fading in on top, so the dim changes smoothly and the frame stays black. As an
     * [Element] the big image dimmed at once before shrinking (2026-12-05).
     */
    Image,

    /** Text that changes size: laid out at its own size and scaled, so it never rewraps; the two crossfade. */
    Text,
}

/**
 * Makes this the copy of [key] on this screen, travelling as [role]. Does nothing without a key, a
 * [SharedTransitions] that's on, or a [SharedVisibility]: catalogue pages, previews and tests.
 */
@Composable
internal fun Modifier.shared(key: SharedKey?, role: SharedRole): Modifier {
    if (key == null) return this
    val transitions = LocalSharedTransitionScope.current ?: return this
    val visibility = currentVisibility() ?: return this
    with(transitions) {
        val state = rememberSharedContentState(key)
        return when (role) {
            SharedRole.Box -> this@shared.sharedBounds(
                state,
                visibility,
                enter = PokeMotion.BoxEnter,
                exit = PokeMotion.BoxExit,
                boundsTransform = PokeMotion.SharedBounds,
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            )
            SharedRole.Element -> this@shared.sharedElement(state, visibility, boundsTransform = PokeMotion.SharedBounds)
            SharedRole.Image -> this@shared.sharedBounds(
                state,
                visibility,
                enter = PokeMotion.ImageEnter,
                exit = PokeMotion.ImageExit,
                boundsTransform = PokeMotion.SharedBounds,
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            )
            SharedRole.Text -> this@shared.sharedBounds(
                state,
                visibility,
                enter = PokeMotion.TextEnter,
                exit = PokeMotion.TextExit,
                boundsTransform = PokeMotion.SharedBounds,
                // By height: a title cut short with "…" on one screen is narrower than its text.
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillHeight, Alignment.CenterStart),
            )
        }
    }
}

/**
 * The content of a [SharedRole.Box]'s copy of [key]: when its screen leaves, it fades out quickly
 * while the box stays, under the arriving box fading in. Put it on what's inside the box, not the box.
 */
@Composable
internal fun Modifier.sharedBoxContent(key: SharedKey?): Modifier {
    if (key == null || LocalSharedTransitionScope.current == null) return this
    val visibility = currentVisibility() ?: return this
    return with(visibility) { this@sharedBoxContent.animateEnterExit(EnterTransition.None, PokeMotion.BoxContentExit) }
}

/**
 * A screen's own text (a title) as the copy of [key]: it grows or shrinks into the other copy
 * without rewrapping. Put it on the `Text` itself, after anything that places it, and keep the text
 * as wide as its words (no `fillMaxWidth`), or the scaling reads the empty space as text.
 */
@Composable
fun Modifier.sharedText(key: SharedKey?): Modifier = shared(key, SharedRole.Text)
