package com.pixel.pokecollect.ui

import com.pixel.pokecollect.data.ChallengeLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull

/*
 * The decisions behind Remove from home, Start fresh and a look at the Dex Challenge (Kevin,
 * 2026-12-10), as plain functions so they're tested (NavRulesTest). App.kt and the ViewModels only
 * carry them out. Where the app lands after a removal or an Undo is the launch rule, [startRoutes].
 */

/** How the Dex Challenge choice opens it. */
enum class DexOpening {
    /** Nothing caught: only a look. It starts with its first card; Back returns to the choice. */
    Look,

    /** It has progress (it was removed from home): back on home at once, as a set tracked again. */
    BackOnHome,
}

internal fun dexOpening(anyCaught: Boolean): DexOpening = if (anyCaught) DexOpening.BackOnHome else DexOpening.Look

/**
 * The back stack once a look at the Dex Challenge turns into a start (its first card): home under it,
 * so Back goes to home, not to the question or "Track something" it was opened from. Null leaves the
 * stack as it is: the Dex Challenge isn't on top, it's the first screen, or home is already under it. Ask can be over
 * it, where that first card was marked, and stays there.
 */
internal fun stackOnceDexStarted(stack: List<Route>): List<Route>? {
    val ask = stack.lastOrNull() as? Ask
    val list = if (ask == null) stack else stack.dropLast(1)
    return when {
        list.lastOrNull() != DexChallenge -> null
        list.firstOrNull() == DexChallenge -> null
        list == listOf(Home, DexChallenge) -> null
        else -> listOfNotNull(Home, DexChallenge, ask)
    }
}

/** What a set's Start fresh clears, as its dialog says it; null when nothing's ticked (greyed out). */
internal fun setProgressToClear(ticked: Int, total: Int, level: ChallengeLevel): String? =
    if (ticked <= 0) null else "$ticked of $total " + if (level == ChallengeLevel.Set) "cards" else "versions"

/** What the Dex Challenge's Start fresh clears; null when nothing's caught (greyed out). */
internal fun dexProgressToClear(caught: Int, total: Int): String? =
    if (caught <= 0) null else "${caught.withThousands()} of ${total.withThousands()} caught"

/** The message after Remove from home, with its Undo. */
internal fun removedMessage(title: String): String = "$title removed from home. Your progress stays."

/**
 * Whether the Undo has to sit above the mic button: only the Dex Challenge has one, and not while it's
 * empty (its "Start your collection" has buttons of its own, which a lifted Undo would cover).
 */
internal fun undoAboveMic(top: Route?, micShown: Boolean): Boolean = top == DexChallenge && micShown

/**
 * This flow, except that nothing new comes through while [holding] is true; the latest comes once
 * it's false. Home holds the first question while the Dex Challenge slides over it.
 */
internal fun <T : Any> Flow<T>.heldWhile(holding: Flow<Boolean>): Flow<T> =
    combine(holding) { value, held -> value.takeUnless { held } }.filterNotNull()
