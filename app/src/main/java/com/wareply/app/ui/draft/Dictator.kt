// Voice input for the AI draft page, through Android's own speech recognizer: no library in the
// app. F-Droid builds use only the on-device recognizer, so audio never leaves the phone; GitHub
// and Play builds use the phone's default speech service, usually Google's, which may send audio
// to its provider. The microphone shows only when the phone has a recognizer of the right kind.
package com.wareply.app.ui.draft

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wareply.app.BuildConfig

/** One page's dictation: whether it is listening, what it has heard so far, and why it last stopped. */
@Stable
class Dictator internal constructor(private val context: Context, private val onText: (String) -> Unit) {
    /** False on phones without a speech recognizer of the kind this build uses; the microphone stays hidden. */
    val available: Boolean = available(context)

    var listening by mutableStateOf(false)
        private set

    /** Words heard so far, shown while listening; the final text goes to [onText]. */
    var partial by mutableStateOf("")
        private set

    /** Microphone level from 0 to 1, for the listening pulse. */
    var level by mutableFloatStateOf(0f)
        private set

    var error by mutableStateOf<DictationError?>(null)
        private set

    private var recognizer: SpeechRecognizer? = null
    private var request: Intent? = null

    /**
     * The silence watch. Recognizers decide on their own when speech has ended, and some keep the
     * microphone open long after the user went quiet, so the page ends the take itself by the
     * rules in [Dictation.timeUp]. Times are [SystemClock.elapsedRealtime].
     */
    private val main = Handler(Looper.getMainLooper())
    private var startedAt = 0L
    private var lastVoiceAt: Long? = null
    private var stopping = false

    private val watch = object : Runnable {
        override fun run() {
            if (!listening || stopping) return
            if (Dictation.timeUp(SystemClock.elapsedRealtime(), startedAt, lastVoiceAt)) stop() else main.postDelayed(this, WATCH_MILLIS)
        }
    }

    /** After a stop, the recognizer should answer at once; one that does not is cut off with what it heard so far. */
    private val giveUp = Runnable {
        if (!listening) return@Runnable
        val heard = partial.trim()
        recognizer?.cancel()
        finish(error = if (heard.isEmpty()) DictationError.NOTHING_HEARD else null)
        if (heard.isNotEmpty()) onText(heard)
    }

    private fun heardVoice() {
        lastVoiceAt = SystemClock.elapsedRealtime()
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = heardVoice()
        override fun onRmsChanged(rmsdB: Float) {
            level = Dictation.level(rmsdB)
            if (Dictation.isVoice(rmsdB)) heardVoice()
        }
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            level = 0f
        }
        override fun onError(error: Int) {
            val reason = Dictation.errorOf(error)
            // On-device speech may lack this language's pack: ask the phone to fetch it, and say so.
            if (reason == DictationError.LANGUAGE && BuildConfig.ON_DEVICE_SPEECH && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val intent = request
                if (intent != null) {
                    try {
                        recognizer?.triggerModelDownload(intent)
                    } catch (_: RuntimeException) {
                        // The phone cannot fetch it; the message still says what is missing.
                    }
                }
            }
            finish(error = reason)
        }
        override fun onResults(results: Bundle?) {
            val text = Dictation.best(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION))
            finish(error = if (text == null) DictationError.NOTHING_HEARD else null)
            text?.let(onText)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            val words = Dictation.best(partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)) ?: return
            // New words are proof of talking even when the level stays low, as with a quiet voice.
            if (words != partial) heardVoice()
            partial = words
        }
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    /** Starts listening in [languageTag], the app's language, so a Hebrew or Arabic user is heard in it. */
    fun start(languageTag: String) {
        if (listening || !available) return
        val speech = recognizer ?: create()?.also { recognizer = it }
        if (speech == null) {
            error = DictationError.FAILED
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, BuildConfig.ON_DEVICE_SPEECH)
            // A hint only: many recognizers ignore it, which is why the silence watch exists.
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, Dictation.SILENCE_MILLIS)
        request = intent
        error = null
        partial = ""
        stopping = false
        startedAt = SystemClock.elapsedRealtime()
        lastVoiceAt = null
        listening = true
        speech.setRecognitionListener(listener)
        try {
            speech.startListening(intent)
        } catch (_: RuntimeException) {
            finish(error = DictationError.FAILED)
            return
        }
        main.postDelayed(watch, WATCH_MILLIS)
    }

    /** Stops listening, by hand or after silence; what was heard still arrives as the result. */
    fun stop() {
        if (!listening || stopping) return
        stopping = true
        main.removeCallbacks(watch)
        recognizer?.stopListening()
        main.postDelayed(giveUp, STOP_GRACE_MILLIS)
    }

    /** Drops whatever is being heard, as when the app leaves the screen. */
    fun cancel() {
        if (!listening) return
        recognizer?.cancel()
        finish(error = null)
    }

    /** The permission dialog was refused. */
    fun denied() {
        error = DictationError.PERMISSION
    }

    fun dismissError() {
        error = null
    }

    /** Frees the recognizer when the page closes. */
    fun release() {
        main.removeCallbacks(watch)
        main.removeCallbacks(giveUp)
        recognizer?.destroy()
        recognizer = null
        listening = false
    }

    private fun finish(error: DictationError?) {
        main.removeCallbacks(watch)
        main.removeCallbacks(giveUp)
        listening = false
        stopping = false
        partial = ""
        level = 0f
        this.error = error
    }

    private fun create(): SpeechRecognizer? = try {
        if (BuildConfig.ON_DEVICE_SPEECH) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else null
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
    } catch (_: RuntimeException) {
        null
    }

    private companion object {
        /** How often the silence watch looks. */
        const val WATCH_MILLIS = 250L

        /** How long a stopped recognizer gets to hand over its result. */
        const val STOP_GRACE_MILLIS = 2_000L

        fun available(context: Context): Boolean = try {
            if (BuildConfig.ON_DEVICE_SPEECH) {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            } else {
                SpeechRecognizer.isRecognitionAvailable(context)
            }
        } catch (_: RuntimeException) {
            false
        }
    }
}
