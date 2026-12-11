package com.pixel.pokecollect.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.components.IconButtonSize
import com.pixel.pokecollect.designsystem.components.PokeCollectIconButton
import com.pixel.pokecollect.designsystem.motion.SharedKey
import com.pixel.pokecollect.designsystem.motion.sharedText
import androidx.compose.ui.graphics.takeOrElse
import com.pixel.pokecollect.designsystem.theme.LocalMutedContentColor
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.monoFontFamily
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
