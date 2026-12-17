package com.pixel.pokecollect.ui

import androidx.compose.material.icons.outlined.Brush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CatchingPokemon
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.components.ButtonSize
import com.pixel.pokecollect.designsystem.components.ButtonStyle
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.PokeCollectButton
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.components.PokeCollectProgressBar
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.ProgressBarSize
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.motion.sharedText
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors

/**
 * What the person tracks, in the order added, each with its bar and breakdown. With nothing tracked
 * it's the first question instead (new installs, and 1.2 users who never ticked anything).
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    /** A challenge's card was tapped. */
    onOpen: (ChallengeSummary) -> Unit,
    onTrack: () -> Unit,
    onStartDex: () -> Unit,
    onPickSet: () -> Unit,
    onPickIllustrator: () -> Unit,
    onAbout: () -> Unit,
) {
    ReportFullyDrawnWhen { state is HomeUiState.Ready }
    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 20.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenTitle("PokeCollect") {
                PokeCollectIconButton(Icons.Outlined.Info, "About", onAbout, size = IconButtonSize.Small)
            }
        }
        if (state !is HomeUiState.Ready) return@LazyColumn
        if (state.challenges.isEmpty()) {
            item { TrackChoices(dexTracked = false, onStartDex = onStartDex, onPickSet = onPickSet, onPickIllustrator = onPickIllustrator) }
            return@LazyColumn
        }
        items(state.challenges, key = { it.challengeId }) { ChallengeCard(it, onClick = { onOpen(it) }) }
        item {
            PokeCollectButton(
                "Track something",
                onTrack,
                Modifier.fillMaxWidth().padding(top = 6.dp),
                ButtonSize.Large,
                ButtonStyle.Secondary,
                icon = Icons.Default.Add,
            )
        }
    }
}

/** A tracked challenge. It opens into its screen: the card into the progress card, the name into the title. */
@Composable
private fun ChallengeCard(challenge: ChallengeSummary, onClick: () -> Unit) {
    val fraction = if (challenge.total == 0) 0f else challenge.ticked.toFloat() / challenge.total
    fun part(part: ChallengePart.Part) = ChallengePart(challenge.route, part)
    PokeCollectCard(onClick = onClick, sharedKey = part(ChallengePart.Part.Box)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (challenge.illustrator) {
                // An illustrator has no logo: a brush stands where a set's is (Kevin, 2026-12-17), the same for everyone.
                Box(Modifier.size(width = 72.dp, height = 40.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Brush, contentDescription = null, modifier = Modifier.size(32.dp))
                }
            } else if (challenge.logoUrl != null || challenge.code != null) {
                SetLogo(challenge.logoUrl, challenge.code, Modifier.size(width = 72.dp, height = 40.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    challenge.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sharedText(part(ChallengePart.Part.Title)),
                )
                Text(challenge.subtitle, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
            }
            PokeCollectTag("${(fraction * 100).toInt()}%", style = TagStyle.Accent, sharedKey = part(ChallengePart.Part.Percent))
        }
        PokeCollectProgressBar(fraction, size = ProgressBarSize.Small, sharedKey = part(ChallengePart.Part.Progress))
        Text(
            "${challenge.ticked.withThousands()} / ${challenge.total.withThousands()}" +
                (challenge.breakdown?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.bodySmall,
            color = LocalMutedContentColor.current,
        )
    }
}

/**
 * "What do you want to track?": the Dex Challenge, a set or an illustrator (Kevin, 2026-12-17). On the empty home,
 * and behind "Track something", without the Dex Challenge once it's tracked.
 */
@Composable
internal fun TrackChoices(dexTracked: Boolean, onStartDex: () -> Unit, onPickSet: () -> Unit, onPickIllustrator: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("What do you want to track?", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Track as many things as you like. You can add another later.",
            style = MaterialTheme.typography.bodyMedium,
            color = PokeColors.OnSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        if (!dexTracked) {
            Choice(
                Icons.Outlined.CatchingPokemon,
                "Dex Challenge",
                "A card of every Pokémon, any card will do. Tick them, or say them.",
                onStartDex,
            )
        }
        Choice(
            Icons.Outlined.Style,
            "A set",
            "Every card of one set, or its master set with every version from packs.",
            onPickSet,
        )
        Choice(
            Icons.Outlined.Brush,
            "An illustrator",
            "Every card one artist drew, across every set.",
            onPickIllustrator,
        )
    }
}

@Composable
private fun Choice(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    PokeCollectCard(style = CardStyle.Feature, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
