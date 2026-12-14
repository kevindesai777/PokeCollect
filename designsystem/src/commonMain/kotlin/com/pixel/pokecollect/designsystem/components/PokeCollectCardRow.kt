package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.designsystem.motion.SharedKey
import com.pixel.pokecollect.designsystem.motion.SharedRole
import com.pixel.pokecollect.designsystem.motion.shared
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.inside
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import com.pixel.pokecollect.designsystem.theme.typeFill
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pixel art for a card: [bitmap], and the box of its visible pixels, which is what's drawn
 * (classic sprites carry lots of transparent padding). The app loads them; the design system only
 * draws them, and its catalogue never shows one.
 */
class Sprite(val bitmap: ImageBitmap, val contentOffset: IntOffset, val contentSize: IntSize)

/** A card's number as the app writes it: `#025`, `#1025`. */
fun dexLabel(number: Int): String = "#" + number.toString().padStart(3, '0')

/**
 * One card in the collection: its dex circle, name, generation and type tags, and a tick box. The
 * whole row is the checkbox: tapping anywhere ticks it, and a screen reader hears one checkbox
 * named by the row's text.
 *
 * With a [sprite], the circle shows it and the number moves next to the name. [types] are one or
 * two type names; the first fills the circle once the card is [caught]. A [motion] (the catch
 * effects, `rememberCatchEffectPlayer`) may move and draw on the row while it plays.
 */
@Composable
fun PokeCollectCardRow(
    name: String,
    number: Int,
    generation: Int,
    types: List<String>,
    caught: Boolean,
    onCaughtChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    sprite: Sprite? = null,
    motion: CardRowMotion? = null,
) {
    val muted = PokeColors.OnSurfaceVariant
    val textShadow = cardRowTextShadow(motion)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .cardRowBox(motion, PokeColors.Surface, PokeShapes.Medium)
            // The ripple is drawn on the whole rectangle; this keeps it inside the card's border.
            .clip(PokeShapes.Medium.inside(RowElevation.border))
            .toggleable(caught, role = Role.Checkbox, onValueChange = onCaughtChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DexCircle(
            number,
            sprite,
            fill = if (motion?.circleFilled(caught) ?: caught) typeFill(types.firstOrNull() ?: "normal") else null,
            modifier = Modifier.cardRowCircle(motion),
            textShadow = textShadow,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall.copy(shadow = textShadow), color = PokeColors.OnSurface)
                if (sprite != null) {
                    Text(dexLabel(number), style = NumberStyle, color = muted)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Gen $generation",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp, shadow = textShadow),
                    color = muted,
                )
                types.forEach { PokeCollectTypeTag(it) }
            }
        }
        PokeCollectCheckbox(caught, onCheckedChange = null)
    }
}

/**
 * One version in a set's [PokeCollectCardRow]: its sleeve's [label] ("Reverse", "Poké") and
 * [foil], whether it's [ticked], and what ticking it does.
 */
class VersionTick(val label: String, val foil: SleeveFoil, val ticked: Boolean, val onTickedChange: (Boolean) -> Unit)

/**
 * One card of a set: its thumbnail, name, "number · rarity" in mono (the number as printed,
 * "063/088"), and a [PokeCollectVersionSleeve] for each of its [versions], on one line. The sleeves
 * tick; tapping anywhere else on the row is [onClick] (the card page). A screen reader hears a
 * button named by the row's text, then each sleeve as a checkbox.
 *
 * Four versions, the most any card has (Prismatic Evolutions), fit on one line from a 360 dp
 * screen up; more would wrap. The sleeves' labels are one size and sit on one baseline; a longer
 * label ("Shadowless") widens its sleeve's column.
 *
 * The thumbnail stands where the Dex row has its circle, and is as wide: a [PokeCollectCardImage]
 * of [image], or the placeholder in [type]'s colour without one. It's dimmed until a version is
 * ticked. A [motion] (the catch effects, `rememberCatchEffectPlayer(cardId, ticks, …)`) plays on
 * the row as on the Dex row, and the thumbnail is what it pops and fills.
 */
@Composable
fun PokeCollectCardRow(
    name: String,
    number: String,
    rarity: String?,
    type: String?,
    versions: List<VersionTick>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    image: ImageBitmap? = null,
    motion: CardRowMotion? = null,
    /** What of the row travels into the card's page: its thumbnail, name and number. */
    sharedKeys: CardRowSharedKeys? = null,
) {
    SetCardRow(name, number, rarity, type, versions.any { it.ticked }, onClick, modifier, image, motion, sharedKeys) { textShadow ->
        // The sleeves' labels get the same shadow as the row's text while an effect plays.
        CompositionLocalProvider(LocalRowTextShadow provides textShadow) {
            FlowRow(
                Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(SleeveGap),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                versions.forEach { PokeCollectVersionSleeve(it.label, it.foil, it.ticked, it.onTickedChange) }
            }
        }
    }
}

/**
 * One card of a set, counted once whatever its version (a set challenge's Set level): its
 * thumbnail, name, "number · rarity" in mono, and one tick box, as on the Dex row. The box ticks;
 * tapping anywhere else on the row is [onClick] (the card page). A screen reader hears a button
 * named by the row's text, then a checkbox named by the card.
 *
 * The thumbnail is dimmed until the card is [caught]. A [motion] plays as on the other rows:
 * `rememberCatchEffectPlayer(cardId, if (caught) 1 else 0, …)`.
 */
@Composable
fun PokeCollectCardRow(
    name: String,
    number: String,
    rarity: String?,
    type: String?,
    caught: Boolean,
    onCaughtChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    image: ImageBitmap? = null,
    motion: CardRowMotion? = null,
    /** What of the row travels into the card's page: its thumbnail, name and number. */
    sharedKeys: CardRowSharedKeys? = null,
) {
    SetCardRow(
        name, number, rarity, type, caught, onClick, modifier, image, motion, sharedKeys,
        tickBox = { PokeCollectCheckbox(caught, onCaughtChange, Modifier.semantics { contentDescription = name }) },
    )
}

/**
 * What of a set's card row travels into the card's page, each as the [SharedKey] the page gives its
 * copy: the thumbnail (an image), the name and the "number · rarity" line (text, which grows without
 * rewrapping). Null leaves that part where it is.
 */
class CardRowSharedKeys(val image: SharedKey? = null, val name: SharedKey? = null, val number: SharedKey? = null)

/** A set's row: the thumbnail, the name and number, then [below] (the sleeves) or a [tickBox] at the end. */
@Composable
private fun SetCardRow(
    name: String,
    number: String,
    rarity: String?,
    type: String?,
    caught: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    image: ImageBitmap?,
    motion: CardRowMotion?,
    sharedKeys: CardRowSharedKeys?,
    tickBox: (@Composable () -> Unit)? = null,
    below: @Composable (textShadow: Shadow?) -> Unit = {},
) {
    val muted = PokeColors.OnSurfaceVariant
    val textShadow = cardRowTextShadow(motion)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .cardRowBox(motion, PokeColors.Surface, PokeShapes.Medium)
            .clip(PokeShapes.Medium.inside(RowElevation.border))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = RowPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        PokeCollectCardImage(
            number = number,
            type = type,
            modifier = Modifier.cardRowCircle(motion),
            image = image,
            size = CardImageSize.Thumbnail,
            missing = !(motion?.circleFilled(caught) ?: caught),
            sharedKey = sharedKeys?.image,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.titleSmall.copy(shadow = textShadow),
                color = PokeColors.OnSurface,
                modifier = Modifier.shared(sharedKeys?.name, SharedRole.Text),
            )
            Text(
                if (rarity != null) "$number · $rarity" else number,
                style = NumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, shadow = textShadow),
                color = muted,
                modifier = Modifier.shared(sharedKeys?.number, SharedRole.Text),
            )
            below(textShadow)
        }
        tickBox?.invoke()
    }
}

/** Room inside a card row at each side, and between its circle or thumbnail, its text and its tick box. */
internal val RowPadding = 16.dp
internal val RowGap = 12.dp

/** The row's text shadow, for what it holds that draws its own text (the sleeves' labels). */
internal val LocalRowTextShadow = staticCompositionLocalOf<Shadow?> { null }

/** In dark mode the text is cream, which an effect's fills drown out: a hard ink shadow while one plays. */
@Composable
private fun cardRowTextShadow(motion: CardRowMotion?): Shadow? =
    if (motion?.isPlaying == true && PokeColors.OnSurface != PokeColors.Ink) {
        Shadow(PokeColors.Ink, with(LocalDensity.current) { Offset(1.5.dp.toPx(), 1.5.dp.toPx()) })
    } else {
        null
    }

/**
 * A card's dex circle on its own, for rows that aren't [PokeCollectCardRow] yet (the heard cards).
 * [filled] shows [type]'s colour; otherwise it's a dashed outline. With a [sprite], the sprite
 * instead of the number, as a silhouette until filled.
 */
@Composable
fun PokeCollectDexCircle(number: Int, type: String, filled: Boolean, modifier: Modifier = Modifier, sprite: Sprite? = null) {
    DexCircle(number, sprite, if (filled) typeFill(type) else null, modifier)
}

@Composable
private fun DexCircle(number: Int, sprite: Sprite?, fill: Color?, modifier: Modifier = Modifier, textShadow: Shadow? = null) {
    Box(
        modifier = modifier
            .size(56.dp)
            .then(
                if (fill != null) {
                    Modifier.brutal(fill, PokeShapes.Pill, PokeElevation.Flat)
                } else {
                    // Not caught yet: dashed outline, no fill.
                    Modifier.drawBehind {
                        val stroke = PokeElevation.Flat.border.toPx()
                        drawCircle(
                            color = PokeColors.Ink,
                            radius = size.minDimension / 2 - stroke / 2,
                            style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
                        )
                    }
                },
            )
            .clip(PokeShapes.Pill),
        contentAlignment = Alignment.Center,
    ) {
        if (sprite != null) {
            SpriteImage(
                sprite,
                modifier = Modifier.size(40.dp),
                // Not caught: silhouette.
                colorFilter = if (fill == null) ColorFilter.tint(PokeColors.OnSurfaceVariant.copy(alpha = 0.35f), BlendMode.SrcIn) else null,
            )
        } else {
            val label = dexLabel(number)
            Text(
                label,
                style = NumberStyle.copy(
                    fontSize = if (label.length > 4) 12.sp else 14.sp,
                    shadow = if (fill != null) null else textShadow,
                ),
                color = if (fill != null) PokeColors.Ink else PokeColors.OnSurfaceVariant,
            )
        }
    }
}

/**
 * The dex number: mono, bold, on the type scale's bodyLarge. Not on `LocalTextStyle`: Material's
 * keeps each line's full height (`LineHeightStyle.Trim.None`), and the app's old label, which took
 * it, made the name line 2 dp taller whenever a sprite was showing.
 */
private val NumberStyle: TextStyle
    @Composable get() = MaterialTheme.typography.bodyLarge.copy(fontFamily = monoFontFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp)

/** Draws the sprite's visible area scaled to fit, centred, with crisp (nearest-neighbour) pixels. */
@Composable
private fun SpriteImage(sprite: Sprite, modifier: Modifier = Modifier, colorFilter: ColorFilter? = null) {
    Canvas(modifier) {
        val src = sprite.contentSize
        val scale = min(size.width / src.width, size.height / src.height)
        val dst = IntSize((src.width * scale).roundToInt(), (src.height * scale).roundToInt())
        drawImage(
            image = sprite.bitmap,
            srcOffset = sprite.contentOffset,
            srcSize = src,
            dstOffset = IntOffset(((size.width - dst.width) / 2).roundToInt(), ((size.height - dst.height) / 2).roundToInt()),
            dstSize = dst,
            colorFilter = colorFilter,
            filterQuality = FilterQuality.None,
        )
    }
}
