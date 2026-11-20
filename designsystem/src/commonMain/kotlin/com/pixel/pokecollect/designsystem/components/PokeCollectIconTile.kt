package com.pixel.pokecollect.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal

/**
 * One big icon on a pink tile, tilted 4° anticlockwise: the picture at the top of an empty
 * screen. 92 dp, Large corners, High. The empty collection.
 *
 * Decorative: the text under it says what it means, so screen readers skip it.
 */
@Composable
fun PokeCollectIconTile(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(
        modifier
            .rotate(-4f)
            .size(92.dp)
            .brutal(PokeColors.Highlight, PokeShapes.Large, PokeElevation.High),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(44.dp), tint = PokeColors.Ink)
    }
}
