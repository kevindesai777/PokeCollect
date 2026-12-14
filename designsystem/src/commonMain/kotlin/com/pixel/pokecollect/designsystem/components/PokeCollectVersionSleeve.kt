package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The pattern on a [PokeCollectVersionSleeve]: which version of a card it stands for. Our own
 * drawings, never card art. Each kind has its own, so a row with Poké Ball and Energy reverses
 * tells them apart at a glance; the label under the sleeve says it in words.
 */
enum class SleeveFoil {
    /** A normal print: no pattern. Also for a version the app doesn't know. */
    Plain,

    /** Holo: vertical lines. */
    Holo,

    /** Reverse holo: diagonal stripes at 135°. */
    Reverse,

    /** Poké Ball reverse: a grid of dots. */
    PokeBall,

    /** Master Ball reverse: cross-hatch at ±45°. */
    MasterBall,

    /** Energy reverse (Ascended Heroes): zigzags. */
    Energy,

    /** Dusk Ball reverse: horizontal lines. */
    DuskBall,

    /** Love Ball reverse: rings. */
    LoveBall,

    /** Friend Ball reverse: plus signs. */
    FriendBall,

    /** Quick Ball reverse: a square grid. */
    QuickBall,

    /** Team Rocket reverse: diamonds. */
    TeamRocket,

    /** Peelable Ditto: waves. */
    Ditto,

    /** 1st Edition (Base to Neo): rings with a stroke in each, like the edition's stamp. */
    FirstEdition,

    /** Shadowless (Base Set): rows of dashes, offset row by row. */
    Shadowless,
}

/** How big a [PokeCollectVersionSleeve] is. */
enum class SleeveSize {
    /** 28 × 39 dp with its label under it, in a column 46 dp wide or as wide as the label: a set's card row. */
    Medium,

    /** 14 × 20 dp, no label: a binder tile's marks, under the card. */
    Small,
}

/**
 * One version of a card as a small card sleeve: its [foil]'s pattern, and its [label] under it in
 * mono ("Normal", "Reverse", "Shadowless"). Every label is one size ([SleeveLabelSize]), so the
 * labels in a row share a baseline; a label wider than the sleeve's column widens the column
 * rather than shrinking, with the sleeve centred over it.
 *
 * - [ticked]: filled with the tick box's green, the pattern in ink over it, an ink border, a small
 *   offset shadow and a check.
 * - Not yet: a dashed outline and a faint pattern, no shadow. Outline and pattern take the text
 *   colour (cream in dark mode), so they show on both themes' surfaces.
 *
 * With [onTickedChange] the sleeve and its label are one checkbox (named by [label]) that sinks
 * when pressed. Compose stretches its touch target to 48 dp. Pass null where it only shows the
 * state (the binder's marks): a screen reader then hears the label and whether it's ticked as part
 * of what holds it.
 */
@Composable
fun PokeCollectVersionSleeve(
    label: String,
    foil: SleeveFoil,
    ticked: Boolean,
    onTickedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    size: SleeveSize = SleeveSize.Medium,
) {
    val spec = size.spec
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val behaviour = if (onTickedChange != null) {
        Modifier.toggleable(ticked, interaction, indication = null, role = Role.Checkbox, onValueChange = onTickedChange)
    } else {
        Modifier.semantics {
            role = Role.Checkbox
            toggleableState = ToggleableState(ticked)
        }
    }
    val unlabelled = if (spec.showsLabel) Modifier else Modifier.semantics { contentDescription = label }
    Column(
        modifier.then(behaviour).then(unlabelled).widthIn(min = spec.column),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        val outline = PokeColors.OnSurface
        Box(
            Modifier
                .size(spec.width, spec.height)
                // Pressed, it sinks into its shadow, like every tappable box.
                .offset { if (pressed) spec.shadow.roundToPx().let { IntOffset(it, it) } else IntOffset.Zero }
                .drawBehind { drawSleeve(foil, ticked, sunk = pressed, spec, outline) },
        )
        if (spec.showsLabel) {
            BasicText(
                label,
                style = TextStyle(
                    fontFamily = monoFontFamily(),
                    fontSize = SleeveLabelSize,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    color = if (ticked) PokeColors.OnSurface else PokeColors.OnSurfaceVariant,
                    shadow = LocalRowTextShadow.current,
                ),
                softWrap = false,
                maxLines = 1,
            )
        }
    }
}

/** What each size draws with. [step] is the pattern's spacing; the pattern's strokes and dots follow from it. */
internal class SleeveSpec(
    val width: Dp,
    val height: Dp,
    val column: Dp,
    val border: Dp,
    val corner: Dp,
    val shadow: Dp,
    val step: Dp,
    val showsLabel: Boolean,
    val showsCheck: Boolean,
)

internal val SleeveSize.spec: SleeveSpec
    get() = when (this) {
        SleeveSize.Medium -> SleeveSpec(28.dp, 39.dp, 46.dp, 2.dp, 4.dp, 2.dp, 6.dp, showsLabel = true, showsCheck = true)
        // Too small for a check: green is the tick.
        SleeveSize.Small -> SleeveSpec(14.dp, 20.dp, 14.dp, 1.5.dp, 2.5.dp, 1.5.dp, 3.5.dp, showsLabel = false, showsCheck = false)
    }

/**
 * The size of every sleeve's label. One size, never shrunk to fit: labels shrunk one by one sat
 * at different sizes and heights in a row ("Unlim." at 11 sp beside "No shadow" at 8).
 */
internal val SleeveLabelSize: TextUnit = 11.sp

/** The gap between sleeves in a row. */
internal val SleeveGap = 6.dp

/** How much of the pattern shows: in ink on green when ticked, faint in the text colour when not. */
private const val TickedPatternAlpha = 0.5f
private const val UntickedPatternAlpha = 0.28f

private fun DrawScope.drawSleeve(foil: SleeveFoil, ticked: Boolean, sunk: Boolean, spec: SleeveSpec, outline: Color) {
    val border = spec.border.toPx()
    val corner = CornerRadius(spec.corner.toPx())
    val step = spec.step.toPx()
    val inside = Path().apply {
        addRoundRect(RoundRect(border / 2, border / 2, size.width - border / 2, size.height - border / 2, corner))
    }
    if (ticked) {
        if (!sunk) {
            val shadow = spec.shadow.toPx()
            drawRoundRect(PokeColors.Ink, topLeft = Offset(shadow, shadow), size = size, cornerRadius = corner)
        }
        drawRoundRect(PokeColors.Tertiary, size = size, cornerRadius = corner)
        clipPath(inside) { drawFoil(foilMarks(foil, size, step), PokeColors.Ink.copy(alpha = TickedPatternAlpha), step) }
        drawRoundRect(
            PokeColors.Ink,
            topLeft = Offset(border / 2, border / 2),
            size = Size(size.width - border, size.height - border),
            cornerRadius = corner,
            style = Stroke(border),
        )
        if (spec.showsCheck) drawCheck(border)
    } else {
        clipPath(inside) { drawFoil(foilMarks(foil, size, step), outline.copy(alpha = UntickedPatternAlpha), step) }
        drawRoundRect(
            outline,
            topLeft = Offset(border / 2, border / 2),
            size = Size(size.width - border, size.height - border),
            cornerRadius = corner,
            style = Stroke(border, pathEffect = PathEffect.dashPathEffect(floatArrayOf(border * 2f, border * 1.5f))),
        )
    }
}

/** A green disc with an ink ring and an ink tick, in the middle of a ticked sleeve. */
private fun DrawScope.drawCheck(border: Float) {
    val c = center
    val r = size.width * 0.3f
    drawCircle(PokeColors.Tertiary, r, c)
    drawCircle(PokeColors.Ink, r - border * 0.375f, c, style = Stroke(border * 0.75f))
    val tick = Path().apply {
        moveTo(c.x - r * 0.48f, c.y + r * 0.02f)
        lineTo(c.x - r * 0.12f, c.y + r * 0.38f)
        lineTo(c.x + r * 0.5f, c.y - r * 0.36f)
    }
    drawPath(tick, PokeColors.Ink, style = Stroke(border, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** One mark of a pattern, in the sleeve's pixels. Strokes, dot sizes and ring sizes come from the step. */
internal sealed interface FoilMark {
    /** A line, [step] / 3 wide. */
    data class Line(val from: Offset, val to: Offset) : FoilMark

    /** A thinner line through [points] ([step] / 4): zigzags, waves, plus signs. */
    data class Trace(val points: List<Offset>) : FoilMark

    /** A filled dot, [step] / 4 across the radius. */
    data class Dot(val center: Offset) : FoilMark

    /** An outlined ring. */
    data class Ring(val center: Offset) : FoilMark

    /** A filled diamond. */
    data class Diamond(val center: Offset) : FoilMark
}

/**
 * The marks of [foil]'s pattern over a sleeve of [size], [step] apart. They run past the edges;
 * the sleeve clips them. Plain has none.
 */
internal fun foilMarks(foil: SleeveFoil, size: Size, step: Float): List<FoilMark> {
    val w = size.width
    val h = size.height
    fun along(extent: Float): List<Float> = generateSequence(step / 2) { it + step }.takeWhile { it < extent }.toList()
    fun grid(): List<Offset> = along(h).flatMap { y -> along(w).map { x -> Offset(x, y) } }
    // Diagonals sit step apart across their direction, so step·√2 apart along an edge.
    val diagonalStarts = generateSequence(-h) { it + step * sqrt(2f) }.takeWhile { it < w }.toList()
    val backslashes = diagonalStarts.map { FoilMark.Line(Offset(it, 0f), Offset(it + h, h)) }
    val slashes = diagonalStarts.map { FoilMark.Line(Offset(it, h), Offset(it + h, 0f)) }
    val verticals = along(w).map { FoilMark.Line(Offset(it, 0f), Offset(it, h)) }
    val horizontals = along(h).map { FoilMark.Line(Offset(0f, it), Offset(w, it)) }
    return when (foil) {
        SleeveFoil.Plain -> emptyList()
        SleeveFoil.Holo -> verticals
        SleeveFoil.Reverse -> backslashes
        SleeveFoil.PokeBall -> grid().map { FoilMark.Dot(it) }
        SleeveFoil.MasterBall -> backslashes + slashes
        SleeveFoil.Energy -> along(h).map { y ->
            FoilMark.Trace(generateSequence(0) { it + 1 }.map { it * step / 2 }.takeWhile { it < w + step }.mapIndexed { i, x ->
                Offset(x, y + if (i % 2 == 0) -step * 0.25f else step * 0.25f)
            }.toList())
        }
        SleeveFoil.DuskBall -> horizontals
        SleeveFoil.LoveBall -> grid().map { FoilMark.Ring(it) }
        SleeveFoil.FriendBall -> grid().flatMap { c ->
            val arm = step * 0.28f
            listOf(
                FoilMark.Trace(listOf(Offset(c.x - arm, c.y), Offset(c.x + arm, c.y))),
                FoilMark.Trace(listOf(Offset(c.x, c.y - arm), Offset(c.x, c.y + arm))),
            )
        }
        SleeveFoil.QuickBall -> verticals.map { FoilMark.Trace(listOf(it.from, it.to)) } +
            horizontals.map { FoilMark.Trace(listOf(it.from, it.to)) }
        SleeveFoil.TeamRocket -> along(h).flatMapIndexed { row, y ->
            // Every other row shifts by half a step.
            along(w + step).map { x -> FoilMark.Diamond(Offset(x - if (row % 2 == 1) step / 2 else 0f, y)) }
        }
        SleeveFoil.Ditto -> along(h).map { y ->
            FoilMark.Trace((0..(w / 1f).toInt() + 1).map { x -> Offset(x.toFloat(), y + sin(x / step * PI.toFloat()) * step * 0.22f) })
        }
        SleeveFoil.FirstEdition -> along(h).flatMapIndexed { row, y ->
            // Every other row shifts by half a step, so the stamps don't line up into columns.
            along(w + step).flatMap { x ->
                val c = Offset(x - if (row % 2 == 1) step / 2 else 0f, y)
                val half = step * 0.15f
                listOf(FoilMark.Ring(c), FoilMark.Trace(listOf(Offset(c.x, c.y - half), Offset(c.x, c.y + half))))
            }
        }
        SleeveFoil.Shadowless -> along(h).flatMapIndexed { row, y ->
            val shift = if (row % 2 == 1) step / 2 else 0f
            along(w + step).map { x -> FoilMark.Trace(listOf(Offset(x - shift - step * 0.25f, y), Offset(x - shift + step * 0.25f, y))) }
        }
    }
}

private fun DrawScope.drawFoil(marks: List<FoilMark>, color: Color, step: Float) {
    val thick = step / 3
    val thin = step / 4
    for (mark in marks) {
        when (mark) {
            is FoilMark.Line -> drawLine(color, mark.from, mark.to, thick)
            is FoilMark.Trace -> drawPath(
                Path().apply {
                    moveTo(mark.points.first().x, mark.points.first().y)
                    mark.points.drop(1).forEach { lineTo(it.x, it.y) }
                },
                color,
                style = Stroke(thin, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            is FoilMark.Dot -> drawCircle(color, step / 4, mark.center)
            is FoilMark.Ring -> drawCircle(color, step * 0.3f, mark.center, style = Stroke(thin))
            is FoilMark.Diamond -> {
                val d = step * 0.3f
                val c = mark.center
                drawPath(
                    Path().apply {
                        moveTo(c.x, c.y - d)
                        lineTo(c.x + d, c.y)
                        lineTo(c.x, c.y + d)
                        lineTo(c.x - d, c.y)
                        close()
                    },
                    color,
                )
            }
        }
    }
}
