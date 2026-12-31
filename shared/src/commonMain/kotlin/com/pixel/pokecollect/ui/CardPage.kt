package com.pixel.pokecollect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalogue.CatalogueVersion
import com.pixel.pokecollect.designsystem.components.CardImageSize
import com.pixel.pokecollect.designsystem.components.CardSize
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectCardImage
import com.pixel.pokecollect.designsystem.components.PokeCollectCheckbox
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.PokeCollectTypeTag
import com.pixel.pokecollect.designsystem.components.PokeCollectVersionSleeve
import com.pixel.pokecollect.designsystem.components.SleeveSize
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.motion.SharedStage
import com.pixel.pokecollect.designsystem.motion.arrival
import com.pixel.pokecollect.designsystem.motion.sharedText
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.images.rememberNoPicture
import com.pixel.pokecollect.images.rememberRemoteImage

/**
 * A card's full page (plan.md section 8, "The card page"): the image as large as fits with every
 * version still on screen, its facts, and a tick row per counted version. Swipe for the previous and
 * next card on screen; Back closes it. No catch effect here (Kevin: list only).
 */
@OptIn(ExperimentalComposeUiApi::class) // BackHandler
@Composable
internal fun CardPage(
    cards: List<SetCardUi>,
    startId: String,
    /** Null in a set's preview: the versions are listed, with nothing to tick. */
    onTick: ((CatalogueVersion, Boolean) -> Unit)?,
    /** The card on screen, as the pager settles on it: its row is where the page closes into. */
    onShowing: (String) -> Unit,
    onClose: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = cards.indexOfFirst { it.id == startId }.coerceAtLeast(0)) { cards.size }
    val showing = rememberUpdatedState(onShowing)
    LaunchedEffect(pager, cards) {
        snapshotFlow { cards.getOrNull(pager.currentPage)?.id }.collect { id -> if (id != null) showing.value(id) }
    }
    var zoomed by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler { if (zoomed != null) zoomed = null else onClose() }

    // The page and its card zoomed are two stages: the card's image travels between them.
    SharedStage(zoomed?.takeIf { id -> cards.any { it.id == id } }, Modifier.fillMaxSize(), forward = { _, to -> to != null }) { stageZoom ->
        // The stage still draws a state that's leaving, after the cards may have changed: no match is the page.
        val zoomedCard = stageZoom?.let { id -> cards.firstOrNull { it.id == id } }
        if (zoomedCard == null) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 20.dp, top = 12.dp).arrival(0),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PokeCollectIconButton(Icons.Default.Close, "Close", onClose, size = IconButtonSize.Small)
                    Text(
                        "${pager.currentPage + 1} of ${cards.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PokeColors.OnSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                }
                imageTrouble()?.let { ImageTroubleNote(it, Modifier.padding(start = 16.dp, end = 20.dp, top = 8.dp)) }
                HorizontalPager(pager, Modifier.fillMaxSize(), key = { cards[it].id }) { page ->
                    // Only the page on screen has the shared image: its neighbours are composed too.
                    CardDetails(cards[page], shared = page == pager.currentPage, onTick = onTick, onZoom = { zoomed = cards[page].id })
                }
            }
        } else {
            Box(
                Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CardImage(zoomedCard, Modifier.fillMaxWidth(), shared = true, onClick = { zoomed = null })
            }
        }
    }
}

@Composable
private fun CardDetails(card: SetCardUi, shared: Boolean, onTick: ((CatalogueVersion, Boolean) -> Unit)?, onZoom: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 20.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // About 70% wide: with four versions (Prismatic) every tick row still fits on a Pixel 8.
        // What isn't travelling is dealt around the image as the page opens (and the name too, from the binder).
        CardImage(card, Modifier.fillMaxWidth(0.7f).padding(top = 8.dp).arrival(1), shared = shared, onClick = onZoom)
        // Someone on this page is looking at the card, so it says why there's only its colour (Kevin, 2026-12-30).
        if (rememberNoPicture(card.lowImage)) {
            Text(
                "No picture of this card yet.\nIt'll show up here once there is one.",
                style = MaterialTheme.typography.bodySmall,
                color = PokeColors.OnSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.arrival(1),
            )
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // The row's name and number line grow into these (see CardPart).
            Text(
                card.name,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.arrival(2).sharedText(if (shared) CardPart(card.id, CardPart.Part.Name) else null),
            )
            Text(
                listOfNotNull(card.number, card.rarity).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = PokeColors.OnSurfaceVariant,
                modifier = Modifier.arrival(3).sharedText(if (shared) CardPart(card.id, CardPart.Part.Number) else null),
            )
            Row(Modifier.padding(top = 4.dp).arrival(4), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (type in card.types) designType(type)?.let { PokeCollectTypeTag(it) }
                card.subtype?.let { PokeCollectTag(it, style = TagStyle.Info) }
            }
            card.illustrator?.let {
                Text("Illustrated by $it", style = MaterialTheme.typography.bodySmall, color = PokeColors.OnSurfaceVariant, modifier = Modifier.arrival(5))
            }
        }
        for ((i, version) in card.versions.withIndex()) {
            PokeCollectCard(Modifier.arrival(6 + i), size = CardSize.Small) {
                Row(
                    modifier = Modifier.fillMaxWidth().then(
                        if (onTick == null) {
                            Modifier.semantics(mergeDescendants = true) {}
                        } else {
                            Modifier.toggleable(version.ticked, role = Role.Checkbox) { onTick(version.version, it) }
                        },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PokeCollectVersionSleeve(version.label, kindLabel(version.version.kind).foil, version.ticked, onTickedChange = null, size = SleeveSize.Small)
                    Text(version.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                    if (onTick != null) PokeCollectCheckbox(version.ticked, onCheckedChange = null)
                }
            }
        }
    }
}

/**
 * The low-res image (cached from the list) at once, the high-res one when it arrives, else the
 * placeholder. [shared]: the copy of the card's image that travels (see [CardPart]).
 */
@Composable
private fun CardImage(card: SetCardUi, modifier: Modifier, shared: Boolean, onClick: () -> Unit) {
    val low = rememberRemoteImage(card.lowImage)
    val high = rememberRemoteImage(card.highImage)
    PokeCollectCardImage(
        number = card.number.substringBefore('/'),
        type = card.type,
        modifier = modifier,
        image = high ?: low,
        size = CardImageSize.Large,
        contentDescription = card.name,
        onClick = onClick,
        sharedKey = if (shared) CardPart(card.id, CardPart.Part.Image) else null,
    )
}
