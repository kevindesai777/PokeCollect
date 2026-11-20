package com.pixel.pokecollect.catalog.foundations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.pixel.pokecollect.catalog.PageIntro
import com.pixel.pokecollect.catalog.Section
import com.pixel.pokecollect.designsystem.theme.PokeColors
import com.pixel.pokecollect.designsystem.theme.PokeElevation
import com.pixel.pokecollect.designsystem.theme.PokeShapes
import com.pixel.pokecollect.designsystem.theme.brutal

@Composable
internal fun ShapesPage() {
    PageIntro("Shapes", "Corner radii. Every box in the app is one of these, with an ink border.")
    Section("Tokens") {
        ShapeGrid(
            listOf(
                Triple("Tag", PokeShapes.Tag, "6 dp · type tags, badges"),
                Triple("Tick", PokeShapes.Tick, "8 dp · tick boxes, tick marks"),
                Triple("Small", PokeShapes.Small, "9 dp · chips, icon buttons"),
                Triple("Medium", PokeShapes.Medium, "12 dp · rows, fields, buttons"),
                Triple("Large", PokeShapes.Large, "14 dp · cards, menus"),
                Triple("Fab", PokeShapes.Fab, "22 dp · the mic button"),
                Triple("Pill", PokeShapes.Pill, "round ends · the progress bar, the switch"),
                Triple("Circle", CircleShape, "the same shape on a square · dex circle, switch knob"),
            ),
        )
    }
}

@Composable
private fun ShapeGrid(shapes: List<Triple<String, Shape, String>>) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        shapes.forEach { (name, shape, use) ->
            Column(Modifier.width(150.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // The circle on a square, or it's indistinguishable from the pill (the same shape).
                val width = if (name == "Circle") 88.dp else 144.dp
                Box(Modifier.width(width).height(88.dp).brutal(PokeColors.Surface, shape, PokeElevation.Raised))
                Text(name, style = MaterialTheme.typography.titleSmall)
                Text(use, style = MaterialTheme.typography.bodyMedium, color = PokeColors.OnSurfaceVariant)
            }
        }
    }
}
