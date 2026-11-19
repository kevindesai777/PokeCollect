package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectProgressBar
import com.pixel.pokecollect.designsystem.components.PokeCollectSegmentedControl
import com.pixel.pokecollect.designsystem.components.PokeCollectSpinner
import com.pixel.pokecollect.designsystem.components.PokeCollectTag
import com.pixel.pokecollect.designsystem.components.ProgressBarSize
import com.pixel.pokecollect.designsystem.components.TagStyle
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

@Composable
internal fun ProgressPage() {
    PageIntro(
        "Progress",
        "A progress bar when how far along is known, a spinner when it isn't. A screen reader hears the " +
            "bar's percentage, and the spinner's text with \"in progress\".",
    )
    Section(
        "Progress bar",
        "Flat, Pill corners, a yellow fill with an ink line where it ends. Full width; the size sets the height. " +
            "Pick a value to see the ends.",
    ) {
        val values = listOf(0f, 0.01f, 0.39f, 1f)
        var chosen by remember { mutableIntStateOf(2) }
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PokeCollectSegmentedControl(values.map { "${(it * 100).toInt()}%" }, chosen, { chosen = it })
            ProgressBarSize.entries.forEach { size ->
                Specimen(size.name, size.spec, size.use) {
                    PokeCollectProgressBar(values[chosen], size = size)
                }
            }
        }
    }
    Section(
        "Spinner",
        "Always with text saying what's happening, in mono. The spinner is yellow where the text is light and " +
            "black where it's dark, so it shows on every card and in both themes.",
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Specimen("On the page", "PokeColors.OnSurface text", "Not used yet.") {
                PokeCollectSpinner("Loading Gemma…")
            }
            CardStyle.entries.forEach { style ->
                Specimen("On a ${style.name} card", "", style.spinnerUse) {
                    PokeCollectCard(style = style) { PokeCollectSpinner("Loading Gemma…") }
                }
            }
        }
    }
    Section("In the app", "The collection's progress card, and the model card while Google Play delivers the model.") {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PokeCollectCard(style = CardStyle.Feature) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                        Text("397", style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
                        Text(" / 1,025 caught", style = MaterialTheme.typography.titleSmall, modifier = Modifier.alignByBaseline())
                    }
                    PokeCollectTag("38%", style = TagStyle.Accent)
                }
                PokeCollectProgressBar(397f / 1025)
            }
            PokeCollectCard(style = CardStyle.Terminal) {
                Text("GETTING THE MODEL", style = MaterialTheme.typography.labelMedium, color = LocalMutedContentColor.current)
                PokeCollectSpinner("Downloading Gemma · 231 of 584 MB")
                PokeCollectProgressBar(231f / 584, size = ProgressBarSize.Small)
                Text(
                    "Google Play downloads it once. After that, everything runs on this phone, offline.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = monoFontFamily()),
                    color = LocalMutedContentColor.current,
                )
            }
        }
    }
}

@Composable
private fun Specimen(title: String, spec: String, use: String, content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        if (spec.isNotEmpty()) {
            Text(
                spec,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                color = PokeColors.OnSurfaceVariant,
            )
        }
        Text(use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
    }
}

private val ProgressBarSize.spec: String
    get() = when (this) {
        ProgressBarSize.Small -> "12 dp"
        ProgressBarSize.Large -> "20 dp"
    }

private val ProgressBarSize.use: String
    get() = when (this) {
        ProgressBarSize.Small -> "A line among text: the model download."
        ProgressBarSize.Large -> "The bar a card is about: the collection's progress."
    }

private val CardStyle.spinnerUse: String
    get() = when (this) {
        CardStyle.Terminal -> "The model card: loading, thinking, downloading."
        else -> "Not used yet."
    }
