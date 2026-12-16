package com.pixel.pokecollect.images

import coil3.network.HttpException
import coil3.network.NetworkResponse
import okio.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

/** Only an image TCGdex doesn't have is remembered; a server error or no connection is tried again, elsewhere first. */
class CardImagesTest {

    @Test
    fun aNotFoundIsAMissingImage() {
        assertEquals(ImageFailure.Missing, imageFailure(HttpException(NetworkResponse(code = 404))))
    }

    @Test
    fun anyOtherHttpErrorIsTheServer() {
        assertEquals(ImageFailure.ServerError, imageFailure(HttpException(NetworkResponse(code = 500))))
        assertEquals(ImageFailure.ServerError, imageFailure(HttpException(NetworkResponse(code = 503))))
        assertEquals(ImageFailure.ServerError, imageFailure(HttpException(NetworkResponse(code = 429))))
    }

    @Test
    fun noAnswerIsUnreachable() {
        assertEquals(ImageFailure.Unreachable, imageFailure(IOException("Unable to resolve host assets.tcgdex.net")))
    }
}
