package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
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

/** How tall a [PokeCollectProgressBar] is. */
enum class ProgressBarSize(internal val height: Dp) {
    /** A line among text: the model download on the model card. */
    Small(12.dp),

    /** The bar a card is about: the collection's progress. */
    Large(20.dp),
}

/**
 * How far along something is: a Flat pill that fills with yellow from the start, with an ink line
 * where the fill ends. [progress] runs from 0 to 1; anything outside is clamped. A screen reader
 * hears a progress bar at that percentage.
 *
 * With [sharedKey], the bar travels to the bar with the same key on the next screen, changing size
 * on the way (a Small bar on a home card becomes the Large one on its screen).
 */
@Composable
fun PokeCollectProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    size: ProgressBarSize = ProgressBarSize.Large,
    sharedKey: SharedKey? = null,
) {
    val value = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
    val border = PokeElevation.Flat.border
    Box(
        modifier
            .shared(sharedKey, SharedRole.Element)
            .fillMaxWidth()
            .height(size.height)
            .progressSemantics(value)
            .brutal(PokeColors.Surface, PokeShapes.Pill, PokeElevation.Flat)
            .padding(border)
            // The fill takes the pill's round start (and its round end when full).
            .clip(PokeShapes.Pill),
    ) {
        if (value > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(value)
                    .background(PokeColors.Primary)
                    .drawBehind {
                        if (value < 1f) {
                            // this.size: the fill's, not the bar's ProgressBarSize.
                            val x = if (layoutDirection == LayoutDirection.Rtl) 0f else this.size.width
                            drawLine(PokeColors.Ink, Offset(x, 0f), Offset(x, this.size.height), border.toPx())
                        }
                    },
            )
        }
    }
}

/**
 * Something is happening and how long it will take isn't known: a spinner, and [text] saying what
 * ("Gemma is thinking…"). The spinner is yellow where the text around it is light (a black or
 * blue card, dark mode) and black where it's dark. A screen reader hears the text and that it's
 * in progress, as one item.
 */
@Composable
fun PokeCollectSpinner(text: String, modifier: Modifier = Modifier) {
    val color = if (LocalContentColor.current.luminance() > 0.5f) PokeColors.Primary else PokeColors.Ink
    Row(
        modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), color = color, strokeWidth = 2.5.dp)
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = monoFontFamily(), fontSize = 15.sp, lineHeight = 21.sp),
        )
    }
}
