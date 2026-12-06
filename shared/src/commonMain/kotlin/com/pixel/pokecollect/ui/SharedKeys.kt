package com.pixel.pokecollect.ui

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
