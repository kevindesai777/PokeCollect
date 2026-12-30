package com.pixel.pokecollect.ui

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import com.pixel.pokecollect.catalogue.CardLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/** The app's destinations (Navigation 3 keys). Saved with the back stack, so each is serializable. */
@Serializable
sealed interface Route : NavKey

/** What's tracked; with nothing tracked, the first question. */
@Serializable
data object Home : Route

@Serializable
data object DexChallenge : Route

/** [draft]: what was typed in the Dex Challenge's search bar. [listen]: opened from the mic. */
@Serializable
data class Ask(val draft: String = "", val listen: Boolean = false) : Route

@Serializable
data object About : Route

/** "Track something": the Dex Challenge (while it isn't tracked), a set or an illustrator. */
@Serializable
data object Track : Route

/** Search plus the list of eras. */
@Serializable
data object PickSet : Route

@Serializable
data class EraSets(val eraId: String) : Route

/** Set or Master and the switches: before tracking [setId] in [language], or for its challenge later. */
@Serializable
data class ChooseLevel(val setId: String, val language: CardLanguage = CardLanguage.English) : Route

/** A set's cards as a binder page, before tracking it: opened from [ChooseLevel]. */
@Serializable
data class PreviewSet(val setId: String, val language: CardLanguage = CardLanguage.English) : Route

/** A tracked set's challenge, or an illustrator's: the same screen ([SetViewModel] reads which). */
@Serializable
data class SetChallenge(val challengeId: Long) : Route

/** "What do you already have?": tick a set's challenge in bulk, opened from its card ([fromCard]) or its ⋯ menu. */
@Serializable
data class BulkTick(val challengeId: Long, val fromCard: Boolean) : Route

/** Search plus everyone, most cards first (Kevin, 2026-12-17). */
@Serializable
data object PickIllustrator : Route

/** Set or Master and the switches: before tracking [illustratorId], or for their challenge later. */
@Serializable
data class ChooseIllustratorLevel(val illustratorId: String) : Route

/** An illustrator's cards as a binder page, before tracking them: opened from [ChooseIllustratorLevel]. */
@Serializable
data class PreviewIllustrator(val illustratorId: String) : Route

/** Navigation 3 saves the back stack through kotlinx.serialization; off Android it needs every route listed. */
internal val RouteSaving = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Home::class, Home.serializer())
            subclass(DexChallenge::class, DexChallenge.serializer())
            subclass(Ask::class, Ask.serializer())
            subclass(About::class, About.serializer())
            subclass(Track::class, Track.serializer())
            subclass(PickSet::class, PickSet.serializer())
            subclass(EraSets::class, EraSets.serializer())
            subclass(ChooseLevel::class, ChooseLevel.serializer())
            subclass(PreviewSet::class, PreviewSet.serializer())
            subclass(SetChallenge::class, SetChallenge.serializer())
            subclass(BulkTick::class, BulkTick.serializer())
            subclass(PickIllustrator::class, PickIllustrator.serializer())
            subclass(ChooseIllustratorLevel::class, ChooseIllustratorLevel.serializer())
            subclass(PreviewIllustrator::class, PreviewIllustrator.serializer())
        }
    }
}
