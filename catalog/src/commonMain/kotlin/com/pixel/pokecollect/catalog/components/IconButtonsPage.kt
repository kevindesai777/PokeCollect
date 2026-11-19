package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.IconButtonStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectFab
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.components.spec
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

@Composable
internal fun IconButtonsPage() {
    PageIntro(
        "Icon buttons",
        "A square button with one icon, and the floating mic button. Every icon button needs a description for " +
            "screen readers, and every size keeps a 48 dp touch target.",
    )
    Section("Sizes", "Small corners and Raised at every size; the size sets the box and the icon.") {
        SpecimenRow {
            IconButtonSize.entries.forEach { size ->
                val (box, icon) = size.spec
                Specimen(size.name, "${box.value.toInt()} dp · icon ${icon.value.toInt()}", size.use) {
                    Box(Modifier.height(64.dp), contentAlignment = Alignment.CenterStart) {
                        PokeCollectIconButton(Icons.Default.Mic, "Speak", {}, size = size)
                    }
                }
            }
        }
    }
    Section("Styles") {
        SpecimenRow {
            Specimen("Primary", "PokeColors.Primary", "The action the field is about: send.") {
                PokeCollectIconButton(Icons.Default.ArrowUpward, "Ask", {}, style = IconButtonStyle.Primary)
            }
            Specimen("Secondary", "PokeColors.Surface", "Everything else: back, about, the mic.") {
                PokeCollectIconButton(Icons.Default.Mic, "Speak", {})
            }
            Specimen("Stop", "PokeColors.Error", "Stops something that's running: the mic while it listens.") {
                PokeCollectIconButton(Icons.Default.Stop, "Done", {}, style = IconButtonStyle.Stop)
            }
            Specimen("Plain", "no box", "A small action inside a field: clear. A ripple, since there's no shadow.") {
                PokeCollectIconButton(Icons.Default.Close, "Clear search", {}, size = IconButtonSize.Small, style = IconButtonStyle.Plain)
            }
        }
    }
    Section("States", "Press and hold: boxed buttons sink into their shadow.") {
        SpecimenRow {
            Specimen("Enabled", null, null) {
                PokeCollectIconButton(Icons.Default.ArrowUpward, "Ask", {}, style = IconButtonStyle.Primary)
            }
            Specimen("Disabled", null, "Flat, the page colour, a muted icon. Send is disabled while the field is empty.") {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    PokeCollectIconButton(Icons.Default.ArrowUpward, "Ask", {}, style = IconButtonStyle.Primary, enabled = false)
                    PokeCollectIconButton(Icons.Default.Close, "Clear search", {}, size = IconButtonSize.Small, style = IconButtonStyle.Plain, enabled = false)
                }
            }
        }
    }
    Section("Floating mic button", "Its own component: 76 dp, Fab corners, High elevation, always yellow. There's one.") {
        Specimen("PokeCollectFab", "76 dp · icon 38 · Fab corners · High", "Bottom right of the collection: say your cards.") {
            PokeCollectFab(Icons.Default.Mic, "Say your cards", {})
        }
    }
    Section("In the app", "The fields and the top bar are sketched here until they're components.") {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Specimen("Top bar", "Small · Secondary", "Back on Ask and About; About on the collection.") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PokeCollectIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", {}, size = IconButtonSize.Small)
                    Text("Ask", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    PokeCollectIconButton(Icons.Outlined.Info, "About", {}, size = IconButtonSize.Small)
                }
            }
            Specimen("Search field", "Small · Plain", "Clear appears once there's text.") {
                Field(height = 60) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("pikachu", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    PokeCollectIconButton(Icons.Default.Close, "Clear search", {}, size = IconButtonSize.Small, style = IconButtonStyle.Plain)
                }
            }
            Specimen("Question field", "Medium · Secondary and Primary", "The mic turns into Stop while it listens.") {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    QuestionField("Ask, or name the cards you got", listening = false, empty = true)
                    QuestionField("pikachu eevee", listening = false, empty = false)
                    QuestionField("Listening…", listening = true, empty = false)
                }
            }
        }
    }
}

@Composable
private fun QuestionField(text: String, listening: Boolean, empty: Boolean) {
    Field(height = 64) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (empty) PokeColors.OnSurfaceVariant else PokeColors.OnSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        PokeCollectIconButton(
            if (listening) Icons.Default.Stop else Icons.Default.Mic,
            if (listening) "Done" else "Speak",
            {},
            style = if (listening) IconButtonStyle.Stop else IconButtonStyle.Secondary,
        )
        Spacer(Modifier.width(10.dp))
        PokeCollectIconButton(Icons.Default.ArrowUpward, "Ask", {}, style = IconButtonStyle.Primary, enabled = !empty)
    }
}

/** A text field's box, drawn by hand until fields are a component. */
@Composable
private fun Field(height: Int, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height.dp)
            .brutal(PokeColors.Surface, PokeShapes.Medium, PokeElevation.Lifted)
            .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun SpecimenRow(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) { content() }
}

@Composable
private fun Specimen(title: String, spec: String?, use: String?, content: @Composable () -> Unit) {
    Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
        Column(Modifier.widthIn(max = 200.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (spec != null) {
                Text(
                    spec,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
                    color = PokeColors.OnSurfaceVariant,
                )
            }
            if (use != null) {
                Text(use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
            }
        }
    }
}

private val IconButtonSize.use: String
    get() = when (this) {
        IconButtonSize.Small -> "Top bars; Plain inside a field."
        IconButtonSize.Medium -> "Inside the question field."
        IconButtonSize.Large -> "Not used by a screen yet."
    }
