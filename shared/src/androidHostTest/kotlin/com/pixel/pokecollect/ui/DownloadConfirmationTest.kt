package com.pixel.pokecollect.ui

import android.app.Activity
import kotlin.test.Test
import kotlin.test.assertEquals

class DownloadConfirmationTest {
    @Test
    fun agreeingIsAccepted() {
        assertEquals(DownloadConfirmation.Accepted, downloadConfirmation(Activity.RESULT_OK, failedToOpen = false))
    }

    @Test
    fun turningItDownOrGoingBackIsDeclined() {
        assertEquals(DownloadConfirmation.Declined, downloadConfirmation(Activity.RESULT_CANCELED, failedToOpen = false))
    }

    @Test
    fun aDialogAndroidCouldNotStartWasNeverShown() {
        assertEquals(DownloadConfirmation.NotShown, downloadConfirmation(Activity.RESULT_CANCELED, failedToOpen = true))
    }
}
