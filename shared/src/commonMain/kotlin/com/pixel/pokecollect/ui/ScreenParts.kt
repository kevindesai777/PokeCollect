package com.pixel.pokecollect.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.components.CardSize
import com.pixel.pokecollect.designsystem.components.CardStyle
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.PokeCollectCard
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.motion.SharedKey
import com.pixel.pokecollect.designsystem.motion.sharedText
import androidx.compose.ui.graphics.takeOrElse
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
import com.pixel.pokecollect.images.ImageTrouble
import com.pixel.pokecollect.images.LocalCardImages
import com.pixel.pokecollect.images.rememberNoPictures
import com.pixel.pokecollect.images.rememberRemoteImage

/**
 * A screen's title row. With [onBack], a back arrow first; [actions] sit at the end. A challenge that
 * is the app's first screen has no back arrow: [rootActions] then adds "+" (track something) and About.
 * With [sharedKey], the title is where that text from the previous screen grows into (a challenge's
 * name on its home card).
 */
@Composable
internal fun ScreenTitle(
    title: String,
    onBack: (() -> Unit)? = null,
    rootActions: RootActions? = null,
    sharedKey: SharedKey? = null,
    /** The challenge's ⋯ menu: always last, after "+" and About on the first screen. */
    menu: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = if (onBack == null) 20.dp else 4.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onBack != null) PokeCollectIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, size = IconButtonSize.Small)
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // As wide as its words, so a shared title scales by its text, not the row's room.
            modifier = Modifier.weight(1f).wrapContentWidth(Alignment.Start).sharedText(sharedKey).semantics { heading() },
        )
        actions()
        if (rootActions != null) {
            PokeCollectIconButton(Icons.Default.Add, "Track something", rootActions.onTrack, size = IconButtonSize.Small)
            PokeCollectIconButton(Icons.Outlined.Info, "About", rootActions.onAbout, size = IconButtonSize.Small)
        }
        menu?.invoke()
    }
}

/** What the first screen's title bar adds. */
class RootActions(val onTrack: () -> Unit, val onAbout: () -> Unit)

/**
 * A set's logo from TCGdex, fitted into [modifier]'s box; its code until it loads, or where TCGdex
 * has none (subsets, McDonald's sets).
 */
@Composable
internal fun SetLogo(url: String?, code: String?, modifier: Modifier) {
    val logo = rememberRemoteImage(url)
    Box(modifier, contentAlignment = Alignment.Center) {
        if (logo != null) {
            Image(logo, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else if (code != null) {
            Text(
                code,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = monoFontFamily()),
                // Inside a card, the card's muted colour.
                color = LocalMutedContentColor.current.takeOrElse { PokeColors.OnSurfaceVariant },
                maxLines = 1,
            )
        }
    }
}

/**
 * Why card pictures aren't loading ([CardImages.trouble]), or null while they are or images are off. Drawn by
 * [ImageTroubleNote]; the screen asks again with [RetryImagesWhileFailing]. Only once one of this screen's own
 * pictures has failed: a set whose pictures are all on the phone says nothing, even offline (Kevin, 2026-12-16).
 */
@Composable
internal fun imageTrouble(): ImageTrouble? {
    val images = LocalCardImages.current ?: return null
    val trouble by images.trouble.collectAsState()
    val failures by images.failures.collectAsState()
    val before = remember(images) { images.failures.value }
    return trouble?.takeIf { failures > before }
}

/**
 * While this screen's pictures fail, [CardImages.retryWhileFailing]: a picture every 30 s, so they come back by
 * themselves once the server or the connection does (a placeholder on screen asks nothing on its own). It stops when
 * a server answers, and when the screen goes. Once per screen.
 */
@Composable
internal fun RetryImagesWhileFailing() {
    val images = LocalCardImages.current ?: return
    val failing = imageTrouble() != null
    LaunchedEffect(images, failing) { if (failing) images.retryWhileFailing() }
}

/**
 * Whether none of [section]'s cards has a picture yet (a McDonald's set, a Classic Collection), so the screen says so once
 * with [NoPicturesNote] instead of leaving a page of coloured boxes to explain itself.
 */
@Composable
internal fun rememberNoPictures(section: SetSectionUi?): Boolean =
    rememberNoPictures(remember(section) { section?.cards.orEmpty().mapNotNull { it.lowImage } })

/** One quiet line, never "soon": TCGdex's volunteers add pictures, with no dates (Kevin, 2026-12-30). */
@Composable
internal fun NoPicturesNote() {
    Text(
        "No pictures of these cards yet. They'll show up here once there are some.",
        style = MaterialTheme.typography.bodySmall,
        color = PokeColors.OnSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
}

/**
 * A section's label, with [NoPicturesNote] under it when none of its cards has a picture. Not while [searching], as on a
 * set's screen: an illustrator's search keeps its sections.
 */
@Composable
internal fun SectionHeading(section: SetSectionUi, searching: Boolean) {
    val noPictures = rememberNoPictures(section.takeIf { !searching })
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionLabel(section)
        if (noPictures) NoPicturesNote()
    }
}

/** The note over a set's cards while their pictures can't load (Kevin, 2026-12-16): the image server is down, or the phone is offline. */
@Composable
internal fun ImageTroubleNote(trouble: ImageTrouble, modifier: Modifier = Modifier) {
    val (icon, title, body) = when (trouble) {
        ImageTrouble.ServerDown -> Triple(Icons.Outlined.CloudOff, "The image server is down", "Card pictures load by themselves once it's back.")
        ImageTrouble.Offline -> Triple(
            Icons.Outlined.WifiOff,
            "You're offline",
            "Pictures you've seen before still show. The rest load when you're back online.",
        )
    }
    PokeCollectCard(modifier, style = CardStyle.Caution, size = CardSize.Small) {
        Row(
            // One node, read out when it appears.
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                Text(body, style = MaterialTheme.typography.bodySmall, color = LocalMutedContentColor.current)
            }
        }
    }
}
