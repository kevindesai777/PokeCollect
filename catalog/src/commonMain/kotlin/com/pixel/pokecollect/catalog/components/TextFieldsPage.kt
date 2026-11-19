package com.pixel.pokecollect.catalog.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.components.FieldAction
import com.pixel.pokecollect.designsystem.components.IconButtonStyle
import com.pixel.pokecollect.designsystem.components.PokeCollectTextField
import com.pixel.pokecollect.designsystem.components.TextFieldStyle
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily

@Composable
internal fun TextFieldsPage() {
    PageIntro(
        "Text fields",
        "A text field in a Lifted box, with its buttons inside at the end. The style says what the field is for, " +
            "and sets the icon, the lines, the keyboard and how big the buttons are. Type in these.",
    )
    Section("Styles") {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            var query by remember { mutableStateOf("") }
            Specimen(
                "Search",
                "60 dp · Small buttons · one line",
                "A search icon, and a clear button once there's text. No autocorrect: it would \"fix\" card " +
                    "names. Results follow the typing, so the keyboard's search key only closes the keyboard.",
            ) {
                PokeCollectTextField(query, { query = it }, "Find a card or ask", style = TextFieldStyle.Search)
            }
            var message by remember { mutableStateOf("") }
            Specimen(
                "Message",
                "at least 68 dp · Medium buttons · grows",
                "The keyboard's action key sends. The field grows as the text wraps.",
            ) {
                PokeCollectTextField(message, { message = it }, "Ask, or name the cards you got", onSubmit = { message = "" })
            }
        }
    }
    Section(
        "Buttons inside",
        "Only two kinds fit, and the field sets their size: a small text button, or an icon button of any style. " +
            "Their shadows sit 4 dp inside the border: 3 dp border, 4 dp of air, 3 dp shadow.",
    ) {
        Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            var query by remember { mutableStateOf("pikachu") }
            Specimen("FieldAction.Button", "ButtonSize.Small", "Ask in the search field: takes the text to the Ask screen.") {
                PokeCollectTextField(
                    query,
                    { query = it },
                    "Find a card or ask",
                    style = TextFieldStyle.Search,
                    actions = listOf(FieldAction.Button("Ask") {}),
                )
            }
            var message by remember { mutableStateOf("") }
            var listening by remember { mutableStateOf(false) }
            Specimen(
                "FieldAction.Icon",
                "IconButtonSize.Medium in a Message field",
                "The mic turns into Stop while it listens (tap it). Send is disabled while the field is empty.",
            ) {
                PokeCollectTextField(
                    message,
                    { message = it },
                    if (listening) "Listening…" else "Ask, or name the cards you got",
                    enabled = !listening,
                    onSubmit = { message = "" },
                    actions = listOf(
                        FieldAction.Icon(
                            if (listening) Icons.Default.Stop else Icons.Default.Mic,
                            if (listening) "Done" else "Speak",
                            { listening = !listening },
                            style = if (listening) IconButtonStyle.Stop else IconButtonStyle.Secondary,
                        ),
                        FieldAction.Icon(
                            Icons.Default.ArrowUpward,
                            "Ask",
                            { message = "" },
                            IconButtonStyle.Primary,
                            enabled = !listening && message.isNotBlank(),
                        ),
                    ),
                )
            }
        }
    }
    Section(
        "Disabled",
        "While the app is busy (the model is thinking, or the mic is listening) the text can't be edited. " +
            "The field looks the same; its buttons say what's going on.",
    ) {
        Column(Modifier.widthIn(max = 460.dp)) {
            PokeCollectTextField(
                "How many fire types do I have?",
                {},
                "Ask, or name the cards you got",
                enabled = false,
                actions = listOf(
                    FieldAction.Icon(Icons.Default.Mic, "Speak", {}, enabled = false),
                    FieldAction.Icon(Icons.Default.ArrowUpward, "Ask", {}, IconButtonStyle.Primary, enabled = false),
                ),
            )
        }
    }
}

@Composable
private fun Specimen(title: String, spec: String, use: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
