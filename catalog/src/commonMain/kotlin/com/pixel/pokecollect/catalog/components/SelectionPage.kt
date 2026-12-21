package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.CheckboxSize
import com.pixel.pokecollect.designsystem.components.ChoiceMark
import com.pixel.pokecollect.designsystem.components.MenuChoice
import com.pixel.pokecollect.designsystem.components.MenuLayout
import com.pixel.pokecollect.designsystem.components.PokeCollectCardRow
import com.pixel.pokecollect.designsystem.components.PokeCollectCheckbox
import com.pixel.pokecollect.designsystem.components.PokeCollectMenuChip
import com.pixel.pokecollect.designsystem.components.PokeCollectSegmentedControl
import com.pixel.pokecollect.designsystem.components.PokeCollectSwitch
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

@Composable
internal fun SelectionPage() {
    PageIntro(
        "Selection controls",
        "Tick boxes, switches, segmented controls and menu chips. Each draws its own states; " +
            "a screen reader hears a checkbox, a switch, radio buttons or a drop-down list.",
    )
    Section(
        "Checkbox",
        "Flat, Tick corners, green with a black tick when checked. Tap these.",
    ) {
        SpecimenRow {
            var medium by remember { mutableStateOf(true) }
            Specimen("Medium", "30 dp · tick 22", "On a card row, and each row of Tick in bulk.") {
                PokeCollectCheckbox(medium, { medium = it })
            }
            var small by remember { mutableStateOf(true) }
            Specimen("Small", "22 dp · tick 16", "A mark beside text: Have, in the Show menu.") {
                PokeCollectCheckbox(small, { small = it }, size = CheckboxSize.Small)
            }
            Specimen("Disabled", "page colour · muted tick", "A row of Tick in bulk that's all ticked already. Taps do nothing.") {
                PokeCollectCheckbox(true, onCheckedChange = {}, enabled = false)
            }
        }
    }
    Section(
        "In a row",
        "Pass null for onCheckedChange and make the row toggleable instead: the whole row is the touch target, " +
            "and a screen reader hears one checkbox named by the row's text. PokeCollectCardRow is built this way, " +
            "and so are Tick in bulk's check box rows and the level step's switch rows (inside a section, no box of " +
            "their own); the switch row is sketched here until it's a component.",
    ) {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            var caught by remember { mutableStateOf(false) }
            PokeCollectCardRow("Bulbasaur", 1, 1, listOf("grass", "poison"), caught, { caught = it })
            var effects by remember { mutableStateOf(true) }
            RowSketch(Modifier.toggleable(effects, role = Role.Switch) { effects = it }) {
                Column(Modifier.weight(1f)) {
                    Text("Catch animations", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "An effect for the card's type when you catch it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PokeColors.OnSurfaceVariant,
                    )
                }
                PokeCollectSwitch(effects, onCheckedChange = null)
            }
        }
    }
    Section("Switch", "Raised; yellow when on, the knob black when off. The knob slides.") {
        SpecimenRow {
            var on by remember { mutableStateOf(true) }
            Specimen("PokeCollectSwitch", "52 × 30 dp · knob 20", "About → Motion.") {
                PokeCollectSwitch(on, { on = it })
            }
        }
    }
    Section(
        "Segmented control",
        "One choice out of a few, side by side. Full width, 48 dp tall, Small corners, Raised; the chosen one is yellow.",
    ) {
        var appearance by remember { mutableIntStateOf(0) }
        Column(Modifier.widthIn(max = 460.dp)) {
            PokeCollectSegmentedControl(listOf("System", "Light", "Dark"), appearance, { appearance = it })
        }
    }
    Section(
        "Menu chip",
        "Shows a value and opens a menu of choices; choosing one closes it. The first choice is the default: once " +
            "another is chosen, the chip turns yellow and sinks into its shadow. Menus are High.",
    ) {
        var show by remember { mutableIntStateOf(0) }
        var order by remember { mutableIntStateOf(0) }
        var gen by remember { mutableIntStateOf(0) }
        val shows = listOf("All cards" to "1025", "Have" to "397", "Missing" to "628")
        val marks = listOf(null, ChoiceMark.Tick, ChoiceMark.DashedCircle)
        val orders = listOf("Number, 1–9" to "1–9", "Number, 9–1" to "9–1", "Name, A–Z" to "A–Z", "Name, Z–A" to "Z–A")
        val gens = listOf("All" to "397/1025") + (1..9).map { "Gen $it" to "${it * 7}/${100 + it * 5}" }
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PokeCollectMenuChip(
                    label = if (gen == 0) "All gens" else gens[gen].first,
                    description = "Generation",
                    choices = gens.mapIndexed { i, (text, count) -> MenuChoice(text, i == gen, { gen = i }, count = count) },
                    layout = MenuLayout.Grid,
                    menuWidth = 420.dp,
                )
                PokeCollectMenuChip(
                    label = shows[show].first,
                    description = "Show",
                    choices = shows.mapIndexed { i, (text, count) -> MenuChoice(text, i == show, { show = i }, count = count, mark = marks[i]) },
                )
                Spacer(Modifier.weight(1f))
                PokeCollectMenuChip(
                    label = orders[order].second,
                    description = "Order",
                    choices = orders.mapIndexed { i, (text, _) -> MenuChoice(text, i == order, { order = i }) },
                    alignEnd = true,
                )
            }
            Text(
                "MenuLayout.Grid (generations) · MenuLayout.List with ChoiceMark (Show) · MenuLayout.List, alignEnd (order)",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                color = PokeColors.OnSurfaceVariant,
            )
        }
    }
}

/** A switch row drawn by hand, until it's a component. */
@Composable
private fun RowSketch(behaviour: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .brutal(PokeColors.Surface, PokeShapes.Medium, PokeElevation.Raised)
            .clip(PokeShapes.Medium) // keeps the row's ripple inside its rounded box
            .then(behaviour)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun SpecimenRow(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        itemVerticalAlignment = Alignment.Top,
    ) { content() }
}

@Composable
private fun Specimen(title: String, spec: String, use: String, content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        Text(
            spec,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
            color = PokeColors.OnSurfaceVariant,
        )
        Text(use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
    }
}
