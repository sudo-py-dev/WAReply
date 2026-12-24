// Dictating a rule description: the decisions behind the microphone on the AI draft page, kept
// pure so they can be tested. The recognizer itself lives in VoiceInput.kt. Spoken text is only
// ever put in the description field; it is never logged and never sent anywhere by WAReply.
package com.wareply.app.ui.draft

import android.annotation.SuppressLint
import android.speech.SpeechRecognizer

/** Why listening ended without text, in terms the page can show. */
enum class DictationError { NOTHING_HEARD, PERMISSION, BUSY, NETWORK, LANGUAGE, FAILED }

object Dictation {
    /**
     * What a recognizer error means for the user, or null when it needs no message: a client
     * error is what many recognizers report after the user stops listening themself.
     * The newer codes are plain numbers, so reading them on an older phone is safe.
     */
    @SuppressLint("InlinedApi")
    fun errorOf(code: Int): DictationError? = when (code) {
        SpeechRecognizer.ERROR_CLIENT -> null

        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> DictationError.NOTHING_HEARD

        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> DictationError.PERMISSION

        SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> DictationError.BUSY

        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
        -> DictationError.NETWORK

        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> DictationError.LANGUAGE

        else -> DictationError.FAILED
    }

    /** The recognizer's best guess: the first non-blank result, trimmed, or null when it heard nothing. */
    fun best(results: List<String>?): String? = results?.firstOrNull { it.isNotBlank() }?.trim()

    /**
     * The description after dictation: [spoken] added after what is already typed, on the same line
     * with one space, so several takes build one description. Cut at [max], like a paste.
     */
    fun append(current: String, spoken: String, max: Int): String {
        val words = spoken.trim()
        if (words.isEmpty()) return current.take(max)
        val start = current.trimEnd()
        val joined = if (start.isEmpty()) words else "$start $words"
        return joined.take(max)
    }

    /** Microphone level from the recognizer (about -2 to 10 dB) as 0 to 1, for the listening pulse. */
    fun level(rmsDb: Float): Float = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)

    /** Quiet after speaking this long ends the take: long enough to pause and think, short enough not to wait. */
    const val SILENCE_MILLIS = 3_000L

    /** Saying nothing at all this long after the microphone opened ends it. */
    const val NO_SPEECH_MILLIS = 7_000L

    /** No take runs longer than this, even in a noisy room that never goes quiet. */
    const val MAX_MILLIS = 60_000L

    /** Loudness, in the recognizer's dB, that counts as someone talking rather than room noise. */
    const val VOICE_DB = 4f

    /** Whether a microphone level is someone talking. */
    fun isVoice(rmsDb: Float): Boolean = rmsDb >= VOICE_DB

    /**
     * Whether listening should stop on its own at [now]: [SILENCE_MILLIS] after the last voice, or
     * [NO_SPEECH_MILLIS] after the start when nothing was said ([lastVoiceAt] null), and never past
     * [MAX_MILLIS]. All times come from the same monotonic clock.
     */
    fun timeUp(now: Long, startedAt: Long, lastVoiceAt: Long?): Boolean = when {
        now - startedAt >= MAX_MILLIS -> true
        lastVoiceAt == null -> now - startedAt >= NO_SPEECH_MILLIS
        else -> now - lastVoiceAt >= SILENCE_MILLIS
    }
}
