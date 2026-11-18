package com.pixel.pokecollect.catalog.foundations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import kotlin.math.roundToInt

private const val SAMPLE = "Charizard · 397 / 1,025 caught"

/** Material 3's fifteen slots, in its order. */
private fun Typography.slots(): List<Pair<String, TextStyle>> = listOf(
    "displayLarge" to displayLarge, "displayMedium" to displayMedium, "displaySmall" to displaySmall,
    "headlineLarge" to headlineLarge, "headlineMedium" to headlineMedium, "headlineSmall" to headlineSmall,
    "titleLarge" to titleLarge, "titleMedium" to titleMedium, "titleSmall" to titleSmall,
    "bodyLarge" to bodyLarge, "bodyMedium" to bodyMedium, "bodySmall" to bodySmall,
    "labelLarge" to labelLarge, "labelMedium" to labelMedium, "labelSmall" to labelSmall,
)

@Composable
internal fun TypePage() {
    PageIntro(
        "Type",
        "Space Grotesk for everything, JetBrains Mono for numbers and model output. The scale still uses " +
            "Material 3's slot names; slots the theme doesn't set fall back to Material's default typeface.",
    )
    val slots = MaterialTheme.typography.slots()
    Section("Scale", "${slots.count { it.second.isOurs() }} of ${slots.size} slots set by the theme.") {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            slots.forEach { (name, style) -> TypeRow(name, style) }
        }
    }
    Section(
        "Characters the app uses",
        "The web has no system fonts to fall back on, so a character missing from the bundled fonts shows as a box.",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val names = "Nidoran♀ Nidoran♂ Farfetch’d Flabébé Type: Null Mr. Mime Porygon-Z"
            val marks = "“quotes” ‘single’ 1–9 · … é É ✓ ×"
            Text(names, style = MaterialTheme.typography.bodyLarge)
            Text(marks, style = MaterialTheme.typography.bodyLarge)
            Text("$names  $marks", style = MaterialTheme.typography.bodyLarge.copy(fontFamily = monoFontFamily()))
        }
    }
}

@Composable
private fun TypeRow(name: String, style: TextStyle) {
    val ours = style.isOurs()
    Column(
        Modifier
            .fillMaxWidth()
            .brutal(PokeColors.Surface, PokeShapes.Medium, PokeElevation.Raised)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val meta = "$name · ${sp(style.fontSize)}/${sp(style.lineHeight)} sp · ${weight(style.fontWeight)}" +
            (if (style.letterSpacing.value != 0f) " · tracking ${style.letterSpacing.value}" else "") +
            (if (ours) "" else " · not set: Material default")
        Text(
            meta,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = monoFontFamily()),
            color = if (ours) PokeColors.OnSurfaceVariant else PokeColors.Error,
        )
        Text(SAMPLE, style = style, maxLines = 1)
    }
}

/** Set by our theme, rather than Material's default (which uses the generic sans-serif). */
private fun TextStyle.isOurs(): Boolean =
    fontFamily != null && fontFamily != FontFamily.SansSerif && fontFamily != FontFamily.Default

private fun sp(unit: TextUnit): String {
    val v = unit.value
    return if (v == v.roundToInt().toFloat()) v.roundToInt().toString() else ((v * 10).roundToInt() / 10f).toString()
}

private fun weight(w: FontWeight?): String = when (w?.weight) {
    null -> "default"
    400 -> "Regular"
    500 -> "Medium"
    700 -> "Bold"
    else -> w.weight.toString()
}
