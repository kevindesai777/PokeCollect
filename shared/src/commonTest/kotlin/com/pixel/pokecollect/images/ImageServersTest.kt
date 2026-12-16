package com.pixel.pokecollect.images

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which server is asked first, and when the screens say pictures can't load. */
class ImageServersTest {

    private var time = 0L
    private val servers = ImageServers(now = { time })
    private val url = "https://assets.tcgdex.net/en/base/base1/4/low.webp"

    @Test
    fun theMainServerComesFirstThenTheBackups() {
        assertEquals(
            listOf(
                url,
                "https://assets.eu-west.tcgdex.net/en/base/base1/4/low.webp",
                "https://assets.as-south.tcgdex.net/en/base/base1/4/low.webp",
            ),
            servers.sources(url),
        )
    }

    @Test
    fun aUrlElsewhereHasNoBackup() {
        assertEquals(listOf("https://example.com/a.webp"), servers.sources("https://example.com/a.webp"))
    }

    @Test
    fun afterTheMainServerFailsTheBackupsComeFirstForFiveMinutes() {
        servers.answered(mainFailed = true)
        assertEquals("https://assets.eu-west.tcgdex.net/en/base/base1/4/low.webp", servers.sources(url).first())
        assertEquals(url, servers.sources(url).last())
        // A backup asked first doesn't keep the main server out: it gets another go after five minutes.
        time += ImageServers.BACKUPS_FIRST_MS - 1
        servers.answered(mainFailed = false)
        time += 1
        assertEquals(url, servers.sources(url).first())
    }

    @Test
    fun threeFailuresInARowAreTrouble() {
        servers.failed(url, ImageFailure.ServerError)
        servers.failed(url, ImageFailure.ServerError)
        assertNull(servers.trouble)
        servers.failed(url, ImageFailure.ServerError)
        assertEquals(ImageTrouble.ServerDown, servers.trouble)
        assertEquals(url, servers.lastFailed)
    }

    @Test
    fun noAnswerFromAnyServerIsOffline() {
        repeat(3) { servers.failed(url, ImageFailure.Unreachable) }
        assertEquals(ImageTrouble.Offline, servers.trouble)
    }

    @Test
    fun anAnswerClearsTroubleAndReloadsThePlaceholders() {
        repeat(3) { servers.failed(url, ImageFailure.ServerError) }
        servers.answered(mainFailed = false)
        assertNull(servers.trouble)
        assertNull(servers.lastFailed)
        assertEquals(1, servers.reloads)
        // Placeholders reload after any failure, even one too few for the note.
        servers.failed(url, ImageFailure.ServerError)
        servers.answered(mainFailed = false)
        assertEquals(2, servers.reloads)
        // Nothing failed: nothing to reload.
        servers.answered(mainFailed = false)
        assertEquals(2, servers.reloads)
    }

    @Test
    fun aSuccessInBetweenStartsTheCountAgain() {
        repeat(2) { servers.failed(url, ImageFailure.ServerError) }
        servers.answered(mainFailed = false)
        repeat(2) { servers.failed(url, ImageFailure.ServerError) }
        assertNull(servers.trouble)
    }
}
