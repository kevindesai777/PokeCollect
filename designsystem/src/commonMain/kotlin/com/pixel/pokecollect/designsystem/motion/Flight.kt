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
 * An animation's time with every frame that stalls counted as one frame. Compose runs animations by
 * the clock, so a slow first frame (a new screen composing, the GPU compiling what it draws first)
 * used to eat the flight: after a 475 ms frame the card was already landing when it first appeared,
 * while its title, whose animation started after the stall, flew in late (2026-12-08). Now each
 * waits, up to [PokeMotion.StallAllowanceMillis] in all, so the trip always plays; the change doesn't
 * run longer, so a long wait cuts the landing short.
 *
 * Fed one animation's play time, in ms: each animation keeps its own. Their times don't share a start: an
 * animation added to a running change (a row that appears once the set has loaded) starts its time
 * when it's added. One time fed by several of them took the late ones for time going backwards: the
 * title stood still, and the rows were dealt half a second late. An animation's first frame is never a stall: a card's
 * bounds re-aimed mid-flight (the list scrolled) start a new animation part way through the change.
 */
internal class FlightTime {
    private var last = Float.NaN
    private var lag = 0f

    /** The time at [playMillis], which counts any stall since the last call. */
    fun of(playMillis: Float): Float {
        if (last.isNaN()) {
            last = playMillis
        } else if (playMillis > last) {
            val gap = playMillis - last
            if (gap > PokeMotion.StallMillis) {
                lag = (lag + gap - PokeMotion.FrameMillis).coerceAtMost(PokeMotion.StallAllowanceMillis)
            }
            last = playMillis
        }
        return peek(playMillis)
    }

    /** The time at [playMillis] as things stand, without counting a stall. */
    fun peek(playMillis: Float): Float = (playMillis - lag).coerceAtLeast(0f)
}

/**
 * A change's timeline (0 to 1 over [length] ms) as its time, in ms: by the clock with stalls left out
 * ([FlightTime]); during a back swipe, by the finger (the timeline is then the swipe's progress, and a
 * whole swipe is [PokeMotion.SwipeMillis] of flight); and once the finger lets go, by the clock again
 * from where it was. Before, a swipe ran the flight by the timeline's clock, so the card had landed
 * by 30% of the swipe (Pixel 8, 2026-12-09).
 */
internal class FlightTimeline(private val length: Float = PokeMotion.FlightMillis.toFloat()) {
    private val time = FlightTime()
    private var swipedTo = Float.NaN
    private var letGoAt = Float.NaN
    private var letGoMillis = 0f

    fun millis(timeline: Float, swiping: Boolean): Float {
        if (swiping) {
            swipedTo = timeline
            letGoAt = Float.NaN
            return timeline * PokeMotion.SwipeMillis
        }
        if (!swipedTo.isNaN()) {
            letGoAt = swipedTo
            letGoMillis = swipedTo * PokeMotion.SwipeMillis
            swipedTo = Float.NaN
        }
        if (!letGoAt.isNaN()) return letGoMillis + (timeline - letGoAt) * length
        return time.of(timeline * length)
    }
}

/**
 * How a shared thing's bounds travel: along [arcRect] on [PokeMotion.Fly], after a short pause for
 * the lift, by the arriving copy's flight time ([Flight.arrivingMillis]), the clock its pose, wipe and
 * shine keep too, swipes included. It lasts as long as the arriving copy's change
 * ([Flight.lengthMillis]: the whole flight, landing and shine included), so the change stays running
 * (and the copies stay in the overlay) until the thing has settled.
 *
 * Compose updates a transition's own animations before its child transitions', and each copy's
 * bounds run on a child of its screen's transition, so the arriving copy's timeline is this frame's.
 */
internal class FlightSpec(private val flight: Flight) : FiniteAnimationSpec<Rect> {
    override fun <V : AnimationVector> vectorize(converter: TwoWayConverter<Rect, V>): VectorizedFiniteAnimationSpec<V> =
        VectorizedFlight(flight)
}

/**
 * One bounds animation: Compose makes one each time it starts or changes target. It keeps the clock
 * of the copy arriving when it started. A card turned back mid-flight (closed again in a
 * [SharedStage]) starts a new animation, from wherever this one is, toward its old place; Compose
 * keeps this one going as that one's start. On the new flight's clock this one jumped back to its own
 * start, and the card with it (2026-12-09), so once another copy's clock takes over, this one goes on
 * by its own time from where it was.
 */
private class VectorizedFlight<V : AnimationVector>(private val flight: Flight) : VectorizedFiniteAnimationSpec<V> {
    private val clock = flight.arrivingMillis
    private val time = FlightTime()
    private var lastMillis = Float.NaN
    private var lastPlay = 0f

    private val live: Boolean get() = clock != null && flight.arrivingMillis === clock

    /** Flight time at [playMillis]; [frame] false for a question that isn't a frame (a velocity). */
    private fun millis(playMillis: Float, frame: Boolean): Float {
        val clock = clock
        if (clock != null && live) {
            val millis = clock()
            if (frame) {
                lastMillis = millis
                lastPlay = playMillis
            }
            return millis
        }
        if (lastMillis.isNaN()) return if (frame) time.of(playMillis) else time.peek(playMillis)
        return lastMillis + (playMillis - lastPlay)
    }

    override fun getDurationNanos(initialValue: V, targetValue: V, initialVelocity: V): Long =
        flight.lengthMillis.toLong() * 1_000_000L

    override fun getValueFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V {
        if (live) {
            // Where it really flies from and to, for its tilt, tip and shine: a card turned back flies
            // from where it was, not from its other copy's place.
            flight.from = rect(initialValue)
            flight.to = rect(targetValue)
        }
        return rectAt(millis(playTimeNanos / 1_000_000f, frame = true), initialValue, targetValue)
    }

    override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V {
        // Not a frame (Compose also asks for the end velocity): don't count it as time passing.
        val millis = millis(playTimeNanos / 1_000_000f, frame = false)
        val a = rectAt(millis - 1f, initialValue, targetValue) as AnimationVector4D
        val b = rectAt(millis, initialValue, targetValue) as AnimationVector4D
        // Per second, as Compose expects.
        @Suppress("UNCHECKED_CAST")
        return AnimationVector4D((b.v1 - a.v1) * 1000f, (b.v2 - a.v2) * 1000f, (b.v3 - a.v3) * 1000f, (b.v4 - a.v4) * 1000f) as V
    }

    private fun rect(v: V): Rect {
        val r = v as AnimationVector4D
        return Rect(r.v1, r.v2, r.v3, r.v4)
    }

    private fun rectAt(millis: Float, initialValue: V, targetValue: V): V {
        val r = arcRect(rect(initialValue), rect(targetValue), PokeMotion.flyProgress(millis), PokeMotion.ArcLean)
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

    /** The arriving copy's time into the flight, in ms: the clock both copies and the bounds move by. */
    var arrivingMillis: (() -> Float)? = null

    /**
     * How long the arriving copy's change runs, in ms: the bounds keep moving that long. Longer in a
     * switch ([PokeMotion.SwitchMillis]), where the last thing takes off a moment after the first.
     */
    var lengthMillis: Int = PokeMotion.FlightMillis

    /** How this thing's bounds travel, by [arrivingMillis]. */
    val spec = FlightSpec(this)

    /** Where the source box was pressed, as a fraction of its size: the arriving fill wipes in from there. */
    var tap: Offset? = null

    val looks = mutableMapOf<Any, FrameLook>()

    /** The other copy's look, seen from the copy [self]. */
    fun lookOtherThan(self: Any): FrameLook? = looks.entries.firstOrNull { it.key !== self }?.value
}

/**
 * Which of [flights] (those of one switch) [flight] is from the top: rows top to bottom, a line's
 * things left to right, by where each flies from. Read while drawing, once the flights have started
 * (before that every thing is still on the page, so its place in the queue doesn't show).
 */
internal fun takeOffRank(flight: Flight, flights: Collection<Flight>): Int = flights.count { other ->
    val dy = other.from.top - flight.from.top
    other !== flight && (dy < -LineSlop || (abs(dy) <= LineSlop && other.from.left < flight.from.left))
}

/** How far apart two tops can be, in px, and still be one line of a grid. */
private const val LineSlop = 1f

/**
 * Each shared thing's [Flight], kept while a copy of it is composed ([hold]). Kept for good, every card
 * ever opened stayed for the rest of the session.
 */
internal class SharedFlights {
    private class Held(val flight: Flight, var copies: Int)

    private val flights = mutableMapOf<SharedKey, Held>()

    fun of(key: SharedKey): Flight = flights.getOrPut(key) { Held(Flight(), 0) }.flight

    /** A copy of [key] flying by [flight] is composed: keep it. */
    fun hold(key: SharedKey, flight: Flight) {
        val held = flights[key]
        if (held != null && held.flight === flight) held.copies++ else flights[key] = Held(flight, 1)
    }

    /** That copy has gone: the flight goes with the last one. */
    fun release(key: SharedKey, flight: Flight) {
        val held = flights[key] ?: return
        if (held.flight === flight && --held.copies <= 0) flights.remove(key)
    }

    /** How many things have a flight now. */
    val size: Int get() = flights.size
}
