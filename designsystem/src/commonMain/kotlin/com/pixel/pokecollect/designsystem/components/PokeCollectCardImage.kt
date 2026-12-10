package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.modifier.ModifierLocalModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.designsystem.motion.FrameLook
import com.pixel.pokecollect.designsystem.motion.SharedKey
import com.pixel.pokecollect.designsystem.motion.SharedRole
import com.pixel.pokecollect.designsystem.motion.sharedPart
import com.pixel.pokecollect.designsystem.theme.LiftSlot
import com.pixel.pokecollect.designsystem.theme.ModifierLocalShadowLift
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import com.pixel.pokecollect.designsystem.theme.typeFill

/** How big a [PokeCollectCardImage] is. Its corners, elevation and the placeholder's number follow. */
enum class CardImageSize {
    /** 56 × 78 dp, Tag corners, Flat: in a set's card row, where the Dex row has its circle. */
    Thumbnail,

    /** As wide as it's given, Small corners, Raised: one pocket of the binder page. */
    Tile,

    /** As wide as it's given, Large corners, Lifted: the card page. */
    Large,
}

/**
 * A card's picture, at a card's shape (63 × 88 mm). The app loads [image]; the design system only
 * draws it, cropped to fill. Without one (still loading, no network, no picture), a placeholder:
 * the [type]'s colour with the card's [number] in mono, shrunk to fit ("TG05/TG30"). A card with no
 * type (a Trainer, an Energy) gets Normal's colour.
 *
 * [missing] dims it: a card the person doesn't have yet. The art fades toward the surface; the
 * placeholder's colour does too, and its number turns the theme's text colour so it stays readable.
 *
 * With [onClick] it's a button and sinks when pressed (a binder tile opens the card; the card page's
 * image goes full screen). [contentDescription] names it for screen readers; leave it null where the
 * text beside it already says which card it is (a card row). The number is never read out twice.
 *
 * Thumbnail has its own size; Tile and Large are as wide as [modifier] lets them be.
 *
 * With [sharedKey], the image travels to the image with the same key on the next screen or stage
 * ([SharedRole.Image]): one frame lifts off, flies and lands, turning from the other image's corners,
 * border, shadow and dim into its own, and a card landing on its page shines. A thumbnail or a tile
 * leaves its empty pocket behind until the card is back.
 */
@Composable
fun PokeCollectCardImage(
    number: String,
    type: String?,
    modifier: Modifier = Modifier,
    image: ImageBitmap? = null,
    size: CardImageSize = CardImageSize.Tile,
    missing: Boolean = false,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null,
    sharedKey: SharedKey? = null,
) {
    val spec = size.spec
    // Under the art: the surface, which shows through dimmed art and transparent corners.
    val fill = if (image != null) PokeColors.Surface else placeholderFill(type, missing, PokeColors.Surface)
    val own = FrameLook(
        corner = spec.corner,
        border = spec.elevation.border,
        shadow = spec.elevation.offset,
        fill = fill,
        artAlpha = if (missing) MissingAlpha else 1f,
        ink = placeholderInk(missing, PokeColors.OnSurface),
    )
    val part = sharedPart(sharedKey, SharedRole.Image, look = own)
    // Pressed, it sinks into its shadow, as every tappable box does. Not through pressableBox: that
    // draws a fixed frame (brutal), and this one changes as the card flies (FrameLook).
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sunk = onClick != null && pressed
    val pocketInk = PokeColors.OnSurface.copy(alpha = PocketAlpha)
    val look = { part.look(own).let { if (sunk) it.copy(shadow = 0.dp) else it } }
    val box = modifier
        // Drawn where the card sits, outside its shared copy, which is in the air.
        .then(if (size != CardImageSize.Large) Modifier.drawBehind { if (part.inFlight()) drawPocket(spec, pocketInk) } else Modifier)
        .then(part.modifier)
        .then(if (size == CardImageSize.Thumbnail) Modifier.size(spec.width, spec.width / CardAspect) else Modifier.fillMaxWidth().aspectRatio(CardAspect))
        .offset { if (sunk) spec.elevation.offset.roundToPx().let { IntOffset(it, it) } else IntOffset.Zero }
        .cardFrame(look, part::glint)
        .then(
            if (onClick != null) {
                Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            } else {
                Modifier
            },
        )
        .clearAndSetSemantics {
            if (contentDescription != null) {
                this.contentDescription = contentDescription
                if (onClick == null) role = Role.Image
            }
        }
    Box(box, contentAlignment = Alignment.Center) {
        if (image != null) {
            Image(
                image,
                contentDescription = null,
                // Per frame: in flight the dim changes with the frame.
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = look().artAlpha },
                contentScale = ContentScale.Crop,
                // Mipmaps on Skia: a 245 px wide image drawn at 56 dp would otherwise shimmer.
                filterQuality = FilterQuality.Medium,
            )
        } else {
            BasicText(
                number,
                modifier = Modifier.padding(spec.inset),
                style = TextStyle(fontFamily = monoFontFamily(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                color = { look().ink },
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = spec.maxNumberSize, stepSize = 0.5.sp),
            )
        }
    }
}

/** A Pokémon card is 63 × 88 mm. */
internal const val CardAspect = 63f / 88f

/** How much of a missing card's art or colour shows over the surface. 0.3 keeps the number at 4.5:1 in dark mode. */
internal const val MissingAlpha = 0.3f

/** The empty pocket's dashed edge: the theme's text colour, faint. */
private const val PocketAlpha = 0.45f

/** The placeholder's colour: the [type]'s (Normal's without one), faded over [surface] when [missing]. */
internal fun placeholderFill(type: String?, missing: Boolean, surface: Color): Color {
    val fill = typeFill(type ?: "normal")
    return if (missing) fill.copy(alpha = MissingAlpha).compositeOver(surface) else fill
}

/** The placeholder number's colour: ink on a type colour, the theme's text colour ([onSurface]) once faded. */
internal fun placeholderInk(missing: Boolean, onSurface: Color): Color = if (missing) onSurface else PokeColors.Ink

/** What each size draws with; the catalogue prints the same values. */
internal class CardImageSpec(
    val width: Dp,
    val corner: Dp,
    val elevation: PokeElevation,
    val inset: Dp,
    val maxNumberSize: TextUnit,
)

internal val CardImageSize.spec: CardImageSpec
    get() = when (this) {
        CardImageSize.Thumbnail -> CardImageSpec(56.dp, PokeShapes.TagCorner, PokeElevation.Flat, 4.dp, 13.sp)
        // Tile and Large have no width of their own; theirs is what the screen gives them.
        CardImageSize.Tile -> CardImageSpec(Dp.Unspecified, PokeShapes.SmallCorner, PokeElevation.Raised, 8.dp, 20.sp)
        CardImageSize.Large -> CardImageSpec(Dp.Unspecified, PokeShapes.LargeCorner, PokeElevation.Lifted, 20.dp, 40.sp)
    }

/** The slot a card left: its outline, dashed. */
private fun DrawScope.drawPocket(spec: CardImageSpec, ink: Color) {
    val stroke = 1.5.dp.toPx()
    val half = stroke / 2f
    drawRoundRect(
        color = ink,
        topLeft = Offset(half, half),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius((spec.corner.toPx() - half).coerceAtLeast(0f)),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
    )
}

/**
 * The card's box, drawn from [look] every frame (brutal()'s shadow, fill and ink border, with the
 * art cut to the corners and the border over it), so in flight its corners, border, shadow and fill
 * can change as one frame. Takes a [ModifierLocalShadowLift] like any box: lifted in flight, dealt
 * with a binder page. [glint] is the shine crossing it.
 */
private fun Modifier.cardFrame(look: () -> FrameLook, glint: () -> Float?): Modifier = this then CardFrameElement(look, glint)

private class CardFrameElement(val look: () -> FrameLook, val glint: () -> Float?) : ModifierNodeElement<CardFrameNode>() {
    override fun create() = CardFrameNode(look, glint)

    override fun update(node: CardFrameNode) {
        node.look = look
        node.glint = glint
        node.invalidateDraw()
    }

    override fun equals(other: Any?) = other is CardFrameElement && other.look === look && other.glint === glint
    override fun hashCode() = look.hashCode() * 31 + glint.hashCode()
}

private class CardFrameNode(var look: () -> FrameLook, var glint: () -> Float?) :
    Modifier.Node(), DrawModifierNode, ModifierLocalModifierNode {
    private var claimed: LiftSlot? = null

    override fun ContentDrawScope.draw() {
        val l = look()
        val corner = l.corner.toPx()
        val border = l.border.toPx()
        var shadow = l.shadow.toPx()
        val slot = ModifierLocalShadowLift.current
        if (slot != null && slot.claim(this@CardFrameNode)) {
            claimed = slot
            shadow = (shadow + slot.extraPx(shadow, density)).coerceAtLeast(0f)
        }
        val outline = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner))) }
        if (shadow > 0.01f) translate(shadow, shadow) { drawPath(outline, PokeColors.Ink) }
        drawPath(outline, l.fill)
        clipPath(outline) {
            this@draw.drawContent()
            glint()?.let { drawGlint(it) }
        }
        val half = border / 2f
        drawRoundRect(
            color = PokeColors.Ink,
            topLeft = Offset(half, half),
            size = Size(size.width - border, size.height - border),
            cornerRadius = CornerRadius((corner - half).coerceAtLeast(0f)),
            style = Stroke(border),
        )
    }

    override fun onDetach() {
        claimed?.release(this)
        claimed = null
    }
}

/**
 * Two hard-edged white stripes leaning right, crossing the card once from left to right as
 * [progress] goes from 0 to 1: a card catching the light as it lands on its page.
 */
private fun DrawScope.drawGlint(progress: Float) {
    val w = size.width
    val h = size.height
    val slant = h * 0.364f // tan 20°
    val first = 0.112f * w
    val gap = 0.064f * w
    val second = 0.04f * w
    val eased = GlintEasing.transform(progress)
    val left = lerp(-(first + gap + second + slant), w, eased)
    val color = Color.White.copy(alpha = 0.85f)
    fun stripe(x: Float, width: Float) = Path().apply {
        moveTo(x + slant, 0f)
        lineTo(x + slant + width, 0f)
        lineTo(x + width, h)
        lineTo(x, h)
        close()
    }
    drawPath(stripe(left, first), color)
    drawPath(stripe(left + first + gap, second), color)
}

private val GlintEasing = androidx.compose.animation.core.CubicBezierEasing(0.6f, 0f, 0.3f, 1f)

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
