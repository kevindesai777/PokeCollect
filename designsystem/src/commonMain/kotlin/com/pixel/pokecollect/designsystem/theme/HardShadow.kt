package com.pixel.pokecollect.designsystem.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.modifier.ModifierLocalModifierNode
import androidx.compose.ui.modifier.modifierLocalMapOf
import androidx.compose.ui.modifier.modifierLocalOf
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.LayoutDirection

/**
 * The hard shadow under a [brutal] box: [shape]'s outline in ink, moved by [offset] (pixels, read
 * while drawing, so an animated offset only redraws). Drawn here rather than with
 * `Modifier.dropShadow`: off Android (iOS, the web), `dropShadow` paints a new bitmap the size of
 * the box every time the box draws, about 15 times the cost of drawing the outline. Android caches
 * that bitmap, but a radius-0 shadow is only the outline moved, so there's nothing to cache.
 *
 * A [ShadowLift] above it (a shared thing in flight, a piece being dealt onto a screen) moves the
 * shadow further out while the box is in the air, or under the box as it lands.
 */
internal fun Modifier.hardShadow(shape: Shape, offset: DrawScope.() -> Offset): Modifier = this then HardShadowElement(shape, offset)

/**
 * Lifts the first box below it off the page for a moment: how much further its hard shadow falls,
 * in pixels, for a box whose shadow normally falls [basePx] away (0 for a Flat box or a pressed
 * one). Read while drawing. Negative sinks the box into its shadow (a landing).
 */
internal fun interface ShadowLift {
    fun extraPx(basePx: Float, density: Float): Float
}

/** Gives [lift] to the first box below: a shared thing's own box, a dealt row's card. */
internal fun Modifier.shadowLift(lift: ShadowLift): Modifier = this then ShadowLiftElement(lift)

/**
 * A [ShadowLift] on its way down. Only the first box to draw takes it ([claim]), so the buttons and
 * tags inside a lifted card stay on the card. When its own lift is idle it passes on the lift above
 * it: a shared image with no match on a dealt page is dealt like the rest.
 */
internal class LiftSlot internal constructor(private val node: ShadowLiftNode) {
    private var owner: Any? = null

    fun claim(by: Any): Boolean {
        if (owner == null) owner = by
        return owner === by
    }

    fun release(by: Any) {
        if (owner === by) owner = null
    }

    fun extraPx(basePx: Float, density: Float): Float {
        val own = node.lift.extraPx(basePx, density)
        return if (own != 0f) own else node.above()?.extraPx(basePx, density) ?: 0f
    }
}

internal val ModifierLocalShadowLift = modifierLocalOf<LiftSlot?> { null }

private data class ShadowLiftElement(val lift: ShadowLift) : ModifierNodeElement<ShadowLiftNode>() {
    override fun create() = ShadowLiftNode(lift)
    override fun update(node: ShadowLiftNode) {
        node.lift = lift
    }
}

internal class ShadowLiftNode(var lift: ShadowLift) : Modifier.Node(), ModifierLocalModifierNode {
    private val slot = LiftSlot(this)
    override val providedValues = modifierLocalMapOf(ModifierLocalShadowLift to slot)

    /** The lift from further up: reading a local here gives the one above this node. */
    fun above(): LiftSlot? = if (isAttached) ModifierLocalShadowLift.current else null
}

private class HardShadowElement(val shape: Shape, val offset: DrawScope.() -> Offset) : ModifierNodeElement<HardShadowNode>() {
    override fun create() = HardShadowNode(shape, offset)

    override fun update(node: HardShadowNode) {
        if (node.shape != shape) node.outline = null
        node.shape = shape
        node.offset = offset
        node.invalidateDraw()
    }

    // The offset is usually a fresh lambda on each composition, so it's compared by identity: a new
    // one only swaps the lambda in the node and redraws (update), it doesn't make a new node.
    override fun equals(other: Any?) = other is HardShadowElement && other.shape == shape && other.offset === offset
    override fun hashCode() = shape.hashCode()
}

private class HardShadowNode(var shape: Shape, var offset: DrawScope.() -> Offset) :
    Modifier.Node(), DrawModifierNode, ModifierLocalModifierNode {
    var outline: Outline? = null
    private var outlineSize = Size.Unspecified
    private var outlineDirection = LayoutDirection.Ltr
    private var claimed: LiftSlot? = null

    override fun ContentDrawScope.draw() {
        if (outline == null || outlineSize != size || outlineDirection != layoutDirection) {
            outline = shape.createOutline(size, layoutDirection, this)
            outlineSize = size
            outlineDirection = layoutDirection
        }
        val base = offset()
        var o = base
        val slot = ModifierLocalShadowLift.current
        if (slot != null && slot.claim(this@HardShadowNode)) {
            claimed = slot
            val extra = slot.extraPx(maxOf(base.x, base.y), density)
            if (extra != 0f) o = Offset((base.x + extra).coerceAtLeast(0f), (base.y + extra).coerceAtLeast(0f))
        }
        if (o.x > 0f || o.y > 0f) translate(o.x, o.y) { drawOutline(outline!!, PokeColors.Ink) }
        drawContent()
    }

    override fun onDetach() {
        claimed?.release(this)
        claimed = null
    }
}
