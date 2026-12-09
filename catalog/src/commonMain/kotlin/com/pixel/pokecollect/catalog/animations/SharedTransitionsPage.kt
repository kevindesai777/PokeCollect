package com.pixel.pokecollect.catalog.animations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.CardImageSize
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectCardImage
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.components.PokeCollectProgressBar
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.ProgressBarSize
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.motion.SharedKey
import com.pixel.pokecollect.designsystem.motion.SharedStage
import com.pixel.pokecollect.designsystem.motion.SharedTransitions
import com.pixel.pokecollect.designsystem.motion.sharedText
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor

/** The demo's challenges, as on home. Made up: the catalogue never shows real data. */
private class DemoChallenge(val id: Int, val title: String, val subtitle: String, val ticked: Int, val total: Int) {
    val fraction get() = ticked.toFloat() / total
    val percent get() = "${(fraction * 100).toInt()}%"
}

private val DemoChallenges = listOf(
    DemoChallenge(1, "Dex Challenge", "1,025 Pokémon", ticked = 312, total = 1025),
    DemoChallenge(2, "Perfect Order", "Master · POR", ticked = 88, total = 124),
)

/** The demo's keys, built the way the app builds its own: a data class per kind of thing. */
private data class DemoPart(val challenge: Int, val part: Part) : SharedKey {
    enum class Part { Box, Title, Percent, Bar }
}

@Composable
internal fun SharedTransitionsPage() {
    PageIntro(
        "Shared transitions",
        "What two screens both show travels from one to the other: it lifts off (its shadow grows), flies on a " +
            "curve and lands with a half press. A screen gives each thing a key, the same on both screens; the " +
            "component decides how it travels. A card opens into another card (Box: the new card wipes in from the " +
            "finger), a tag or a bar moves and resizes (Element), a card's picture keeps one frame as it changes " +
            "(Image), and a title grows without rewrapping (Text). Off while the phone asks for less motion.",
    )
    Section(
        "Card into screen",
        "Home's challenge card opening into its screen, as in the app: the card into the progress card, " +
            "the name into the title, the tag and the bar with them. Tap a card; Back closes it.",
    ) {
        var open by remember { mutableStateOf<DemoChallenge?>(null) }
        SharedTransitions(enabled = true, Modifier.widthIn(max = 420.dp)) {
            SharedStage(open, forward = { _, to -> to != null }) { shown ->
                if (shown == null) DemoHome(onOpen = { open = it }) else DemoScreen(shown, onBack = { open = null })
            }
        }
    }
    Section(
        "Card into its page",
        "A set's card opening into its page, as in the app (Element): the same image moves and grows, and " +
            "the page around it fades in. Tap a card; tap the big one to close it.",
    ) {
        CardIntoPage()
    }
}

/** A binder page's cards, as placeholders: the catalogue never shows card art. */
private class DemoCard(val number: String, val name: String, val type: String)

private val DemoCards = listOf(
    DemoCard("004", "Charmander", "fire"),
    DemoCard("007", "Squirtle", "water"),
    DemoCard("001", "Bulbasaur", "grass"),
)

/** A card's image wherever it shows: the tile and the card's page. */
private data class DemoArt(val number: String) : SharedKey

@Composable
private fun CardIntoPage() {
    var open by remember { mutableStateOf<DemoCard?>(null) }
    SharedTransitions(enabled = true, Modifier.widthIn(max = 420.dp)) {
        SharedStage(open, forward = { _, to -> to != null }) { shown ->
            if (shown == null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (card in DemoCards) {
                        PokeCollectCardImage(
                            number = card.number,
                            type = card.type,
                            modifier = Modifier.weight(1f),
                            size = CardImageSize.Tile,
                            contentDescription = card.name,
                            onClick = { open = card },
                            sharedKey = DemoArt(card.number),
                        )
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PokeCollectCardImage(
                        number = shown.number,
                        type = shown.type,
                        modifier = Modifier.fillMaxWidth(0.7f),
                        size = CardImageSize.Large,
                        contentDescription = shown.name,
                        onClick = { open = null },
                        sharedKey = DemoArt(shown.number),
                    )
                    Text(shown.name, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}

@Composable
private fun DemoHome(onOpen: (DemoChallenge) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("PokeCollect", style = MaterialTheme.typography.titleLarge)
        for (challenge in DemoChallenges) {
            PokeCollectCard(onClick = { onOpen(challenge) }, sharedKey = DemoPart(challenge.id, DemoPart.Part.Box)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            challenge.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedText(DemoPart(challenge.id, DemoPart.Part.Title)),
                        )
                        Text(challenge.subtitle, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
                    }
                    PokeCollectTag(challenge.percent, style = TagStyle.Accent, sharedKey = DemoPart(challenge.id, DemoPart.Part.Percent))
                }
                PokeCollectProgressBar(challenge.fraction, size = ProgressBarSize.Small, sharedKey = DemoPart(challenge.id, DemoPart.Part.Bar))
                Text("${challenge.ticked} / ${challenge.total}", style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
            }
        }
    }
}

@Composable
private fun DemoScreen(challenge: DemoChallenge, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PokeCollectIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, size = IconButtonSize.Small)
            Text(
                challenge.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).wrapContentWidth(Alignment.Start).sharedText(DemoPart(challenge.id, DemoPart.Part.Title)),
            )
        }
        PokeCollectCard(Modifier.padding(top = 6.dp), CardStyle.Feature, sharedKey = DemoPart(challenge.id, DemoPart.Part.Box)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                    Text("${challenge.ticked}", style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
                    Text(" / ${challenge.total}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.alignByBaseline())
                }
                PokeCollectTag(challenge.percent, style = TagStyle.Accent, sharedKey = DemoPart(challenge.id, DemoPart.Part.Percent))
            }
            PokeCollectProgressBar(challenge.fraction, sharedKey = DemoPart(challenge.id, DemoPart.Part.Bar))
        }
    }
}
