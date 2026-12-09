package com.pixel.pokecollect.designsystem.motion

import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorizedFiniteAnimationSpec
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A spring from 0 to 1 as a function of time, the same curve as Compose's `spring(damping,
 * stiffness)` with mass 1, so the timings in [PokeMotion] read like the specs they replace. Pure, so
 * every copy of a flying thing and every dealt piece asks it the same question and gets the same answer.
 */
internal class SpringCurve(private val damping: Float, stiffness: Float) {
    private val w0 = sqrt(stiffness)

    /** Where the spring is [millis] after it starts: 0, then about 1 (a little past it if it bounces). */
    fun at(millis: Float): Float {
        if (millis <= 0f) return 0f
        val s = millis / 1000f
        return if (damping < 1f) {
            val wd = w0 * sqrt(1f - damping * damping)
            1f - exp(-damping * w0 * s) * (cos(wd * s) + damping * w0 / wd * sin(wd * s))
        } else {
            1f - exp(-w0 * s) * (1f + w0 * s)
        }
    }

    /** The last moment the spring is further than [epsilon] from 1, in ms. */
    fun settleMillis(epsilon: Float): Float {
        var millis = 3000f
        while (millis > 0f && abs(1f - at(millis)) <= epsilon) millis -= 2f
        return millis + 2f
    }
}

/**
 * Where a flying box is at progress [p] (0 at [from], 1 at [to]; past 1 while a spring overshoots):
 * its centre on a gentle curve and its size in between. The curve's control point leans toward
 * (start x, end y), so the up or down part of the move leads and the sideways part follows, like a
 * card picked up and set down. [lean] 0 is a straight line.
 */
internal fun arcRect(from: Rect, to: Rect, p: Float, lean: Float): Rect {
    val c0 = from.center
    val c1 = to.center
    val control = Offset(
        lerp((c0.x + c1.x) / 2f, c0.x, lean),
        lerp((c0.y + c1.y) / 2f, c1.y, lean),
    )
    val u = 1f - p
    val x = u * u * c0.x + 2f * u * p * control.x + p * p * c1.x
    val y = u * u * c0.y + 2f * u * p * control.y + p * p * c1.y
    val w = lerp(from.width, to.width, p)
    val h = lerp(from.height, to.height, p)
    return Rect(x - w / 2f, y - h / 2f, x + w / 2f, y + h / 2f)
}

internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * How a shared thing's bounds travel: along [arcRect] on [PokeMotion.Fly], after a short pause for
 * the lift. It lasts the whole flight, landing and shine included ([PokeMotion.FlightMillis]), so the
 * screen change stays running (and the copies stay in the overlay) until the thing has settled.
 */
internal object FlightSpec : FiniteAnimationSpec<Rect> {
    override fun <V : AnimationVector> vectorize(converter: TwoWayConverter<Rect, V>): VectorizedFiniteAnimationSpec<V> =
        VectorizedFlight()
}

private class VectorizedFlight<V : AnimationVector> : VectorizedFiniteAnimationSpec<V> {
    override fun getDurationNanos(initialValue: V, targetValue: V, initialVelocity: V): Long =
        PokeMotion.FlightMillis.toLong() * 1_000_000L

    override fun getValueFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V =
        rectAt(playTimeNanos / 1_000_000f, initialValue, targetValue)

    override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V {
        val millis = playTimeNanos / 1_000_000f
        val a = rectAt(millis - 1f, initialValue, targetValue) as AnimationVector4D
        val b = rectAt(millis, initialValue, targetValue) as AnimationVector4D
        // Per second, as Compose expects.
        @Suppress("UNCHECKED_CAST")
        return AnimationVector4D((b.v1 - a.v1) * 1000f, (b.v2 - a.v2) * 1000f, (b.v3 - a.v3) * 1000f, (b.v4 - a.v4) * 1000f) as V
    }

    private fun rectAt(millis: Float, initialValue: V, targetValue: V): V {
        val a = initialValue as AnimationVector4D
        val b = targetValue as AnimationVector4D
        val r = arcRect(Rect(a.v1, a.v2, a.v3, a.v4), Rect(b.v1, b.v2, b.v3, b.v4), PokeMotion.flyProgress(millis), PokeMotion.ArcLean)
        @Suppress("UNCHECKED_CAST")
        return AnimationVector4D(r.left, r.top, r.right, r.bottom) as V
    }
}

/**
 * How a box with an edge looks: its corners, border, shadow and colours. A shared card image draws
 * one frame in flight, changing from the other copy's look into its own, so the black edge never fades.
 */
internal data class FrameLook(
    val corner: Dp,
    val border: Dp,
    val shadow: Dp,
    val fill: Color,
    /** How much of the art shows: [MissingAlpha] for a card not had yet. */
    val artAlpha: Float,
    /** The placeholder number's colour. */
    val ink: Color,
)

/**
 * What both copies of one shared thing know about its flight: where it flies from and to (in the
 * [SharedTransitions] layout, set when the flight starts), where the finger pressed the box it
 * left, and each copy's look. One per key, kept by [SharedTransitions].
 */
internal class Flight {
    var from: Rect = Rect.Zero
    var to: Rect = Rect.Zero

    /** The arriving copy's time into the flight, in ms: the clock both copies move by. */
    var arrivingMillis: (() -> Float)? = null

    /** Where the source box was pressed, as a fraction of its size: the arriving fill wipes in from there. */
    var tap: Offset? = null

    val looks = mutableMapOf<Any, FrameLook>()

    /** The other copy's look, seen from the copy [self]. */
    fun lookOtherThan(self: Any): FrameLook? = looks.entries.firstOrNull { it.key !== self }?.value
}

internal class SharedFlights {
    private val flights = mutableMapOf<SharedKey, Flight>()
    fun of(key: SharedKey): Flight = flights.getOrPut(key) { Flight() }
}
