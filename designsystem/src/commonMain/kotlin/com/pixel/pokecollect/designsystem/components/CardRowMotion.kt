package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.border
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation

/**
 * Where a [PokeCollectCardRow]'s card is in one frame, in dp from where it rests: its [offset],
 * where its [shadow] falls, and its tilt in degrees.
 */
@Immutable
data class CardRowPose(val offset: Offset, val shadow: Offset, val rotation: Float = 0f) {
    companion object {
        /** Still, with the row's Raised shadow. */
        val Rest = CardRowPose(Offset.Zero, Offset(RowElevation.offset.value, RowElevation.offset.value))
    }
}

/**
 * What an animation may do to a [PokeCollectCardRow]: the catch effects
 * (`rememberCatchEffectPlayer`). The row still draws itself; the motion only says, frame by frame,
 * where the card is, what colour it is, how big the circle is, and what to draw behind and over
 * the content. It can't change anything else.
 *
 * The row reads the per-frame values only in draw and layer lambdas, so a playing motion redraws
 * the row without recomposing it. [isPlaying] and [circleFilled] are read in composition: they
 * should change only when a motion starts, when it fills the circle and when it ends.
 */
@Stable
interface CardRowMotion {
    /**
     * True while it plays. In dark mode the row then gives its text a hard ink shadow: an effect's
     * fills drown out cream text.
     */
    val isPlaying: Boolean

    /** Whether the circle of a card that is [caught] shows its type's colour yet. */
    fun circleFilled(caught: Boolean): Boolean

    /** Where the card is laid out: a motion draws around the card and its circle. */
    fun onCardPlaced(coordinates: LayoutCoordinates)

    /** Where the dex circle is laid out. */
    fun onCirclePlaced(coordinates: LayoutCoordinates)

    /** The card's place, shadow and tilt in this frame. */
    fun pose(): CardRowPose

    /** The circle's scale in this frame, about its centre. */
    fun circleScale(): Offset

    /** The card's fill in this frame, or null for its own. */
    fun cardFill(): Color?

    /** True while [contentEffect] bends the content: the row then draws its content into a layer. */
    val warpsContent: Boolean

    /** The filter over the content in this frame (pixels, not dp), or null. */
    fun contentEffect(density: Float): RenderEffect?

    /** Draws behind the content, clipped to the card. */
    fun DrawScope.drawBehindContent()

    /** Draws over the content, clipped to the card. */
    fun DrawScope.drawOverContent()
}

internal val RowElevation = PokeElevation.Raised

/**
 * The card row's box: brutal()'s shadow, fill and ink border, moved, recoloured and drawn into by
 * [motion] while it plays. Without a motion it is a plain Raised box.
 *
 * An effect that bends the content (psychic) gets the content drawn into a graphics layer with its
 * filter; the fill, border and shadow stay straight.
 */
internal fun Modifier.cardRowBox(motion: CardRowMotion?, fill: Color, shape: Shape): Modifier = this
    .graphicsLayer {
        val pose = motion?.pose() ?: CardRowPose.Rest
        translationX = pose.offset.x * density
        translationY = pose.offset.y * density
        rotationZ = pose.rotation
    }
    .then(if (motion != null) Modifier.onPlaced { motion.onCardPlaced(it) } else Modifier)
    .dropShadow(shape) {
        val pose = motion?.pose() ?: CardRowPose.Rest
        radius = 0f
        offset = Offset(pose.shadow.x * density, pose.shadow.y * density)
        color = PokeColors.Ink
    }
    .border(RowElevation.border, PokeColors.Ink, shape)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val clip = Path().apply { addOutline(outline) }
        // Reading warpsContent here rebuilds this cache when a bending effect starts and ends, so
        // only then does the card hold a layer.
        val contentLayer = if (motion?.warpsContent == true) obtainGraphicsLayer() else null
        onDrawWithContent {
            drawOutline(outline, motion?.cardFill() ?: fill)
            if (motion != null) clipPath(clip) { with(motion) { drawBehindContent() } }
            val warp = if (contentLayer != null) motion?.contentEffect(density) else null
            if (contentLayer != null && warp != null) {
                contentLayer.renderEffect = warp
                contentLayer.record { this@onDrawWithContent.drawContent() }
                drawLayer(contentLayer)
            } else {
                drawContent()
            }
            if (motion != null) clipPath(clip) { with(motion) { drawOverContent() } }
        }
    }

/** For the dex circle: tells [motion] where it is, and pops or squashes it as the motion says. */
internal fun Modifier.cardRowCircle(motion: CardRowMotion?): Modifier =
    if (motion == null) {
        this
    } else {
        this
            .onPlaced { motion.onCirclePlaced(it) }
            .graphicsLayer {
                val scale = motion.circleScale()
                scaleX = scale.x
                scaleY = scale.y
            }
    }
