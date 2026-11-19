package com.pixel.pokecollect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.data.CardOrder
import com.pixel.pokecollect.data.CardView
import com.pixel.pokecollect.data.CaughtFilter
import com.pixel.pokecollect.designsystem.components.ChoiceMark
import com.pixel.pokecollect.designsystem.components.MenuChoice
import com.pixel.pokecollect.designsystem.components.MenuLayout
import com.pixel.pokecollect.designsystem.components.PokeCollectMenuChip

/**
 * Generation, Have / Missing and order on one line, each a menu chip. The first choice in each is
 * the default (all gens, all cards, 1–9), so a chip turns yellow once the view moves off it.
 * Replaces the old "By generation" header and its strip, whose chips now live in the generation
 * menu.
 */
@Composable
internal fun ViewChips(
    view: CardView,
    generations: List<GenerationSummary>,
    caught: Int,
    total: Int,
    inView: GenerationSummary,
    onSelectGeneration: (Int?) -> Unit,
    onShow: (CaughtFilter) -> Unit,
    onOrderChange: (CardOrder) -> Unit,
) {
    val density = LocalDensity.current
    var rowWidth by remember { mutableStateOf(Dp.Unspecified) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 4.dp)
            .onSizeChanged { rowWidth = with(density) { it.width.toDp() } },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PokeCollectMenuChip(
            label = view.generation?.let { "Gen $it" } ?: "All gens",
            description = "Generation: " + (view.generation?.toString() ?: "all"),
            choices = listOf(MenuChoice("All", view.generation == null, { onSelectGeneration(null) }, count = "$caught/$total")) +
                generations.map { g ->
                    MenuChoice("Gen ${g.generation}", view.generation == g.generation, { onSelectGeneration(g.generation) }, count = "${g.caught}/${g.total}")
                },
            layout = MenuLayout.Grid,
            // The grid of generations is as wide as this row and the cards under it (it opens under
            // the first chip), so their edges line up and its shadow covers theirs.
            menuWidth = rowWidth,
        )
        PokeCollectMenuChip(
            label = view.show.label,
            description = "Show: " + view.show.spoken,
            choices = CaughtFilter.entries.map { filter ->
                MenuChoice(
                    filter.label,
                    filter == view.show,
                    { onShow(filter) },
                    count = when (filter) {
                        CaughtFilter.All -> inView.total
                        CaughtFilter.Have -> inView.caught
                        CaughtFilter.Missing -> inView.total - inView.caught
                    }.toString(),
                    mark = when (filter) {
                        CaughtFilter.All -> null
                        CaughtFilter.Have -> ChoiceMark.Tick
                        CaughtFilter.Missing -> ChoiceMark.DashedCircle
                    },
                )
            },
        )
        Spacer(Modifier.weight(1f))
        PokeCollectMenuChip(
            label = view.order.short,
            description = "Order: " + view.order.spoken,
            choices = CardOrder.entries.map { order ->
                MenuChoice(
                    order.long,
                    order == view.order,
                    { onOrderChange(order) },
                    description = order.spoken.replaceFirstChar { it.uppercase() },
                )
            },
            alignEnd = true,
        )
    }
}

private val CaughtFilter.label: String
    get() = when (this) {
        CaughtFilter.All -> "All cards"
        CaughtFilter.Have -> "Have"
        CaughtFilter.Missing -> "Missing"
    }

private val CaughtFilter.spoken: String
    get() = when (this) {
        CaughtFilter.All -> "all cards"
        CaughtFilter.Have -> "cards you have"
        CaughtFilter.Missing -> "cards you're missing"
    }

/** On the chip. */
private val CardOrder.short: String
    get() = when (this) {
        CardOrder.NumberUp -> "1–9"
        CardOrder.NumberDown -> "9–1"
        CardOrder.NameUp -> "A–Z"
        CardOrder.NameDown -> "Z–A"
    }

/** In the menu. */
private val CardOrder.long: String
    get() = when (this) {
        CardOrder.NumberUp -> "Number, 1–9"
        CardOrder.NumberDown -> "Number, 9–1"
        CardOrder.NameUp -> "Name, A–Z"
        CardOrder.NameDown -> "Name, Z–A"
    }

/** For screen readers, which read "1–9" badly. */
private val CardOrder.spoken: String
    get() = when (this) {
        CardOrder.NumberUp -> "number, lowest first"
        CardOrder.NumberDown -> "number, highest first"
        CardOrder.NameUp -> "name, A to Z"
        CardOrder.NameDown -> "name, Z to A"
    }
