package com.pixel.pokecollect.model

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Play's dialog, which only opens once an update has brought it: [openDialog] in virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class OpenDialogTest {
    private val updates = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var dialogHere = false
    private var opened = 0
    private var asked = 0

    private fun show(): Boolean {
        if (dialogHere) opened++
        return dialogHere
    }

    @Test
    fun aDialogAlreadyHereOpensWithoutAsking() = runTest {
        dialogHere = true
        assertTrue(openDialog(::show, { asked++ }, updates))
        assertEquals(1 to 0, opened to asked)
    }

    @Test
    fun withoutOnePlayIsAskedAndItOpensWhenItComes() = runTest {
        val askAgain = {
            asked++
            launch {
                delay(800)
                updates.emit(Unit) // an update that brings no dialog
                delay(800)
                dialogHere = true
                updates.emit(Unit)
            }
            Unit
        }
        assertTrue(openDialog(::show, askAgain, updates))
        assertEquals(1 to 1, opened to asked)
        assertEquals(1_600, currentTime)
    }

    @Test
    fun anAnswerThatComesAtOnceIsNotMissed() = runTest {
        val askAgain = {
            dialogHere = true
            assertTrue(updates.tryEmit(Unit))
        }
        assertTrue(openDialog(::show, askAgain, updates))
        assertEquals(1, opened)
    }

    @Test
    fun withoutAnAnswerItGivesUpAfterFiveSeconds() = runTest {
        assertFalse(openDialog(::show, { asked++ }, updates))
        assertEquals(0 to 1, opened to asked)
        assertEquals(5_000, currentTime)
    }
}
