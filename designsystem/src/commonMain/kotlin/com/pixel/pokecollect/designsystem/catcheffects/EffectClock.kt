package com.pixel.pokecollect.designsystem.catcheffects

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.currentCoroutineContext

/**
 * Where a playing effect's time comes from when it isn't real time: the catalogue's Catch effects
 * page slows effects down. The app provides no clock, so its effects play in real time, slowed
 * only by the animator duration scale.
 */
@Stable
class EffectClock {
    /** 1 is real time; 0.25 plays at a quarter of the speed. */
    var speed by mutableFloatStateOf(1f)

    /** The time an effect shows next, given the time it showed and the real ms since that frame. */
    internal fun advance(ms: Float, elapsedMs: Float): Float = ms + elapsedMs * speed
}

/** The clock effects below it play by, or null for real time. */
val LocalEffectClock = staticCompositionLocalOf<EffectClock?> { null }

/**
 * Developer options' animator duration scale: effects slow down with it, which is free slow motion.
 * 0 (animations off) never reaches an effect, since reduced motion turns effects off.
 */
internal suspend fun animatorDurationScale(): Float =
    currentCoroutineContext()[MotionDurationScale]?.scaleFactor?.takeIf { it > 0f } ?: 1f
