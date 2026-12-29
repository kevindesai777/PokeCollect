package com.pixel.pokecollect.ui

import com.pixel.pokecollect.catalogue.CardLanguage
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.PolymorphicSerializer
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every screen saves with the back stack and comes back. Off Android, [RouteSaving] has to list each route: a route
 * left out fails only when the back stack is saved (docs/research/testing/strategy.md, L6).
 */
class RouteSavingTest {

    /** One of each route. A new route has to be added here, or [everyRouteIsHere] fails. */
    private val everyRoute: List<Route> = listOf(
        Home, DexChallenge, Ask(draft = "how many fire", listen = true), About, Track, PickSet, EraSets("sv"),
        ChooseLevel("sv01"), PreviewSet("sv01"), ChooseLevel("sv01", CardLanguage.French), PreviewSet("sv01", CardLanguage.French), SetChallenge(7), BulkTick(7, fromCard = true), PickIllustrator,
        ChooseIllustratorLevel("yuka-morii"), PreviewIllustrator("yuka-morii"),
    )

    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun everyRouteIsHere() {
        val sealed = Route.serializer().descriptor.getElementDescriptor(1)
        val names = (0 until sealed.elementsCount).map { sealed.getElementName(it) }.toSet()
        // A route's serial name is its class's full name.
        assertEquals(names, everyRoute.mapNotNull { it::class.qualifiedName }.toSet())
    }

    @Test
    fun everyRouteSavesAndComesBack() {
        val serializer = PolymorphicSerializer(NavKey::class)
        for (route in everyRoute) {
            val saved = encodeToSavedState(serializer, route, RouteSaving)
            assertEquals<NavKey>(route, decodeFromSavedState(serializer, saved, RouteSaving))
        }
    }
}
