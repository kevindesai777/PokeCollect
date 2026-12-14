package com.pixel.pokecollect.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.catcheffects.rememberSystemReducedMotion
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.components.spec
import kotlinx.coroutines.launch

/** Its gap from the bottom of the screen: level with the Dex list's mic button, on every screen. */
private val BackToTopBottom = FabBottom + (FabSize - IconButtonSize.Large.spec.first) / 2

/** Room under the last card, so the end of a long list scrolls clear of the button. */
internal val BackToTopRoom = BackToTopBottom + IconButtonSize.Large.spec.first + 16.dp

/**
 * Lines above the first one on screen before the button shows: the header blocks (title, search,
 * progress, view chips) and about a screen of cards. A list's line is one card, a binder's three.
 */
private const val ListLinesBefore = 12
private const val BinderLinesBefore = 8

/**
 * Back to the title, search and view chips from deep in the Dex list. It shows once the list is
 * about a screen past them.
 */
@Composable
internal fun BackToTop(list: LazyListState, onUsed: () -> Unit, modifier: Modifier = Modifier) {
    val pastTop by remember(list) { derivedStateOf { list.firstVisibleItemIndex >= ListLinesBefore } }
    BackToTop(pastTop, onUsed, modifier) { animate -> if (animate) list.animateScrollToItem(0) else list.scrollToItem(0) }
}

/**
 * Back to the header from deep in a set's list or binder page, or its preview. It shows once the grid
 * is about a screen past the header (counted in lines, so a binder line of three counts once), and
 * not while [listShown] is false (a card's page is open).
 */
@Composable
internal fun BackToTop(grid: LazyGridState, binder: Boolean, onUsed: () -> Unit, modifier: Modifier = Modifier, listShown: Boolean = true) {
    val linesBefore = if (binder) BinderLinesBefore else ListLinesBefore
    val pastTop by remember(grid, linesBefore) {
        derivedStateOf { (grid.layoutInfo.visibleItemsInfo.firstOrNull()?.row ?: 0) >= linesBefore }
    }
    BackToTop(listShown && pastTop, onUsed, modifier) { animate -> if (animate) grid.animateScrollToItem(0) else grid.scrollToItem(0) }
}

/**
 * At the bottom in the middle, clear of the ticks; the caller aligns it there. With reduced motion on,
 * it jumps instead of scrolling.
 */
@Composable
private fun BackToTop(visible: Boolean, onUsed: () -> Unit, modifier: Modifier, scrollToTop: suspend (animate: Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberSystemReducedMotion()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.padding(bottom = BackToTopBottom),
        enter = fadeIn() + scaleIn(initialScale = 0.6f),
        exit = fadeOut() + scaleOut(targetScale = 0.6f),
    ) {
        PokeCollectIconButton(
            Icons.Default.ArrowUpward,
            "Back to top",
            onClick = {
                onUsed()
                scope.launch { scrollToTop(!reducedMotion) }
            },
            size = IconButtonSize.Large,
        )
    }
}
