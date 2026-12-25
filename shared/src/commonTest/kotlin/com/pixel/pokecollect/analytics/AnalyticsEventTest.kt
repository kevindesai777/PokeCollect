package com.pixel.pokecollect.analytics

import com.pixel.pokecollect.data.ChallengeKind
import com.pixel.pokecollect.data.ChallengeLevel
import com.pixel.pokecollect.images.ImageTrouble
import com.pixel.pokecollect.model.DownloadProblem
import com.pixel.pokecollect.ui.DownloadConfirmation
import com.pixel.pokecollect.ui.step
import com.posthog.kmp.PostHogEvent
import kotlin.test.Test
import kotlin.test.assertEquals

/** The names and values PostHog shows. Renaming one splits its history in two, so these are pinned. */
class AnalyticsEventTest {

    @Test
    fun aSetChallengeCarriesItsSetAndLevel() {
        val event = AnalyticsEvent.ChallengeStarted(ChallengeKind.Set, "sv08.5", ChallengeLevel.Master, returning = false)
        assertEquals("challenge_started", event.name)
        assertEquals(mapOf("kind" to "set", "set_id" to "sv08.5", "level" to "master", "returning" to false), event.properties)
    }

    @Test
    fun theDexChallengeHasNoSetOrLevel() {
        val event = AnalyticsEvent.ChallengeStarted(ChallengeKind.Dex, null, null, returning = true)
        assertEquals(mapOf("kind" to "dex", "returning" to true), event.properties)
    }

    /** An illustrator's challenge says which illustrator, as a set's says which set (Kevin, 2026-12-17). */
    @Test
    fun anIllustratorsChallengeCarriesItsIllustrator() {
        assertEquals(
            mapOf("kind" to "illustrator", "illustrator_id" to "yuka-morii", "level" to "master", "returning" to false, "editions_off" to 0, "set_kinds_off" to 1, "rarities_off" to 0),
            AnalyticsEvent.ChallengeStarted(
                ChallengeKind.Illustrator, null, ChallengeLevel.Master, returning = false, editionsOff = 0, raritiesOff = emptyList(),
                illustratorId = "yuka-morii", setKindsOff = 1,
            ).properties,
        )
        assertEquals(
            mapOf("kind" to "illustrator", "illustrator_id" to "yuka-morii", "level" to "set"),
            AnalyticsEvent.ChallengeCompleted(ChallengeKind.Illustrator, null, ChallengeLevel.Set, "yuka-morii").properties,
        )
        assertEquals(
            mapOf("action" to "start_fresh", "kind" to "illustrator", "illustrator_id" to "sui", "level" to "master"),
            AnalyticsEvent.ChallengeMenu(MenuChoice.StartFresh, ChallengeKind.Illustrator, null, ChallengeLevel.Master, "sui").properties,
        )
        assertEquals(
            mapOf(
                "kind" to "illustrator", "illustrator_id" to "sui", "level_before" to "set", "level" to "master", "patterns_off" to 1,
                "set_kinds_off" to 2, "editions_off" to 0, "rarities_off" to 0,
            ),
            AnalyticsEvent.ChallengeChanged(null, ChallengeLevel.Set, ChallengeLevel.Master, patternsOff = 1, subsetsOff = 2, illustratorId = "sui").properties,
        )
        assertEquals(
            mapOf("layout" to "binder", "illustrator_id" to "sui", "level" to "set"),
            AnalyticsEvent.LayoutSwitched(SetLayout.Binder, null, ChallengeLevel.Set, "sui").properties,
        )
        assertEquals(
            mapOf("from" to "list", "illustrator_id" to "sui", "level" to "master"),
            AnalyticsEvent.CardPageOpened(SetLayout.List, null, ChallengeLevel.Master, "sui").properties,
        )
        assertEquals(
            mapOf("list" to "illustrator_binder", "illustrator_id" to "sui"),
            AnalyticsEvent.BackToTopUsed(CardList.IllustratorBinder, illustratorId = "sui").properties,
        )
        val previewed = AnalyticsEvent.IllustratorPreviewed("yuka-morii", cardsOpened = 3, orderChanged = true)
        assertEquals("illustrator_previewed", previewed.name)
        assertEquals(mapOf("illustrator_id" to "yuka-morii", "cards_opened" to 3, "order_changed" to true), previewed.properties)
        assertEquals("illustrator_preview", CardList.IllustratorPreview.let { AnalyticsEvent.BackToTopUsed(it).properties["list"] })
    }

    @Test
    fun aSetsMenuActionCarriesItsSetAndLevel() {
        val event = AnalyticsEvent.ChallengeMenu(MenuChoice.RemoveFromHome, ChallengeKind.Set, "sv08.5", ChallengeLevel.Master)
        assertEquals("challenge_menu", event.name)
        assertEquals(mapOf("action" to "remove_from_home", "kind" to "set", "set_id" to "sv08.5", "level" to "master"), event.properties)
        assertEquals(
            mapOf("action" to "remove_from_home", "kind" to "dex"),
            AnalyticsEvent.ChallengeMenu(MenuChoice.RemoveFromHome, ChallengeKind.Dex).properties,
        )
    }

    @Test
    fun aCompletedChallengeSaysWhichOne() {
        val set = AnalyticsEvent.ChallengeCompleted(ChallengeKind.Set, "2024sv", ChallengeLevel.Set)
        assertEquals("challenge_completed", set.name)
        assertEquals(mapOf("kind" to "set", "set_id" to "2024sv", "level" to "set"), set.properties)
        assertEquals(mapOf("kind" to "dex"), AnalyticsEvent.ChallengeCompleted(ChallengeKind.Dex, null, null).properties)
        assertEquals(
            mapOf("kind" to "set", "set_id" to "me02.5", "level" to "master", "bulk" to true),
            AnalyticsEvent.ChallengeCompleted(ChallengeKind.Set, "me02.5", ChallengeLevel.Master, bulk = true).properties,
        )
        // By hand it looks as it always has, so "bulk isn't true" counts completions before and after alike.
        assertEquals(
            mapOf("kind" to "set", "set_id" to "me02.5", "level" to "master"),
            AnalyticsEvent.ChallengeCompleted(ChallengeKind.Set, "me02.5", ChallengeLevel.Master, bulk = false).properties,
        )
    }

    /** Tick in bulk (Kevin, 2026-12-21): that it was offered, opened, used, undone or closed, and on which set. */
    @Test
    fun aBulkTickSaysThatItWasUsed() {
        val offered = AnalyticsEvent.BulkTickOffered("me02.5", ChallengeLevel.Master)
        assertEquals("bulk_tick_offered", offered.name)
        assertEquals(mapOf("set_id" to "me02.5", "level" to "master"), offered.properties)

        val opened = AnalyticsEvent.BulkTickOpened(BulkTickSource.Card, "me02.5", ChallengeLevel.Master)
        assertEquals("bulk_tick_opened", opened.name)
        assertEquals(mapOf("source" to "card", "set_id" to "me02.5", "level" to "master"), opened.properties)
        assertEquals("menu", AnalyticsEvent.BulkTickOpened(BulkTickSource.Menu, "me02.5", ChallengeLevel.Set).properties["source"])

        val ticked = AnalyticsEvent.BulkTicked(BulkTickSource.Menu, "me02.5", ChallengeLevel.Master, allChosen = false)
        assertEquals("bulk_ticked", ticked.name)
        assertEquals(mapOf("source" to "menu", "set_id" to "me02.5", "level" to "master", "all_chosen" to false), ticked.properties)

        val undone = AnalyticsEvent.BulkTickUndone("me02.5", ChallengeLevel.Master, undidCompletion = true)
        assertEquals("bulk_tick_undone", undone.name)
        assertEquals(mapOf("set_id" to "me02.5", "level" to "master", "undid_completion" to true), undone.properties)

        val closed = AnalyticsEvent.BulkTickClosed("me02.5", ChallengeLevel.Set)
        assertEquals("bulk_tick_closed", closed.name)
        assertEquals(mapOf("set_id" to "me02.5", "level" to "set"), closed.properties)
    }

    /**
     * No amounts (Kevin, 2026-12-22): with the set, how many rows were chosen or cards added can name a card (Team
     * Rocket's one secret rare is Dark Raichu), and so can the set's progress before and after.
     */
    @Test
    fun aBulkTickNeverSaysHowMany() {
        val events = listOf(
            AnalyticsEvent.BulkTickOffered("base5", ChallengeLevel.Set),
            AnalyticsEvent.BulkTickOpened(BulkTickSource.Card, "base5", ChallengeLevel.Set),
            AnalyticsEvent.BulkTicked(BulkTickSource.Card, "base5", ChallengeLevel.Set, allChosen = false),
            AnalyticsEvent.BulkTickUndone("base5", ChallengeLevel.Set),
            AnalyticsEvent.BulkTickClosed("base5", ChallengeLevel.Set),
        )
        // A yes or no, the set, or a choice from a list: no numbers, and none written out as text ("1-10").
        val words = setOf("base5", "set", "card")
        events.forEach { event ->
            assertEquals(emptyMap(), event.properties.filterValues { it !is Boolean && it !in words }, "${event.name} says more than it may")
        }
    }

    @Test
    fun aChangedSetCountsWhatItLeavesOut() {
        val event = AnalyticsEvent.ChallengeChanged("swsh12.5", ChallengeLevel.Set, ChallengeLevel.Master, patternsOff = 1, subsetsOff = 1)
        assertEquals("challenge_changed", event.name)
        assertEquals(
            mapOf(
                "kind" to "set", "set_id" to "swsh12.5", "level_before" to "set", "level" to "master", "patterns_off" to 1,
                "subsets_off" to 1, "editions_off" to 0, "rarities_off" to 0,
            ),
            event.properties,
        )
    }

    @Test
    fun openingSetIncludesSaysWhereAndWhetherItsTracked() {
        val set = AnalyticsEvent.SetIncludesOpened("me02.5", ChallengeLevel.Set, tracked = false)
        assertEquals("set_includes_opened", set.name)
        assertEquals(mapOf("kind" to "set", "set_id" to "me02.5", "level" to "set", "tracked" to false), set.properties)
        assertEquals(
            mapOf("kind" to "illustrator", "illustrator_id" to "sui", "level" to "master", "tracked" to true),
            AnalyticsEvent.SetIncludesOpened(null, ChallengeLevel.Master, tracked = true, illustratorId = "sui").properties,
        )
    }

    @Test
    fun aSetSaysWhichRarityGroupsItLeavesOut() {
        // Ascended Heroes without its special illustration and secret rares; the Dex Challenge has none to say.
        val started = AnalyticsEvent.ChallengeStarted(
            ChallengeKind.Set, "me02.5", ChallengeLevel.Set, returning = false, editionsOff = 0,
            raritiesOff = listOf("special-illustration", "secret"),
        )
        assertEquals(2, started.properties["rarities_off"])
        assertEquals("secret,special-illustration", started.properties["rarity_groups_off"])
        val none = AnalyticsEvent.ChallengeStarted(ChallengeKind.Set, "me02.5", ChallengeLevel.Set, returning = false, editionsOff = 0, raritiesOff = emptyList())
        assertEquals(0, none.properties["rarities_off"])
        assertEquals(false, "rarity_groups_off" in none.properties)
        assertEquals(false, "rarities_off" in AnalyticsEvent.ChallengeStarted(ChallengeKind.Dex, null, null, returning = false).properties)
        val changed = AnalyticsEvent.ChallengeChanged(
            "me02.5", ChallengeLevel.Set, ChallengeLevel.Set, patternsOff = 0, subsetsOff = 0, raritiesOff = listOf("secret"),
        )
        assertEquals(1, changed.properties["rarities_off"])
        assertEquals("secret", changed.properties["rarity_groups_off"])
    }

    @Test
    fun aSetSaysHowManyEditionsItLeavesOut() {
        // Base Set at Master without its 1st Editions; the Dex Challenge has none to say.
        val started = AnalyticsEvent.ChallengeStarted(ChallengeKind.Set, "base1", ChallengeLevel.Master, returning = false, editionsOff = 1)
        assertEquals(mapOf("kind" to "set", "set_id" to "base1", "level" to "master", "returning" to false, "editions_off" to 1), started.properties)
        assertEquals(false, "editions_off" in AnalyticsEvent.ChallengeStarted(ChallengeKind.Dex, null, null, returning = false).properties)
        val changed = AnalyticsEvent.ChallengeChanged("base1", ChallengeLevel.Master, ChallengeLevel.Master, patternsOff = 0, subsetsOff = 0, editionsOff = 2)
        assertEquals(2, changed.properties["editions_off"])
    }

    @Test
    fun theBinderAndCardPagesSayWhereFrom() {
        val switched = AnalyticsEvent.LayoutSwitched(SetLayout.Binder, "sv08.5", ChallengeLevel.Master)
        assertEquals("layout_switched", switched.name)
        assertEquals(mapOf("layout" to "binder", "set_id" to "sv08.5", "level" to "master"), switched.properties)
        val opened = AnalyticsEvent.CardPageOpened(SetLayout.List, "sv08.5", ChallengeLevel.Set)
        assertEquals("card_page_opened", opened.name)
        assertEquals(mapOf("from" to "list", "set_id" to "sv08.5", "level" to "set"), opened.properties)
    }

    @Test
    fun backToTopSaysWhichListAndForASetWhichSet() {
        val dex = AnalyticsEvent.BackToTopUsed(CardList.Dex)
        assertEquals("back_to_top_used", dex.name)
        assertEquals(mapOf("list" to "dex"), dex.properties)
        assertEquals(mapOf("list" to "set_binder", "set_id" to "sv08.5"), AnalyticsEvent.BackToTopUsed(CardList.SetBinder, "sv08.5").properties)
        assertEquals("set_list", AnalyticsEvent.BackToTopUsed(CardList.SetList, "sv08.5").properties["list"])
        assertEquals("set_preview", AnalyticsEvent.BackToTopUsed(CardList.SetPreview, "sv08.5").properties["list"])
    }

    @Test
    fun aPreviewSaysHowFarItWent() {
        val event = AnalyticsEvent.SetPreviewed("sv08.5", cardsOpened = 3, sortedByRarity = true)
        assertEquals("set_previewed", event.name)
        assertEquals(mapOf("set_id" to "sv08.5", "cards_opened" to 3, "sorted_by_rarity" to true), event.properties)
    }

    @Test
    fun imageTroubleSaysOnlyWhy() {
        val down = AnalyticsEvent.CardImagesUnavailable(ImageTrouble.ServerDown)
        assertEquals("card_images_unavailable", down.name)
        assertEquals(mapOf("reason" to "server_down"), down.properties)
        assertEquals(mapOf("reason" to "offline"), AnalyticsEvent.CardImagesUnavailable(ImageTrouble.Offline).properties)
    }

    @Test
    fun theBackupSaysHowTheMainServerFailed() {
        val event = AnalyticsEvent.ImageBackupUsed(MainServerFailure.Error)
        assertEquals("image_backup_used", event.name)
        assertEquals(mapOf("main_server" to "error"), event.properties)
        assertEquals(mapOf("main_server" to "unreachable"), AnalyticsEvent.ImageBackupUsed(MainServerFailure.Unreachable).properties)
    }

    @Test
    fun onlyTypedAndSpokenCatchesSayWhatThePersonChanged() {
        assertEquals(
            mapOf("kind" to "dex", "source" to "voice", "count" to 3, "changed" to 1, "dropped" to 0),
            AnalyticsEvent.CardsCaught(ChallengeKind.Dex, CatchSource.Voice, count = 3, changed = 1).properties,
        )
        assertEquals(
            mapOf("kind" to "set", "source" to "list", "count" to 1),
            AnalyticsEvent.CardsCaught(ChallengeKind.Set, CatchSource.List, count = 1).properties,
        )
    }

    @Test
    fun multiWordValuesUseUnderscores() {
        assertEquals("not_understood", AnalyticsEvent.QuestionAsked(InputMethod.Typed, QuestionResult.NotUnderstood).properties["result"])
        assertEquals("model_unavailable", AnalyticsEvent.QuestionAsked(InputMethod.Voice, QuestionResult.ModelUnavailable).properties["result"])
        assertEquals("waiting_for_wifi", AnalyticsEvent.ModelDownload(DownloadStep.WaitingForWifi).properties["step"])
        assertEquals("mobile_data_tapped", AnalyticsEvent.ModelDownload(DownloadStep.MobileDataTapped).properties["step"])
        assertEquals("continue_tapped", AnalyticsEvent.ModelDownload(DownloadStep.ContinueTapped).properties["step"])
        assertEquals("remove_from_home", AnalyticsEvent.ChallengeMenu(MenuChoice.RemoveFromHome, ChallengeKind.Dex).properties["action"])
        assertEquals("catch_effects", AnalyticsEvent.SettingChanged(Setting.CatchEffects, "false").properties["setting"])
    }

    @Test
    fun aFailedDownloadSaysWhy() {
        assertEquals(mapOf<String, Any>("step" to "requested"), AnalyticsEvent.ModelDownload(DownloadStep.Requested).properties)
        assertEquals(
            listOf(
                "no_answer", "no_connection", "no_space", "pack_unavailable", "app_unavailable", "not_from_play", "access_denied",
                "store_error", "cancelled", "file_missing", "other",
            ),
            DownloadProblem.entries.map { AnalyticsEvent.ModelDownload(DownloadStep.Failed, it).properties["reason"] },
        )
    }

    @Test
    fun theStoresDialogReportsWhatBecameOfIt() {
        fun step(result: DownloadConfirmation) = AnalyticsEvent.ModelDownload(result.step()).properties["step"]
        assertEquals("dialog_accepted", step(DownloadConfirmation.Accepted))
        assertEquals("dialog_declined", step(DownloadConfirmation.Declined))
        assertEquals("dialog_not_shown", step(DownloadConfirmation.NotShown))
    }

    @Test
    fun anAnsweredQuestionSaysHowItWasAnswered() {
        assertEquals(
            mapOf("input" to "typed", "result" to "answered", "used_model" to true, "latency_ms" to 812L),
            AnalyticsEvent.QuestionAsked(InputMethod.Typed, QuestionResult.Answered, usedModel = true, latencyMs = 812).properties,
        )
    }

    @Test
    fun heardCardsAreCountsOnly() {
        val event = AnalyticsEvent.CardsHeard(InputMethod.Voice, names = 4, matched = 3, unclear = 1, sentToModel = 1, modelFailed = false)
        assertEquals("cards_heard", event.name)
        assertEquals(setOf("input", "names", "matched", "unclear", "sent_to_model", "model_failed"), event.properties.keys)
    }

    @Test
    fun everyEventSkipsTheIpLocationAndLeavesOutTheCarrierAndDeviceName() {
        val sent = TrimEvent.run(
            PostHogEvent(
                "Application Opened",
                "id",
                mapOf("\$network_carrier" to "Carrier", "\$device_name" to "husky", "\$os_version" to "17", "kind" to "dex"),
                emptyMap(),
            ),
        )
        assertEquals(mapOf("\$os_version" to "17", "kind" to "dex", "\$geoip_disable" to true), sent.properties)
    }
}
