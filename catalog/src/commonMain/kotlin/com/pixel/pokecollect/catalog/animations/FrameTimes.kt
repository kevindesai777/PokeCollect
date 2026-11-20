package com.pixel.pokecollect.catalog.animations

import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * One frame drawn while an effect played: the time since the frame before it, and whether it came
 * late (more than one and a half refreshes, so the screen showed the frame before it again).
 *
 * The phones measured more: Android's FrameMetrics gives each frame's own cost and GPU time. A
 * browser gives a page only its frame clock, so this is what iOS measured with in the app.
 */
internal data class FrameTime(val ms: Float, val late: Boolean)

/** Collects the times between frames from [start] to [stop], from the composition's frame clock. */
internal class FrameClockRecorder(private val scope: CoroutineScope, private val refreshMs: Float) {
    private val intervals = mutableListOf<Float>()
    private var job: Job? = null

    fun start() {
        intervals.clear()
        job = scope.launch {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                intervals += (now - last) / 1_000_000f
                last = now
            }
        }
    }

    suspend fun stop(): List<FrameTime> {
        job?.cancelAndJoin()
        job = null
        return intervals.map { FrameTime(it, late = it > refreshMs * 1.5f) }
    }
}

/** The display's refresh period, ms: the median time between [frames] frames while nothing plays. */
internal suspend fun refreshPeriod(frames: Int = 30): Float {
    var last = withFrameNanos { it }
    val intervals = List(frames) {
        val now = withFrameNanos { it }
        ((now - last) / 1_000_000f).also { last = now }
    }
    return intervals.sorted()[frames / 2]
}

/** Percentiles over a set of frames: what the table shows for each type. */
internal data class FrameStats(val frames: Int, val p50: Float, val p90: Float, val max: Float, val late: Int)

internal fun frameStats(frames: List<FrameTime>): FrameStats {
    if (frames.isEmpty()) return FrameStats(0, 0f, 0f, 0f, 0)
    val ms = frames.map { it.ms }.sorted()
    return FrameStats(
        frames = frames.size,
        p50 = ms.percentile(0.5),
        p90 = ms.percentile(0.9),
        max = ms.last(),
        late = frames.count { it.late },
    )
}

/** Nearest rank: the smallest value with at least [p] of the values at or below it. */
private fun List<Float>.percentile(p: Double): Float = this[(ceil(p * size).toInt()).coerceIn(1, size) - 1]

/**
 * One type measured: its first play, kept apart because that is where one-off costs land (code
 * compiled, shaders built), and the plays after it.
 */
internal data class TypeMeasurement(val type: String, val plays: Int, val first: FrameStats, val rest: FrameStats) {
    /** One line for the browser console, so a run can be copied out whole. */
    fun logLine(): String = buildString {
        append("EffectMeasure ").append(type)
        append(" | play 1: ").append(first.frames).append(" frames, ").append(first.late).append(" late")
        append(", p50 ").append(first.p50.ms()).append(", max ").append(first.max.ms())
        append(" | plays 2-").append(plays).append(": ").append(rest.frames).append(" frames, ").append(rest.late).append(" late")
        append(", p50 ").append(rest.p50.ms()).append(", p90 ").append(rest.p90.ms()).append(", max ").append(rest.max.ms())
    }
}

/** One decimal, without a platform formatter. */
internal fun Float.oneDecimal(): String {
    val tenths = (this * 10).roundToInt()
    return "${tenths / 10}.${tenths % 10}"
}

private fun Float.ms() = oneDecimal() + " ms"
