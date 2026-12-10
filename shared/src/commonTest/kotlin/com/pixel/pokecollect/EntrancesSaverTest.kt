package com.pixel.pokecollect

import androidx.compose.runtime.saveable.SaverScope
import com.pixel.pokecollect.designsystem.motion.ScreenChange
import com.pixel.pokecollect.ui.About
import com.pixel.pokecollect.ui.Route
import com.pixel.pokecollect.ui.SetChallenge
import kotlin.test.Test
import kotlin.test.assertEquals

/** How each screen came in survives a rotation, so back still closes a set into its card. */
class EntrancesSaverTest {
    @Test
    fun entrancesComeBackAsTheyWere() {
        val entrances = mutableMapOf<Route, ScreenChange>(SetChallenge(7) to ScreenChange.Lift, About to ScreenChange.Slide)
        val saved = with(EntrancesSaver) { SaverScope { true }.save(entrances) }!!
        assertEquals(entrances, EntrancesSaver.restore(saved))
    }
}
