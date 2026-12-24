package com.wareply.app.ui.draft

import android.speech.SpeechRecognizer
import com.wareply.app.ui.components.description
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationTest {
    @Test fun `spoken text starts an empty description`() {
        assertEquals("answer at night", Dictation.append("", "  answer at night ", 500))
    }

    @Test fun `a second take continues the description with one space`() {
        assertEquals("answer at night and on Saturday", Dictation.append("answer at night  ", "and on Saturday", 500))
    }

    @Test fun `dictation is cut at the description limit like a paste`() {
        assertEquals("abc d", Dictation.append("abc", "defgh", 5))
        assertEquals("x".repeat(8) + " y", Dictation.append("x".repeat(8), "yyyy", 10))
    }

    @Test fun `silence leaves the typed text as it is`() {
        assertEquals("keep me ", Dictation.append("keep me ", "   ", 500))
    }

    @Test fun `the best result is the first one with words`() {
        assertEquals("שלום", Dictation.best(listOf(" ", " שלום ", "other")))
        assertNull(Dictation.best(listOf("", " ")))
        assertNull(Dictation.best(null))
    }

    @Test fun `stopping by hand shows no error`() {
        assertNull(Dictation.errorOf(SpeechRecognizer.ERROR_CLIENT))
    }

    @Test fun `recognizer errors become messages the user can act on`() {
        assertEquals(DictationError.NOTHING_HEARD, Dictation.errorOf(SpeechRecognizer.ERROR_NO_MATCH))
        assertEquals(DictationError.NOTHING_HEARD, Dictation.errorOf(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertEquals(DictationError.PERMISSION, Dictation.errorOf(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
        assertEquals(DictationError.BUSY, Dictation.errorOf(SpeechRecognizer.ERROR_RECOGNIZER_BUSY))
        assertEquals(DictationError.NETWORK, Dictation.errorOf(SpeechRecognizer.ERROR_NETWORK))
        assertEquals(DictationError.NETWORK, Dictation.errorOf(SpeechRecognizer.ERROR_SERVER_DISCONNECTED))
        assertEquals(DictationError.LANGUAGE, Dictation.errorOf(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE))
        assertEquals(DictationError.LANGUAGE, Dictation.errorOf(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED))
        assertEquals(DictationError.FAILED, Dictation.errorOf(SpeechRecognizer.ERROR_AUDIO))
        assertEquals(DictationError.FAILED, Dictation.errorOf(999))
    }

    @Test fun `a pause shorter than the silence limit keeps listening`() {
        assertFalse(Dictation.timeUp(now = 10_000 + Dictation.SILENCE_MILLIS - 1, startedAt = 0, lastVoiceAt = 10_000))
    }

    @Test fun `quiet after speaking stops listening`() {
        assertTrue(Dictation.timeUp(now = 10_000 + Dictation.SILENCE_MILLIS, startedAt = 0, lastVoiceAt = 10_000))
    }

    @Test fun `saying nothing at all gets longer before it stops`() {
        assertFalse(Dictation.timeUp(now = Dictation.SILENCE_MILLIS + 1, startedAt = 0, lastVoiceAt = null))
        assertFalse(Dictation.timeUp(now = Dictation.NO_SPEECH_MILLIS - 1, startedAt = 0, lastVoiceAt = null))
        assertTrue(Dictation.timeUp(now = Dictation.NO_SPEECH_MILLIS, startedAt = 0, lastVoiceAt = null))
    }

    @Test fun `a take never runs past the limit, even while talking`() {
        assertTrue(Dictation.timeUp(now = Dictation.MAX_MILLIS, startedAt = 0, lastVoiceAt = Dictation.MAX_MILLIS))
    }

    @Test fun `only a level above room noise counts as talking`() {
        assertFalse(Dictation.isVoice(0f))
        assertFalse(Dictation.isVoice(Dictation.VOICE_DB - 0.1f))
        assertTrue(Dictation.isVoice(Dictation.VOICE_DB))
    }

    @Test fun `the microphone level stays between 0 and 1`() {
        assertEquals(0f, Dictation.level(-10f))
        assertEquals(1f, Dictation.level(40f))
        assertEquals(0.5f, Dictation.level(4f))
    }
}
