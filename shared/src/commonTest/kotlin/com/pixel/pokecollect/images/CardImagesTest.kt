package com.pixel.pokecollect.images

import coil3.network.HttpException
import coil3.network.NetworkResponse
import okio.IOException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Only an image TCGdex doesn't have is remembered; an offline failure is tried again next time. */
class CardImagesTest {

    @Test
    fun aNotFoundIsAMissingImage() {
        assertTrue(isMissingImage(HttpException(NetworkResponse(code = 404))))
    }

    @Test
    fun aServerErrorIsTriedAgain() {
        assertFalse(isMissingImage(HttpException(NetworkResponse(code = 500))))
        assertFalse(isMissingImage(HttpException(NetworkResponse(code = 503))))
    }

    @Test
    fun noConnectionIsTriedAgain() {
        assertFalse(isMissingImage(IOException("Unable to resolve host assets.tcgdex.net")))
    }
}
