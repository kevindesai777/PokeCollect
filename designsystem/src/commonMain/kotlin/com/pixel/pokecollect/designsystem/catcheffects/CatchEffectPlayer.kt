package com.pixel.pokecollect.designsystem.catcheffects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.components.CardRowMotion
import kotlin.random.Random

/**
 * Plays one card's catch effect. There is one per row, kept per card id. It is the card
 * row's [CardRowMotion]: the row draws itself and asks the player, frame by frame, where the
 * card is and what to draw. Everything that changes every frame is read only inside draw and layer
 * lambdas, so a playing effect never recomposes the row; the row recomposes when the effect starts,
 * when the circle fills, and when it ends.
 */
@Stable
internal class CatchEffectPlayer(caught: Boolean) : CardRowMotion {
    /** The caught value last acted on. A change from false to true is a catch. */
    private var settledCaught by mutableStateOf(caught)

    /** This card's effect if it would play now (switch on, type built), set on every composition. */
    internal var available: CatchEffect? = null

    private var effect: CatchEffect? by mutableStateOf(null)
    private var run: EffectRun? by mutableStateOf(null)
    private var ms by mutableFloatStateOf(0f)

    private var cardCoordinates: LayoutCoordinates? = null
    private var circleCoordinates: LayoutCoordinates? = null

    override fun onCardPlaced(coordinates: LayoutCoordinates) {
        cardCoordinates = coordinates
    }

    override fun onCirclePlaced(coordinates: LayoutCoordinates) {
        circleCoordinates = coordinates
    }

    /** True while an effect plays. */
    override val isPlaying: Boolean get() = run != null

    // Recomputed every frame, but only tells readers when it flips: once per catch.
    private val beforeFill by derivedStateOf {
        val e = effect
        val r = run
        e != null && r != null && !r.circleFilled(ms, e.timing)
    }

    /**
     * Whether the dex circle of a card that is [caught] shows its colour. A card ticked this very
     * frame doesn't yet: its effect starts on the next frame and fills the circle at its peak.
     */
    override fun circleFilled(caught: Boolean): Boolean {
        if (!caught) return false
        val justTicked = !settledCaught && available != null
        return !justTicked && !beforeFill
    }

    /**
     * Acts on [caught]: plays [effect] if the card was just ticked. Suspends while it plays. Time
     * comes from [clock] when there is one (the catalogue's gallery), else it is real time.
     */
    suspend fun settle(caught: Boolean, effect: CatchEffect?, density: Density, clock: EffectClock? = null) {
        val wasCaught = settledCaught
        settledCaught = caught
        if (caught && !wasCaught && effect != null) play(effect, density, clock)
    }

    private suspend fun play(effect: CatchEffect, density: Density, clock: EffectClock?) {
        val card = geometry(density) ?: return
        val run = effect.start(card, Random(Random.nextInt()))
        val scale = animatorDurationScale()
        this.effect = effect
        this.run = run
        ms = clock?.advance(0f, 0f) ?: 0f
        try {
            var last = withFrameNanos { it }
            while (ms < effect.timing.endMs) {
                val now = withFrameNanos { it }
                val elapsed = (now - last) / 1_000_000f / scale
                last = now
                ms = clock?.advance(ms, elapsed) ?: (ms + elapsed)
            }
        } finally {
            // Also runs when the card is un-ticked mid-effect or scrolls away.
            this.run = null
            this.effect = null
            ms = 0f
        }
    }

    private fun geometry(density: Density): CardGeometry? {
        val card = cardCoordinates?.takeIf { it.isAttached } ?: return null
        val circle = circleCoordinates?.takeIf { it.isAttached } ?: return null
        val topLeft = card.localPositionOf(circle, Offset.Zero)
        val d = density.density
        return CardGeometry(
            size = Size(card.size.width / d, card.size.height / d),
            circleCenter = Offset((topLeft.x + circle.size.width / 2f) / d, (topLeft.y + circle.size.height / 2f) / d),
            circleRadius = circle.size.width / 2f / d,
        )
    }

    override fun pose(): CardPose {
        val e = effect ?: return CardPose.Rest
        val r = run ?: return CardPose.Rest
        return cardPose(e.motion, e.timing, r, ms)
    }

    override fun circleScale(): Offset {
        val e = effect ?: return Offset(1f, 1f)
        val r = run ?: return Offset(1f, 1f)
        return r.circleScale(ms, e.timing)
    }

    override fun cardFill(): Color? = run?.cardFill(ms)

    /** True while a run that bends the card's content plays. */
    override val warpsContent: Boolean get() = run?.warpsContent == true

    override fun contentEffect(density: Float): RenderEffect? = run?.contentEffect(ms, density)

    override fun DrawScope.drawBehindContent() {
        val r = run ?: return
        val t = ms
        inDp { with(r) { behind(t) } }
    }

    override fun DrawScope.drawOverContent() {
        val r = run ?: return
        val t = ms
        inDp { with(r) { inFront(t) } }
    }
}

/** Effects draw in dp, so the canvas is scaled by the density first. */
private inline fun DrawScope.inDp(crossinline block: DrawScope.() -> Unit) {
    val d = density
    withTransform({ scale(d, d, Offset.Zero) }) { block() }
}

/**
 * The catch effect for one card's [PokeCollectCardRow][com.pixel.pokecollect.designsystem.components.PokeCollectCardRow]:
 * pass it as the row's motion. Ticking the card while the row is on screen plays the effect for
 * its type ([type1], or [type2] when the first is Normal); a card that is already caught when the
 * row appears never plays (scrolling, filters, launch). Plays only where [LocalCatchEffects] is on.
 */
@Composable
fun rememberCatchEffectPlayer(pokemonId: Int, caught: Boolean, type1: String, type2: String?): CardRowMotion {
    val player = remember(pokemonId) { CatchEffectPlayer(caught) }
    val effect = if (LocalCatchEffects.current) catchEffectFor(effectTypeFor(type1, type2)) else null
    player.available = effect
    val density = LocalDensity.current
    val clock = LocalEffectClock.current
    // Restarts on every change of caught; un-ticking cancels a playing effect.
    LaunchedEffect(player, caught) { player.settle(caught, effect, density, clock) }
    return player
}
