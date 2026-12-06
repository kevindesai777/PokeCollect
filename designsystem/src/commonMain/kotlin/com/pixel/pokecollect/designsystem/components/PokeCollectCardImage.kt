package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.designsystem.motion.SharedKey
import com.pixel.pokecollect.designsystem.motion.SharedRole
import com.pixel.pokecollect.designsystem.motion.shared
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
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
 * With [sharedKey], the image travels to the image with the same key on the next screen or stage,
 * changing size on the way (a row's thumbnail becomes the card page's Large image).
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
    val box = modifier
        .shared(sharedKey, SharedRole.Element)
        .then(if (size == CardImageSize.Thumbnail) Modifier.size(spec.width, spec.width / CardAspect) else Modifier.fillMaxWidth().aspectRatio(CardAspect))
        .let {
            if (onClick != null) {
                it.pressableBox(fill, spec.shape, spec.elevation, enabled = true, onClick)
            } else {
                it.brutal(fill, spec.shape, spec.elevation)
            }
        }
        // The art is cut to the corners; brutal()'s border is drawn over it.
        .clip(spec.shape)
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
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = if (missing) MissingAlpha else 1f,
                // Mipmaps on Skia: a 245 px wide image drawn at 56 dp would otherwise shimmer.
                filterQuality = FilterQuality.Medium,
            )
        } else {
            BasicText(
                number,
                modifier = Modifier.padding(spec.inset),
                style = TextStyle(
                    fontFamily = monoFontFamily(),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = placeholderInk(missing, PokeColors.OnSurface),
                ),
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
    val shape: Shape,
    val elevation: PokeElevation,
    val inset: Dp,
    val maxNumberSize: TextUnit,
)

internal val CardImageSize.spec: CardImageSpec
    get() = when (this) {
        CardImageSize.Thumbnail -> CardImageSpec(56.dp, PokeShapes.Tag, PokeElevation.Flat, 4.dp, 13.sp)
        // Tile and Large have no width of their own; theirs is what the screen gives them.
        CardImageSize.Tile -> CardImageSpec(Dp.Unspecified, PokeShapes.Small, PokeElevation.Raised, 8.dp, 20.sp)
        CardImageSize.Large -> CardImageSpec(Dp.Unspecified, PokeShapes.Large, PokeElevation.Lifted, 20.dp, 40.sp)
    }
