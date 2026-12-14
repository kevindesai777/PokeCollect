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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.components.CardSize
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.PokeCollectTextField
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.components.TextFieldStyle
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors

private val ListPadding = PaddingValues(start = 16.dp, end = 20.dp, bottom = 40.dp)

/** The two choices behind "Track something", while the Dex Challenge isn't tracked. */
@Composable
fun TrackScreen(onBack: () -> Unit, onStartDex: () -> Unit, onPickSet: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(PokeColors.Background).safeDrawingPadding(),
        contentPadding = ListPadding,
    ) {
        item { ScreenTitle("Track something", onBack = onBack) }
        item { TrackChoices(dexTracked = false, onStartDex = onStartDex, onPickSet = onPickSet) }
    }
}

/** Search by name, code or alias, or open an era (Kevin: no era chips). */
@Composable
fun PickSetScreen(
    state: TrackUiState,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenEra: (eraId: String) -> Unit,
    onPickSet: (SetRow) -> Unit,
    onBack: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(PokeColors.Background).safeDrawingPadding(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenTitle("Track a set", onBack = onBack) }
        item {
            PokeCollectTextField(query, onQueryChange, "Set name or code (POR, 151…)", style = TextFieldStyle.Search)
        }
        if (state !is TrackUiState.Ready) return@LazyColumn
        if (state.searching) {
            if (state.results.isEmpty()) {
                item {
                    Text(
                        "No set matches “${query.trim()}”",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 16.dp, start = 4.dp),
                    )
                }
            }
            items(state.results, key = { it.set.id }) { SetRowCard(it, onClick = { onPickSet(it) }) }
        } else {
            item { SectionLabel("Eras") }
            items(state.eras, key = { it.era.id }) { era ->
                PokeCollectCard(size = CardSize.Small, onClick = { onOpenEra(era.era.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(era.era.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${era.years} · ${era.sets.size} ${if (era.sets.size == 1) "set" else "sets"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalMutedContentColor.current,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }
        }
    }
}

/** One era's sets, newest first. */
@Composable
fun EraSetsScreen(state: TrackUiState, eraId: String, onPickSet: (SetRow) -> Unit, onBack: () -> Unit) {
    val era = (state as? TrackUiState.Ready)?.eras?.firstOrNull { it.era.id == eraId }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(PokeColors.Background).safeDrawingPadding(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenTitle(era?.era?.name ?: "", onBack = onBack) }
        if (era != null) items(era.sets, key = { it.set.id }) { SetRowCard(it, onClick = { onPickSet(it) }) }
    }
}

/** A set in the picker: logo, name, code, month and counts. A tracked one says so, and opens it. */
@Composable
private fun SetRowCard(row: SetRow, onClick: () -> Unit) {
    PokeCollectCard(size = CardSize.Small, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SetLogo(row.logoUrl, row.set.code, Modifier.size(width = 72.dp, height = 40.dp))
            Column(Modifier.weight(1f)) {
                Text(row.set.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(row.set.code, row.month).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalMutedContentColor.current,
                )
                Text(
                    "${row.cards} cards · ${row.master} master",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalMutedContentColor.current,
                )
            }
            if (row.challengeId != null) PokeCollectTag("Tracking", style = TagStyle.Positive)
        }
    }
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = PokeColors.OnSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
    )
}
