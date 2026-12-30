package com.pixel.pokecollect.ui

import com.pixel.pokecollect.catalogue.CardLanguage
import com.pixel.pokecollect.data.ChallengeEntity
import kotlinx.serialization.Serializable

/** What a level step or a preview is about: one set's cards, or one illustrator's (Kevin, 2026-12-17). */
@Serializable
sealed interface ChallengeSubject {
    @Serializable
    data class OfSet(val setId: String, val language: CardLanguage = CardLanguage.English) : ChallengeSubject

    @Serializable
    data class OfIllustrator(val illustratorId: String) : ChallengeSubject
}

/** Whether [challenge] is the one tracking this subject. */
internal fun ChallengeSubject.tracks(challenge: ChallengeEntity): Boolean = when (this) {
    is ChallengeSubject.OfSet -> challenge.setId == setId && challenge.language == language
    is ChallengeSubject.OfIllustrator -> challenge.illustratorId == illustratorId
}
