package com.pixel.pokecollect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.data.SetReverses
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.ButtonStyle
import com.pixel.pokecollect.designsystem.components.CardSize
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectCheckbox
import com.pixel.pokecollect.designsystem.components.PokeCollectSection
import com.pixel.pokecollect.designsystem.components.PokeCollectSwitch
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors

/**
 * Set or Master, each with its count, and the set's own switches (Kevin, 2026-12-10). Under the Set card,
 * "Set includes": its rarity groups above the regular cards, counted at either level (Kevin, 2026-12-16). It
 * starts closed, with a line saying what's left out, so the step reads as a choice of two.
 * Under the Master card, its pattern reverses while Master is chosen, then its subsets at either level. The
 * level decides reverse holos, so there's no reverse switch, and nothing but "Set includes" is folded. A few sets
 * have no switches at all. Before
 * tracking a set, and later from its screen. Switches change what's counted, never the ticks.
 * Before tracking, "Preview the set" above Start tracking opens its cards (Kevin, 2026-12-13).
 *
 * An illustrator's step is the same (Kevin, 2026-12-17): "Includes" under Set, and "Also collect" is their Black Star
 * Promos and McDonald's cards. A card says what's covered: pack prints, not stamped, trainer-kit or Japanese-only
 * cards.
 */
@Composable
fun LevelScreen(
    state: LevelUiState,
    onLevelChange: (ChallengeLevel) -> Unit,
    onSwitchChange: (key: String, on: Boolean) -> Unit,
    /** The set's cards as a binder page, before tracking it. */
    onPreview: () -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
) {
    val ready = state as? LevelUiState.Ready
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(PokeColors.Background).safeDrawingPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 20.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle(ready?.title ?: "", onBack = onBack) }
        if (ready == null) return@LazyColumn
        item {
            Text(if (ready.ofIllustrator) "How do you want to collect them?" else "How do you want to collect it?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
        }
        item {
            LevelChoice(
                "Set",
                "One of each card.",
                count = "${ready.setTotal} cards",
                chosen = ready.level == ChallengeLevel.Set,
                onClick = { onLevelChange(ChallengeLevel.Set) },
            )
        }
        // Under the Set card, not after Master (Kevin, 2026-12-16): these decide which cards are the set, and
        // Master's own switches come under Master. Closed until opened, so the step stays a choice of two; its
        // summary says what's left out.
        if (ready.rarities.isNotEmpty()) {
            item(key = "rarities") {
                var open by rememberSaveable { mutableStateOf(false) }
                PokeCollectSection(if (ready.ofIllustrator) "Includes" else "Set includes", ready.raritySummary, expanded = open, onExpandedChange = { open = it }) {
                    ready.rarities.forEach { option -> SwitchRow(option, onChange = { onSwitchChange(option.key, it) }) }
                }
            }
        }
        item {
            LevelChoice(
                "Master",
                when {
                    // An illustrator's cards span eras: 1st Editions from Neo and reverses from e-Card on (no set has both).
                    ready.reverses == SetReverses.BesideTheCard && ready.editions.isNotEmpty() ->
                        (listOf("Unlimited") + ready.editions).let { prints ->
                            "Every version from packs: each card's ${prints.dropLast(1).joinToString(", ")} and ${prints.last()} prints and its reverse holo."
                        }
                    ready.reverses == SetReverses.BesideTheCard -> "Every version from packs: each card and its reverse holo."
                    // "Unlimited, Shadowless and 1st Edition"
                    ready.editions.isNotEmpty() -> (listOf("Unlimited") + ready.editions).let { prints ->
                        "Every version from packs: each card's ${prints.dropLast(1).joinToString(", ")} and ${prints.last()} prints."
                    }
                    // Southern Islands, and promo sets whose reverses are cards of their own: Master is the Set level.
                    ready.reverses == SetReverses.OnlyPrint -> "Every version from packs. Each card here has just one."
                    ready.ofIllustrator -> "Every version from packs. None of these cards has a reverse holo."
                    else -> "Every version from packs. This set has no reverse holos."
                },
                count = "${ready.masterTotal} versions",
                chosen = ready.level == ChallengeLevel.Master,
                onClick = { onLevelChange(ChallengeLevel.Master) },
            )
        }
        if (ready.ownPrintTicks > 0) {
            item { OwnPrintNote(ready.ownPrintTicks, ready.ofIllustrator) }
        }
        if (ready.patterns.isNotEmpty()) {
            item(key = "patterns") {
                SwitchSection("Master includes", ready.patterns, onSwitchChange)
            }
        }
        if (ready.alsoCollect.isNotEmpty()) {
            item(key = "subsets") {
                SwitchSection("Also collect", ready.alsoCollect, onSwitchChange)
            }
        }
        // What an illustrator's challenge covers (Kevin, 2026-12-16: pack prints only, said on the level step).
        if (ready.ofIllustrator) {
            item(key = "scope") {
                PokeCollectCard(size = CardSize.Small) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("English cards from packs and promo sets", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Not stamped prints, trainer-kit or Japanese-only cards.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalMutedContentColor.current,
                        )
                    }
                }
            }
        }
        if (ready.tracked && (ready.rarities.isNotEmpty() || ready.patterns.isNotEmpty() || ready.alsoCollect.isNotEmpty())) {
            item {
                Text(
                    "Switching something off keeps your ticks; they just aren't counted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokeColors.OnSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        // A tracked set's own screen already shows its cards.
        if (!ready.tracked) {
            item {
                PokeCollectButton(
                    if (ready.ofIllustrator) "Preview the cards" else "Preview the set",
                    onPreview,
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    ButtonSize.Large,
                    ButtonStyle.Secondary,
                    icon = Icons.Outlined.GridView,
                )
            }
        }
        // Everything switched off (an illustrator's only cards are holo rares, say): nothing to collect, nothing to save.
        if (ready.setTotal == 0) {
            item {
                Text(
                    "Switch something back on: this leaves no card to collect.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PokeColors.OnSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        item {
            PokeCollectButton(
                if (ready.tracked) "Save" else "Start tracking",
                onConfirm,
                Modifier.fillMaxWidth().padding(top = if (ready.tracked) 8.dp else 0.dp),
                ButtonSize.Large,
                enabled = ready.setTotal > 0,
            )
        }
    }
}

/** A titled group of switches: the set's patterns, or its subsets. */
@Composable
private fun SwitchSection(title: String, options: List<SwitchOption>, onSwitchChange: (key: String, on: Boolean) -> Unit) {
    PokeCollectSection(title) {
        options.forEach { option -> SwitchRow(option, onChange = { onSwitchChange(option.key, it) }) }
    }
}

/** A level as a card: one node for screen readers, the chosen one ticked and highlighted. */
@Composable
private fun LevelChoice(title: String, description: String, count: String, chosen: Boolean, onClick: () -> Unit) {
    PokeCollectCard(
        modifier = Modifier.semantics(mergeDescendants = true) { selected = chosen },
        style = if (chosen) CardStyle.Feature else CardStyle.Plain,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(description, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
                Text(count, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
            }
            PokeCollectCheckbox(chosen, onCheckedChange = null)
        }
    }
}

/**
 * Moving from Set to Master: the Set level's tick recorded each card's own print, and the app
 * can't know which of them are really reverses (Kevin, 2026-12-03).
 */
@Composable
private fun OwnPrintNote(cards: Int, ofIllustrator: Boolean) {
    PokeCollectCard(style = CardStyle.Caution, size = CardSize.Small) {
        Text(
            (if (cards == 1) "1 card is" else "$cards cards are") +
                " ticked as their regular print. If any of yours are reverses, change them on the " +
                (if (ofIllustrator) "illustrator's" else "set's") + " page.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** A switch row: the whole row toggles (one node for screen readers). */
@Composable
private fun SwitchRow(option: SwitchOption, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(option.on, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(option.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
            Text(option.count, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
        }
        PokeCollectSwitch(option.on, onCheckedChange = null)
    }
}
