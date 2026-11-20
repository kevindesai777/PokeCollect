package com.pixel.pokecollect.designsystem.catcheffects.effects

import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pixel.pokecollect.designsystem.catcheffects.CardGeometry
import com.pixel.pokecollect.designsystem.catcheffects.CatchEffect
import com.pixel.pokecollect.designsystem.catcheffects.EffectRun
import com.pixel.pokecollect.designsystem.catcheffects.EffectTiming
import com.pixel.pokecollect.designsystem.catcheffects.ShaderLayer
import com.pixel.pokecollect.designsystem.catcheffects.shaders.FireShader
import kotlin.random.Random

/** Fire: flowing flame tongues rise from the bottom edge, tallest round the circle, with embers. A shader. */
internal object FireEffect : CatchEffect {
    override val timing = EffectTiming(durationMs = 1100, peakMs = 440)

    override fun start(card: CardGeometry, random: Random): EffectRun = FireRun(ShaderLayer(FireShader, card, timing, random.nextFloat() * 10))
}

private class FireRun(private val flames: ShaderLayer) : EffectRun {
    override fun DrawScope.behind(ms: Float) = with(flames) { draw(ms) }
}
