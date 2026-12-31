package com.pixel.pokecollect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.data.SetOrder
import com.pixel.pokecollect.designsystem.components.CardImageSize
import com.pixel.pokecollect.designsystem.components.MenuChoice
import com.pixel.pokecollect.designsystem.components.PokeCollectCardImage
import com.pixel.pokecollect.designsystem.components.PokeCollectMenuChip
import com.pixel.pokecollect.designsystem.components.PokeCollectTextField
import com.pixel.pokecollect.designsystem.components.TextFieldStyle
import com.pixel.pokecollect.designsystem.motion.SharedStage
import com.pixel.pokecollect.designsystem.motion.arrival
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.images.rememberRemoteImage

/**
 * A set's cards as a binder page before tracking it, from the Set or Master step (Kevin, 2026-12-13):
 * nothing dimmed, nothing to tick. Search and the set screen's orders; a rarity order groups the cards
 * by rarity. Tapping a card opens its page, which lists its versions. Back returns to the step.
 */
@Composable
fun SetPreviewScreen(
    state: SetPreviewUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onOrderChange: (SetOrder) -> Unit,
    /** A card's page opened. For analytics. */
    onCardOpen: () -> Unit,
    /** The back-to-top button was tapped. For analytics. */
    onBackToTop: () -> Unit,
    onBack: () -> Unit,
) {
    var openCard by rememberSaveable { mutableStateOf<String?>(null) }
    // The one card whose picture travels into its page and back: the one opened, then the one the page shows.
    var travelling by rememberSaveable { mutableStateOf<String?>(null) }
    // Opening a card from a search takes the keyboard down, as on a set's screen.
    val focus = LocalFocusManager.current
    RetryImagesWhileFailing()
    val imageTrouble = imageTrouble()
    val ready = state as? SetPreviewUiState.Ready
    val cards = ready?.cards.orEmpty()
    val shownCard = openCard?.takeIf { id -> cards.any { it.id == id } }
    // As on a set's screen: one section has no label to put the line under.
    val noPictures = rememberNoPictures(ready?.takeIf { !it.searching }?.sections?.singleOrNull { it.title == null })
    // Out here, so the binder keeps its place while a card's page is open.
    val grid = rememberLazyGridState()

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        SharedStage(shownCard, Modifier.fillMaxSize(), forward = { _, to -> to != null }) { stageCard ->
            if (stageCard != null) {
                CardPage(
                    cards = cards,
                    startId = stageCard,
                    onTick = null,
                    onShowing = { travelling = it },
                    onClose = { openCard = null },
                )
            } else {
                // The same grid as a set's binder page.
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    state = grid,
                    contentPadding = PaddingValues(start = 16.dp, end = 20.dp, bottom = BackToTopRoom),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    full(0) { ScreenTitle(ready?.title ?: "", onBack = onBack) }
                    if (ready == null) return@LazyVerticalGrid
                    full(1) {
                        PokeCollectTextField(query, onQueryChange, if (ready.searchesSets) "Name or set" else "Name or number", style = TextFieldStyle.Search)
                    }
                    if (imageTrouble != null) full(2) { ImageTroubleNote(imageTrouble) }
                    if (!ready.searching) full(2) { PreviewHeader(ready, onOrderChange) }
                    if (noPictures) full(3) { NoPicturesNote() }
                    if (cards.isEmpty()) full(3) { NoMatch(query, ready.searchesSets) }
                    var order = 3
                    for (section in ready.sections) {
                        if (section.title != null) full(order++) { SectionHeading(section, ready.searching) }
                        val first = order
                        itemsIndexed(section.cards, key = { _, card -> card.id }) { i, card ->
                            // The 4 dp below make a binder line 14 dp from the next, as on a set's binder page.
                            Box(Modifier.arrival(first + i).padding(bottom = 4.dp)) {
                                PokeCollectCardImage(
                                    number = card.number.substringBefore('/'),
                                    type = card.type,
                                    modifier = Modifier.fillMaxWidth(),
                                    image = rememberRemoteImage(card.lowImage),
                                    size = CardImageSize.Tile,
                                    contentDescription = card.name,
                                    onClick = {
                                        focus.clearFocus()
                                        travelling = card.id
                                        openCard = card.id
                                        onCardOpen()
                                    },
                                    sharedKey = if (card.id == travelling) CardPart(card.id, CardPart.Part.Image) else null,
                                )
                            }
                        }
                        order += section.cards.size
                    }
                }
            }
        }
        BackToTop(grid, binder = true, onUsed = onBackToTop, modifier = Modifier.align(Alignment.BottomCenter), listShown = shownCard == null)
    }
}

/** How many cards, and the order: the challenge screen's choices, the first the default. */
@Composable
private fun PreviewHeader(state: SetPreviewUiState.Ready, onOrderChange: (SetOrder) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (state.cardCount == 1) "1 card" else "${state.cardCount.withThousands()} cards",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        PokeCollectMenuChip(
            label = state.order.short,
            description = "Order",
            choices = state.orders.map { order -> MenuChoice(order.long, order == state.order, { onOrderChange(order) }) },
            alignEnd = true,
        )
    }
}

@Composable
private fun NoMatch(query: String, searchesSets: Boolean) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, start = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("No card matches “${query.trim()}”", style = MaterialTheme.typography.titleSmall)
        Text(if (searchesSets) "Search looks at names, numbers and sets." else "Search looks at names and numbers.", style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
    }
}
