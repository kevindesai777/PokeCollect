package com.pixel.pokecollect.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixel.pokecollect.catalog.animations.CatchEffectsPage
import com.pixel.pokecollect.catalog.animations.FrameTimesPage
import com.pixel.pokecollect.catalog.animations.SharedTransitionsPage
import com.pixel.pokecollect.catalog.components.ButtonsPage
import com.pixel.pokecollect.catalog.components.CardImagePage
import com.pixel.pokecollect.catalog.components.CardRowPage
import com.pixel.pokecollect.catalog.components.CardsPage
import com.pixel.pokecollect.catalog.components.IconButtonsPage
import com.pixel.pokecollect.catalog.components.OverlaysPage
import com.pixel.pokecollect.catalog.components.ProgressPage
import com.pixel.pokecollect.catalog.components.SelectionPage
import com.pixel.pokecollect.catalog.components.TagsPage
import com.pixel.pokecollect.catalog.components.TextFieldsPage
import com.pixel.pokecollect.catalog.components.VersionSleevesPage
import com.pixel.pokecollect.catalog.foundations.ColorsPage
import com.pixel.pokecollect.catalog.foundations.ElevationPage
import com.pixel.pokecollect.catalog.foundations.ShapesPage
import com.pixel.pokecollect.catalog.foundations.TypePage
import com.pixel.pokecollect.designsystem.catcheffects.LocalCatchEffects
import com.pixel.pokecollect.designsystem.theme.PokeCollectTheme
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal
import com.pixel.pokecollect.designsystem.theme.contentColorOn

/** The catalogue's pages. The slug is the URL fragment, so a reviewer can link to one page. */
enum class Page(val title: String, val group: String) {
    Colours("Colours", "Foundations"),
    Type("Type", "Foundations"),
    Shapes("Shapes", "Foundations"),
    Elevation("Elevation", "Foundations"),
    Buttons("Buttons", "Components"),
    IconButtons("Icon buttons", "Components"),
    Tags("Tags", "Components"),
    Cards("Cards and sections", "Components"),
    TextFields("Text fields", "Components"),
    Selection("Selection controls", "Components"),
    Overlays("Menus, dialogs and messages", "Components"),
    Progress("Progress", "Components"),
    CardImage("Card image", "Components"),
    VersionSleeves("Version sleeves", "Components"),
    CardRow("Card row", "Components"),
    CatchEffects("Catch effects", "Animations"),
    SharedTransitions("Shared transitions", "Animations"),
    FrameTimes("Frame times", "Animations");

    /** The page name in kebab case: `#icon-buttons`. */
    val slug: String get() = name.replace(Regex("(?<=[a-z])(?=[A-Z])"), "-").lowercase()

    companion object {
        fun fromSlug(slug: String): Page? = entries.firstOrNull { it.slug == slug }
    }
}

/**
 * The whole catalogue: a header with the theme switch, the page list, and the page.
 * [initialDark] null follows the browser's setting.
 */
@Composable
fun Catalog(initialPage: Page, initialDark: Boolean?, onPageChange: (Page) -> Unit) {
    val systemDark = isSystemInDarkTheme()
    var dark by remember { mutableStateOf(initialDark ?: systemDark) }
    var page by remember { mutableStateOf(initialPage) }

    PokeCollectTheme(dark = dark) {
        BoxWithConstraints(Modifier.fillMaxSize().background(PokeColors.Background)) {
            val narrow = maxWidth < 600.dp
            val gutter = if (narrow) 16.dp else 32.dp
            // A new scroll position per page: switching pages starts at the top.
            key(page) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        Modifier
                            .widthIn(max = 1040.dp)
                            .fillMaxWidth()
                            .padding(start = gutter, end = gutter + 5.dp, top = 24.dp, bottom = 64.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Header(dark = dark, onDarkChange = { dark = it }, narrow = narrow)
                        PageList(page) {
                            page = it
                            onPageChange(it)
                        }
                        Spacer(Modifier.height(4.dp))
                        // Catch effects play on every page that has a card row; the web has no
                        // reduced-motion check (Kevin, 2026-11-19).
                        CompositionLocalProvider(LocalCatchEffects provides true) { PageContent(page) }
                    }
                }
            }
        }
    }
}

/** One page's content, without the header and the page list: also what the screenshot tests picture. */
@Composable
internal fun PageContent(page: Page) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        when (page) {
            Page.Colours -> ColorsPage()
            Page.Type -> TypePage()
            Page.Shapes -> ShapesPage()
            Page.Elevation -> ElevationPage()
            Page.Buttons -> ButtonsPage()
            Page.IconButtons -> IconButtonsPage()
            Page.Tags -> TagsPage()
            Page.Cards -> CardsPage()
            Page.TextFields -> TextFieldsPage()
            Page.Selection -> SelectionPage()
            Page.Overlays -> OverlaysPage()
            Page.Progress -> ProgressPage()
            Page.CardImage -> CardImagePage()
            Page.VersionSleeves -> VersionSleevesPage()
            Page.CardRow -> CardRowPage()
            Page.CatchEffects -> CatchEffectsPage()
            Page.SharedTransitions -> SharedTransitionsPage()
            Page.FrameTimes -> FrameTimesPage()
        }
    }
}

@Composable
private fun Header(dark: Boolean, onDarkChange: (Boolean) -> Unit, narrow: Boolean) {
    val title = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("PokeCollect design system", style = MaterialTheme.typography.titleLarge)
            Text(
                "The app's tokens and components, drawn by the same Kotlin code the Android and iOS apps run.",
                style = MaterialTheme.typography.bodyMedium,
                color = PokeColors.OnSurfaceVariant,
            )
        }
    }
    // On a phone the switch goes under the title; side by side they don't fit.
    if (narrow) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            title(Modifier)
            ThemeSwitch(dark, onDarkChange)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            title(Modifier.weight(1f))
            ThemeSwitch(dark, onDarkChange)
        }
    }
}

/** Light / Dark for the whole catalogue. Starts at the browser's setting. */
@Composable
private fun ThemeSwitch(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .height(44.dp)
            .brutal(PokeColors.Surface, PokeShapes.Small, PokeElevation.Raised)
            .padding(2.dp)
            .clip(RoundedCornerShape(7.dp))
            .selectableGroup(),
    ) {
        listOf(false to "Light", true to "Dark").forEachIndexed { i, (value, label) ->
            if (i > 0) Box(Modifier.width(2.dp).fillMaxHeight().background(PokeColors.Ink))
            val selected = value == dark
            val fill = if (selected) PokeColors.Primary else PokeColors.Surface
            Box(
                Modifier
                    .fillMaxHeight()
                    .background(fill)
                    .selectable(selected = selected, role = Role.RadioButton) { onDarkChange(value) }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp), color = contentColorOn(fill))
            }
        }
    }
}

@Composable
private fun PageList(current: Page, onSelect: (Page) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Page.entries.groupBy { it.group }.forEach { (group, pages) ->
            Text(group.uppercase(), style = MaterialTheme.typography.labelMedium, color = PokeColors.OnSurfaceVariant)
            FlowRow(
                Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pages.forEach { page ->
                    val selected = page == current
                    val fill = if (selected) PokeColors.Primary else PokeColors.Surface
                    Text(
                        page.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                        color = contentColorOn(fill),
                        modifier = Modifier
                            .brutal(fill, PokeShapes.Small, if (selected) PokeElevation.Flat else PokeElevation.Raised)
                            // No ripple: it filled the rectangle around the rounded chip. Turning
                            // yellow is the feedback.
                            .selectable(selected = selected, interactionSource = null, indication = null, role = Role.Tab) { onSelect(page) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

/** A page's title and what it shows. */
@Composable
internal fun PageIntro(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(max = 720.dp))
    }
}

/** A titled group of specimens. */
@Composable
internal fun Section(title: String, note: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant, modifier = Modifier.widthIn(max = 720.dp))
            }
        }
        content()
    }
}
