package com.pixel.pokecollect.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.fail

/**
 * Waits until [text] is on screen. The databases answer on their own threads, so a screen's data arrives in real time,
 * not on the test's clock.
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.waitForText(text: String, timeoutMillis: Long = 10_000) =
    waitOrSay("“$text” on screen", timeoutMillis) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

/** [waitUntil], whose failure lists what was on screen instead: a wait that times out usually went to the wrong screen. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.waitOrSay(what: String, timeoutMillis: Long, condition: () -> Boolean) {
    try {
        waitUntil(what, timeoutMillis, condition)
    } catch (timeout: ComposeTimeoutException) {
        val shown = runCatching { screenTexts().joinToString(" | ") }.getOrElse { "(couldn't read it: $it)" }
        throw AssertionError("${timeout.message}\nOn screen: $shown", timeout)
    }
}

/** Waits until nothing on screen reads [text]. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.waitForTextGone(text: String, timeoutMillis: Long = 10_000) =
    waitOrSay("“$text” gone", timeoutMillis) { onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }

/**
 * Waits until [parts] are on screen one after another, as separate pieces of text: the Dex Challenge's "1" then
 * " / 1,025 caught".
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.waitForTexts(vararg parts: String, timeoutMillis: Long = 10_000) =
    waitOrSay("“${parts.joinToString("")}” on screen", timeoutMillis) {
        screenTexts().windowed(parts.size).any { it == parts.toList() }
    }

/** Every piece of text on screen, in order. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.screenTexts(): List<String> {
    val texts = mutableListOf<String>()
    fun visit(node: SemanticsNode) {
        node.config.getOrNull(SemanticsProperties.Text)?.forEach { texts += it.text }
        node.children.forEach(::visit)
    }
    onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().forEach(::visit)
    return texts
}

/** Waits until something on screen is described as [description] (an icon button: "More", "Back"). */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.waitForDescription(description: String, timeoutMillis: Long = 10_000) =
    waitOrSay("“$description” on screen", timeoutMillis) {
        onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
    }

/** The smallest touch target allowed: Material's and Android's 48 dp (Apple asks for 44 pt). */
private val MinTouch = 48.dp

/**
 * What a finger and a screen reader need from what's on screen now (docs/research/testing/strategy.md, L3), with every
 * problem listed at once ([where] names the screen):
 * - anything that takes a tap, or ticks, has a name a screen reader can say;
 * - a finger gets 48 × 48 dp of it. Compose widens a smaller target's touch area to 48 dp by itself, but where another
 *   target sits inside that area, touches there go to the other one: that's the problem this looks for.
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.assertAccessible(where: String) {
    waitForIdle()
    // Each window: the screen, and a dialog or menu over it.
    val roots = onAllNodes(isRoot()).fetchSemanticsNodes()
    // The test's density: a node's own layoutInfo.density reads 1 on Skia's test window.
    val minPx = with(density) { MinTouch.toPx() } - 0.5f
    fun Float.dp() = with(density) { toDp().value.toInt() }
    val targets = mutableListOf<SemanticsNode>()
    fun collect(node: SemanticsNode) {
        val config = node.config
        val acts = SemanticsActions.OnClick in config || SemanticsProperties.ToggleableState in config
        if (acts && SemanticsProperties.HideFromAccessibility !in config) targets += node
        node.children.forEach(::collect)
    }
    roots.forEach(::collect)

    val problems = mutableListOf<String>()
    for (node in targets) {
        val name = node.spokenName()
        val what = node.config.getOrNull(SemanticsProperties.Role)?.toString() ?: "tappable"
        if (name.isBlank()) problems += "$what with no name at ${node.boundsInRoot}"
        // Only what's wholly on screen: a list composes rows past its edge, cut off or not shown at all.
        val shown = node.boundsInRoot
        if (shown.width < node.size.width - 1 || shown.height < node.size.height - 1) continue
        val touch = node.touchBoundsInRoot
        if (touch.width < minPx || touch.height < minPx) {
            problems += "“$name” ($what) takes touches over ${touch.width.dp()} × ${touch.height.dp()} dp, under 48 × 48"
            continue
        }
        if (shown.width >= minPx && shown.height >= minPx) continue
        val crowding = targets.filter { it !== node && it.boundsInRoot.overlaps(touch) && !it.boundsInRoot.overlaps(shown) }
        for (other in crowding) {
            problems += "“$name” ($what, ${shown.width.dp()} × ${shown.height.dp()} dp) has “${other.spokenName()}” inside its 48 dp touch area"
        }
    }
    if (problems.isNotEmpty()) fail("$where:\n" + problems.joinToString("\n") { "  - $it" })
}

/** What a screen reader says for [this]: its description, then its text (both, when it has both). */
private fun SemanticsNode.spokenName(): String {
    val description = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    val text = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
    val editable = listOfNotNull(config.getOrNull(SemanticsProperties.EditableText)?.text)
    return (description + text + editable).joinToString(" ").trim()
}

/**
 * The texts on screen now that don't fit: cut short with an ellipsis, or drawn past their box. A screen reader still
 * reads them whole, so only their layout shows it (a set's title was "Perfect …" with four title-bar icons).
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.cutOffTexts(): List<String> {
    waitForIdle()
    val cut = mutableListOf<String>()
    fun visit(node: SemanticsNode) {
        val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
        val layout = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)
        if (text != null && layout != null) {
            val results = mutableListOf<TextLayoutResult>()
            layout.action?.invoke(results)
            val result = results.firstOrNull()
            if (result != null && result.isCutOff()) cut += text
        }
        node.children.forEach(::visit)
    }
    onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().forEach(::visit)
    return cut
}

/**
 * Cut short: its last line ends before the text does (an ellipsis, or lines left out), or a line that can't wrap needs
 * more width than it was allowed. Skia's test window reports neither ellipsis nor overflow reliably, so this reads the
 * lines and compares widths.
 */
private fun TextLayoutResult.isCutOff(): Boolean {
    val length = layoutInput.text.length
    if (lineCount > 0 && getLineEnd(lineCount - 1, visibleEnd = true) < length) return true
    val oneLine = layoutInput.maxLines == 1 || !layoutInput.softWrap
    return oneLine && multiParagraph.intrinsics.maxIntrinsicWidth > layoutInput.constraints.maxWidth + 1
}

/**
 * What a screen reader goes through on screen now, one stop a line: the role, then the name, then the state
 * (`Checkbox “Commons” · off`). A change to it reads like a change to a script (docs/research/testing/strategy.md, L3).
 *
 * The order is the semantics tree's, which is TalkBack's and VoiceOver's on today's screens (they sort by position and
 * traversal index). A popup (a menu, a dialog) follows the screen under it, after "— over it —": a screen reader can't
 * reach the screen under a modal one, which is listed for context.
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.screenReaderScript(): List<String> {
    waitForIdle()
    val lines = mutableListOf<String>()
    fun visit(node: SemanticsNode) {
        node.readerStop()?.let(lines::add)
        node.children.forEach(::visit)
    }
    onAllNodes(isRoot()).fetchSemanticsNodes().forEachIndexed { index, root ->
        if (index > 0) lines += "— over it —"
        visit(root)
    }
    return lines
}

/** One line of [screenReaderScript], or null for a node a screen reader passes over. */
private fun SemanticsNode.readerStop(): String? {
    if (config.contains(SemanticsProperties.HideFromAccessibility)) return null // nothing in the app uses it today
    val name = spokenName().replace('\n', ' ')
    val role = config.getOrNull(SemanticsProperties.Role)
    val clickable = config.contains(SemanticsActions.OnClick)
    val toggle = config.getOrNull(SemanticsProperties.ToggleableState)
    val progress = config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)
    val editable = config.contains(SemanticsProperties.EditableText)
    if (name.isEmpty() && role == null && !clickable && toggle == null && progress == null && !editable) return null
    val kind = when {
        role != null -> role.toString()
        editable -> "TextField"
        clickable -> "Clickable"
        progress != null -> "Progress"
        else -> "Text"
    }
    // A state description of its own replaces the toggle's on or off, as TalkBack reads it.
    val described = config.getOrNull(SemanticsProperties.StateDescription)
    val states = buildList {
        if (config.contains(SemanticsProperties.Heading)) add("heading")
        if (described != null) add(described) else toggle?.let { add(it.name.lowercase()) }
        config.getOrNull(SemanticsProperties.Selected)?.let { if (it) add("selected") }
        progress?.let {
            val span = it.range.endInclusive - it.range.start
            if (span > 0) add("${((it.current - it.range.start) * 100 / span).roundToInt()}%")
        }
        if (config.contains(SemanticsProperties.Disabled)) add("disabled")
    }
    val quoted = if (name.isEmpty()) "(no name)" else "“$name”"
    return (listOf("$kind $quoted") + states).joinToString(" · ")
}
