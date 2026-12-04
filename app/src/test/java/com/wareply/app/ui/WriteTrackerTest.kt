// How the screen treats background saves: shown at once, rolled back only when every save is done.
package com.wareply.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WriteTrackerTest {
    @Test
    fun aSuccessfulSaveKeepsTheScreenAndBecomesCommitted() {
        val saves = WriteTracker("off")
        saves.start()
        assertTrue(saves.saving)
        assertNull(saves.finish("on", saved = true))
        assertFalse(saves.saving)
        assertEquals("on", saves.committed)
    }

    @Test
    fun aFailedSaveRollsBackToWhatIsOnDisk() {
        val saves = WriteTracker("off")
        saves.start()
        assertEquals("off", saves.finish("on", saved = false))
        assertEquals("off", saves.committed)
        assertFalse(saves.saving)
    }

    @Test
    fun aFailureWaitsForLaterSavesBeforeRollingBack() {
        val saves = WriteTracker("a")
        saves.start() // a -> b
        saves.start() // b -> c
        assertNull("c may still succeed, so b's failure must not undo it", saves.finish("b", saved = false))
        assertTrue(saves.saving)
        assertNull(saves.finish("c", saved = true))
        assertEquals("c", saves.committed)
    }

    @Test
    fun theLastFailureRollsBackToTheLastSuccess() {
        val saves = WriteTracker("a")
        saves.start()
        saves.start()
        assertNull(saves.finish("b", saved = true))
        assertEquals("b", saves.finish("c", saved = false))
    }

    @Test
    fun aReloadIsIgnoredWhileSaving() {
        val saves = WriteTracker("a")
        saves.start()
        assertFalse(saves.reload("disk"))
        assertEquals("a", saves.committed)
        saves.finish("b", saved = true)
        assertTrue(saves.reload("disk"))
        assertEquals("disk", saves.committed)
    }

    @Test
    fun anExtraFinishNeverGoesNegative() {
        val saves = WriteTracker("a")
        saves.finish("b", saved = true)
        assertFalse(saves.saving)
        saves.start()
        assertTrue(saves.saving)
    }
}
