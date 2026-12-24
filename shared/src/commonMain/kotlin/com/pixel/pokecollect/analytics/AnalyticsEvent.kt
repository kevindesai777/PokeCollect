package com.pixel.pokecollect.analytics

import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.images.ImageTrouble
import com.pixel.pokecollect.model.DownloadProblem

/**
 * The events the app sends (Kevin, 2026-12-11). Properties are enum values, counts and catalogue set and
 * illustrator IDs only ("me03", "yuka-morii": the public catalogue's), so nothing a person typed, said or owns can
 * leave the phone through here.
 */
sealed interface AnalyticsEvent {
    val name: String
    val properties: Map<String, Any>

    /**
     * A challenge goes on home: created, or [returning] after Remove from home. A set's [editionsOff] counts the
     * editions (1st Edition, Shadowless) it leaves out at its level, and [raritiesOff] names the rarity groups it
     * leaves out ("secret"; "Set includes" on the level step); both null for the Dex Challenge. An illustrator's
     * challenge says which illustrator ([illustratorId]) as a set's says which set, and how many "Also collect" kinds
     * of set it leaves out ([setKindsOff]: promos, McDonald's).
     */
    data class ChallengeStarted(
        val kind: ChallengeKind,
        val setId: String?,
        val level: ChallengeLevel?,
        val returning: Boolean,
        val editionsOff: Int? = null,
        val raritiesOff: List<String>? = null,
        val illustratorId: String? = null,
        val setKindsOff: Int? = null,
    ) : AnalyticsEvent {
        override val name = "challenge_started"
        override val properties = buildMap {
            put("kind", kind.value())
            setId?.let { put("set_id", it) }
            illustratorId?.let { put("illustrator_id", it) }
            level?.let { put("level", it.value()) }
            put("returning", returning)
            editionsOff?.let { put("editions_off", it) }
            setKindsOff?.let { put("set_kinds_off", it) }
            raritiesOff?.let { putAll(rarityProperties(it)) }
        }
    }

    /**
     * A tick filled a challenge: every card in the Dex Challenge, or everything a set counts at its level
     * and switches. Once each time it fills; a level or switch change that fills it isn't one. `bulk: true` when a
     * bulk tick filled it (Kevin, 2026-12-18: someone arriving with a finished set has finished it), so collecting to
     * the end and arriving complete can be told apart. Only then: completions by hand look as they always have, so
     * "bulk isn't true" counts them before and after the release alike.
     */
    data class ChallengeCompleted(
        val kind: ChallengeKind,
        val setId: String?,
        val level: ChallengeLevel?,
        val illustratorId: String? = null,
        val bulk: Boolean = false,
    ) : AnalyticsEvent {
        override val name = "challenge_completed"
        override val properties = buildMap {
            put("kind", kind.value())
            setId?.let { put("set_id", it) }
            illustratorId?.let { put("illustrator_id", it) }
            level?.let { put("level", it.value()) }
            if (bulk) put("bulk", true)
        }
    }

    /**
     * Tick in bulk (Kevin, 2026-12-21): a set's screen showed its "Already collecting this set?" card for the first
     * time (again after Start fresh). Against [BulkTickOpened] from `card`: how many who see it use it.
     *
     * **No amounts in any of the bulk tick events** (Kevin, 2026-12-22), because with the set they can name a card: Team
     * Rocket with one rarity group chosen and one card added is Dark Raichu. That goes for the set's progress too, even
     * as "anything ticked yet": it counts what the switches count, and [ChallengeChanged] names the groups switched
     * off, so nothing ticked once secret rares are off means the bulk tick was the secret rare.
     */
    data class BulkTickOffered(val setId: String, val level: ChallengeLevel) : AnalyticsEvent {
        override val name = "bulk_tick_offered"
        override val properties = mapOf("set_id" to setId, "level" to level.value())
    }

    /**
     * The bulk tick screen opened, from the set's card or its ⋯ menu ([source]). Against [BulkTicked]: how many open
     * it and leave without ticking, the design's main risk.
     */
    data class BulkTickOpened(val source: BulkTickSource, val setId: String, val level: ChallengeLevel) : AnalyticsEvent {
        override val name = "bulk_tick_opened"
        override val properties = mapOf("source" to source.value(), "set_id" to setId, "level" to level.value())
    }

    /**
     * A bulk tick: where it was opened from, and whether every row not ticked already was chosen ([allChosen]), which
     * completes the set. Never which rows, how many, or how much they added (see [BulkTickOffered]). Its versions are
     * never in `cards_caught`: one bulk tick would swamp every sum of it.
     */
    data class BulkTicked(val source: BulkTickSource, val setId: String, val level: ChallengeLevel, val allChosen: Boolean) : AnalyticsEvent {
        override val name = "bulk_ticked"
        override val properties = mapOf("source" to source.value(), "set_id" to setId, "level" to level.value(), "all_chosen" to allChosen)
    }

    /**
     * The Undo after a bulk tick, and whether the bulk tick had completed the set ([undidCompletion]), so that completion
     * can be taken back out of the counts.
     */
    data class BulkTickUndone(val setId: String, val level: ChallengeLevel, val undidCompletion: Boolean = false) : AnalyticsEvent {
        override val name = "bulk_tick_undone"
        override val properties = mapOf("set_id" to setId, "level" to level.value(), "undid_completion" to undidCompletion)
    }

    /** The set's card closed with ×, for good on that set. */
    data class BulkTickClosed(val setId: String, val level: ChallengeLevel) : AnalyticsEvent {
        override val name = "bulk_tick_closed"
        override val properties = mapOf("set_id" to setId, "level" to level.value())
    }

    /**
     * A tracked set's or illustrator's level step saved with a change: the level it had and has, how many pattern
     * reverses, editions and subsets it now leaves out (counts only, as they count at [level]), and which
     * rarity groups ([raritiesOff]: "secret", "special-illustration"). An illustrator's says which illustrator, and
     * counts the "Also collect" kinds of set it leaves out (`set_kinds_off`) where a set's counts subsets.
     */
    data class ChallengeChanged(
        val setId: String?,
        val levelBefore: ChallengeLevel,
        val level: ChallengeLevel,
        val patternsOff: Int,
        val subsetsOff: Int,
        val editionsOff: Int = 0,
        val raritiesOff: List<String> = emptyList(),
        val illustratorId: String? = null,
    ) : AnalyticsEvent {
        override val name = "challenge_changed"
        override val properties = buildMap {
            put("kind", (if (illustratorId != null) ChallengeKind.Illustrator else ChallengeKind.Set).value())
            setId?.let { put("set_id", it) }
            illustratorId?.let { put("illustrator_id", it) }
            put("level_before", levelBefore.value())
            put("level", level.value())
            put("patterns_off", patternsOff)
            put(if (illustratorId != null) "set_kinds_off" else "subsets_off", subsetsOff)
            put("editions_off", editionsOff)
            putAll(rarityProperties(raritiesOff))
        }
    }

    /**
     * "Set includes" ("Includes" for an illustrator) opened on the level step: once a visit to the step, however often
     * it's opened and closed. [tracked]: from a challenge already on home, not before starting it. Against
     * [ChallengeStarted] and [ChallengeChanged] with every group counted: whether people see the switches and leave
     * them on, or never open them (Kevin, 2026-12-24).
     */
    data class SetIncludesOpened(val setId: String?, val level: ChallengeLevel, val tracked: Boolean, val illustratorId: String? = null) : AnalyticsEvent {
        override val name = "set_includes_opened"
        override val properties = buildMap {
            put("kind", (if (illustratorId != null) ChallengeKind.Illustrator else ChallengeKind.Set).value())
            setId?.let { put("set_id", it) }
            illustratorId?.let { put("illustrator_id", it) }
            put("level", level.value())
            put("tracked", tracked)
        }
    }

    /** A set's or illustrator's list ↔ binder button: the layout it switched to. */
    data class LayoutSwitched(val layout: SetLayout, val setId: String?, val level: ChallengeLevel, val illustratorId: String? = null) : AnalyticsEvent {
        override val name = "layout_switched"
        override val properties = buildMap {
            put("layout", layout.value())
            setId?.let { put("set_id", it) }
            illustratorId?.let { put("illustrator_id", it) }
            put("level", level.value())
        }
    }

    /** A card's page opened from a set's or illustrator's list or binder. Never which card. */
    data class CardPageOpened(val from: SetLayout, val setId: String?, val level: ChallengeLevel, val illustratorId: String? = null) : AnalyticsEvent {
        override val name = "card_page_opened"
        override val properties = buildMap {
            put("from", from.value())
            setId?.let { put("set_id", it) }
            illustratorId?.let { put("illustrator_id", it) }
            put("level", level.value())
        }
    }

    /**
     * The back-to-top button: which list it was tapped in, and for a set which set (an illustrator's, which
     * illustrator). Says whether people use it, and where they need it (the Dex list, a set's list or binder page, a
     * set's preview, the same for an illustrator).
     */
    data class BackToTopUsed(val list: CardList, val setId: String? = null, val illustratorId: String? = null) : AnalyticsEvent {
        override val name = "back_to_top_used"
        override val properties = buildMap {
            put("list", list.value())
            setId?.let { put("set_id", it) }
            illustratorId?.let { put("illustrator_id", it) }
        }
    }

    /**
     * A set's preview, closed: before tracking it, from the Set or Master step. How many card pages
     * were opened, and whether it was ever put in rarity order. Never which cards.
     */
    data class SetPreviewed(val setId: String, val cardsOpened: Int, val sortedByRarity: Boolean) : AnalyticsEvent {
        override val name = "set_previewed"
        override val properties = mapOf("set_id" to setId, "cards_opened" to cardsOpened, "sorted_by_rarity" to sortedByRarity)
    }

    /**
     * An illustrator's preview, closed: before tracking them, from the Set or Master step. How many card pages were
     * opened, and whether the order was changed (newest first). Never which cards.
     */
    data class IllustratorPreviewed(val illustratorId: String, val cardsOpened: Int, val orderChanged: Boolean) : AnalyticsEvent {
        override val name = "illustrator_previewed"
        override val properties = mapOf("illustrator_id" to illustratorId, "cards_opened" to cardsOpened, "order_changed" to orderChanged)
    }

    /**
     * Cards ticked: one event per tap or per "Mark N caught". [changed] and [dropped] are the heard
     * names the person picked another card for, or unticked, before marking (typed and voice only).
     */
    data class CardsCaught(val kind: ChallengeKind, val source: CatchSource, val count: Int, val changed: Int = 0, val dropped: Int = 0) : AnalyticsEvent {
        override val name = "cards_caught"
        override val properties = buildMap {
            put("kind", kind.value())
            put("source", source.value())
            put("count", count)
            if (source == CatchSource.Typed || source == CatchSource.Voice) {
                put("changed", changed)
                put("dropped", dropped)
            }
        }
    }

    /** A question on Ask, and how it ended. [latencyMs] and [usedModel] only when it was answered. */
    data class QuestionAsked(val input: InputMethod, val result: QuestionResult, val usedModel: Boolean? = null, val latencyMs: Long? = null) : AnalyticsEvent {
        override val name = "question_asked"
        override val properties = buildMap {
            put("input", input.value())
            put("result", result.value())
            usedModel?.let { put("used_model", it) }
            latencyMs?.let { put("latency_ms", it) }
        }
    }

    /** A list of card names on Ask: how many, how many were unclear, and whether the model helped. */
    data class CardsHeard(val input: InputMethod, val names: Int, val matched: Int, val unclear: Int, val sentToModel: Int, val modelFailed: Boolean) : AnalyticsEvent {
        override val name = "cards_heard"
        override val properties = mapOf(
            "input" to input.value(),
            "names" to names,
            "matched" to matched,
            "unclear" to unclear,
            "sent_to_model" to sentToModel,
            "model_failed" to modelFailed,
        )
    }

    /**
     * Android: the model's way from Google Play, from the first step that needs a download, with the taps that let it
     * use mobile data and what became of the store's dialog. A failed one says why ([problem]): the store's own reason,
     * or that the store hadn't answered.
     */
    data class ModelDownload(val step: DownloadStep, val problem: DownloadProblem? = null) : AnalyticsEvent {
        override val name = "model_download"
        override val properties = buildMap {
            put("step", step.value())
            problem?.let { put("reason", it.value()) }
        }
    }

    /**
     * A challenge's ⋯ menu: Remove from home (stopped tracking), its Undo, Start fresh. A set says which
     * set and at which level, as in [ChallengeStarted], so starts and stops can be compared per set; an illustrator's
     * which illustrator.
     */
    data class ChallengeMenu(
        val action: MenuChoice,
        val kind: ChallengeKind,
        val setId: String? = null,
        val level: ChallengeLevel? = null,
        val illustratorId: String? = null,
    ) : AnalyticsEvent {
        override val name = "challenge_menu"
        override val properties = buildMap {
            put("action", action.value())
            put("kind", kind.value())
            setId?.let { put("set_id", it) }
            illustratorId?.let { put("illustrator_id", it) }
            level?.let { put("level", it.value()) }
        }
    }

    /**
     * Card pictures stopped loading, so the screens showed their note: the image servers answered with errors
     * (`server_down`), or none could be reached (`offline`). Once a session for each. Never which cards or sets.
     */
    data class CardImagesUnavailable(val reason: ImageTrouble) : AnalyticsEvent {
        override val name = "card_images_unavailable"
        override val properties = mapOf("reason" to reason.value())
    }

    /**
     * TCGdex's main image server failed a picture and a backup server sent it: once a session. [mainServer]: how the
     * main one failed, with an HTTP error or no answer at all.
     */
    data class ImageBackupUsed(val mainServer: MainServerFailure) : AnalyticsEvent {
        override val name = "image_backup_used"
        override val properties = mapOf("main_server" to mainServer.value())
    }

    /** The About screen's appearance and catch-effects controls. */
    data class SettingChanged(val setting: Setting, val value: String) : AnalyticsEvent {
        override val name = "setting_changed"
        override val properties = mapOf("setting" to setting.value(), "value" to value)
    }
}

enum class InputMethod { Typed, Voice }

enum class CatchSource { List, Answer, Typed, Voice }

enum class QuestionResult { Answered, NotUnderstood, ModelUnavailable, Failed }

enum class DownloadStep {
    Requested,
    WaitingForWifi,
    NeedsConfirmation,

    /** "Download now" was tapped, while waiting for Wi-Fi. */
    MobileDataTapped,

    /** "Continue" was tapped, when the store has to confirm the download. */
    ContinueTapped,

    /** The store's dialog, after either tap: agreed, turned down or closed, or it didn't open. */
    DialogAccepted,
    DialogDeclined,
    DialogNotShown,

    /** The store hadn't answered (a [Failed] with [DownloadProblem.NoAnswer]), and now the download is running. */
    Answered,
    Delivered,
    Failed,
}

enum class MenuChoice { RemoveFromHome, Undo, StartFresh }

/** Where the bulk tick screen was opened from: the set's card, or its ⋯ menu. */
enum class BulkTickSource { Card, Menu }

enum class Setting { Theme, CatchEffects }

/** How a set's cards are shown: rows, or a binder page. */
enum class SetLayout { List, Binder }

/** How TCGdex's main image server failed a picture a backup then sent. */
enum class MainServerFailure { Error, Unreachable }

/** The lists of cards with a back-to-top button. */
enum class CardList { Dex, SetList, SetBinder, SetPreview, IllustratorList, IllustratorBinder, IllustratorPreview }

/** `NotUnderstood` → `not_understood`: the names PostHog shows. */
/**
 * The rarity groups a set leaves out: how many, and which, as the catalogue's own group IDs in a fixed order
 * ("secret,special-illustration"). The second only when there are any.
 */
private fun rarityProperties(groups: List<String>): Map<String, Any> = buildMap {
    put("rarities_off", groups.size)
    if (groups.isNotEmpty()) put("rarity_groups_off", groups.sorted().joinToString(","))
}

private fun Enum<*>.value(): String = name.replace(Regex("(?<=[a-z])(?=[A-Z])"), "_").lowercase()
