// The round button beside the AI message box works like a chat app's: microphone, send, stop or wait.
package com.wareply.app.ui.draft

import org.junit.Assert.assertEquals
import org.junit.Test

class BarActionTest {
    @Test
    fun emptyBoxListensWhenTheMicrophoneWorks() {
        assertEquals(BarAction.LISTEN, barAction(running = false, listening = false, empty = true, canListen = true))
    }

    @Test
    fun emptyBoxWithoutMicrophoneOffersSend() {
        assertEquals(BarAction.SEND, barAction(running = false, listening = false, empty = true, canListen = false))
    }

    @Test
    fun textInTheBoxSends() {
        assertEquals(BarAction.SEND, barAction(running = false, listening = false, empty = false, canListen = true))
    }

    @Test
    fun listeningStops() {
        assertEquals(BarAction.STOP, barAction(running = false, listening = true, empty = true, canListen = true))
        assertEquals(BarAction.STOP, barAction(running = false, listening = true, empty = false, canListen = true))
    }

    @Test
    fun aRunningRequestWaits() {
        assertEquals(BarAction.WAIT, barAction(running = true, listening = false, empty = false, canListen = true))
    }
}
