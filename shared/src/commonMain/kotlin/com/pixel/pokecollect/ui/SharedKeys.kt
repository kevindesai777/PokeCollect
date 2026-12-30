package com.pixel.pokecollect.ui

import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.designsystem.motion.SharedKey

/*
 * The app's shared keys: what travels from one screen to the next. A key names the thing, the
 * design system decides how it travels. Add a data class here for each new kind of thing, and give
 * both screens the same one (the plan: docs/research/shared-transitions/plan.md).
 */

/**
 * A tracked challenge's parts that travel from its card on home into its screen. The route is the
 * challenge: home's card has it, the Dex Challenge's screen is [DexChallenge], a set's
 * [SetChallenge] with its id.
 */
data class ChallengePart(val challenge: Route, val part: Part) : SharedKey {
    enum class Part {
        /** Home's card, which opens into the screen's progress card. */
        Box,

        /** The card's name, which grows into the screen's title. */
        Title,

        /** The percentage tag. */
        Percent,

        /** The progress bar: Small on home, Large on the screen. */
        Progress,
    }
}

/**
 * A set's card, whose parts travel from its row (or binder tile) into its page. Only one copy of
 * each is on screen at a time: the card page gives them to its current page only.
 */
data class CardPart(val cardId: String, val part: Part) : SharedKey {
    enum class Part {
        /** The thumbnail or tile, the page's image, and the zoomed one. */
        Image,

        /** The card's name. */
        Name,

        /** The "number · rarity" line. */
        Number,
    }
}

/**
 * What home's card shows of a challenge, handed to its screen as it opens. The screen draws its title
 * and progress card from it until its own data arrives, so the parts that travel are there in its
 * first frame. A shared part that turns up later doesn't travel: it joins the transition partway and
 * appears already in place (the iPhone simulator, 2026-12-05).
 */
data class ChallengePreview(
    val title: String,
    val ticked: Int,
    val total: Int,
    /** A set's level; null for the Dex Challenge. */
    val level: ChallengeLevel?,
    val breakdown: String?,
    /** "French", for a set in another language; null in English. */
    val language: String? = null,
)
