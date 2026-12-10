// Voice input for the AI draft page, through Android's own speech recognizer: no library in the
// app. F-Droid builds use only the on-device recognizer, so audio never leaves the phone; GitHub
// and Play builds use the phone's default speech service, usually Google's, which may send audio
// to its provider. The microphone shows only when the phone has a recognizer of the right kind.
package com.wareply.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wareply.app.BuildConfig
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlinx.coroutines.delay
import java.util.Locale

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

/** A dictation tied to this screen: freed when it leaves, and cut off when the app goes to the background. */
@Composable
fun rememberDictator(onText: (String) -> Unit): Dictator {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onText)
    val dictator = remember(context) { Dictator(context) { latest(it) } }
    DisposableEffect(dictator) { onDispose { dictator.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { dictator.cancel() }
    return dictator
}

/** What a tap on the microphone does: asks for the microphone once, then listens in the app's language. */
@Composable
fun rememberListen(dictator: Dictator): () -> Unit {
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0].toLanguageTag()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) dictator.start(language) else dictator.denied()
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            dictator.start(language)
        } else {
            ask.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

/**
 * The message box while listening, like a chat app's voice note: a bin that drops the take, a red dot
 * that beats with the voice, the time so far, and the words heard so far.
 */
@Composable
fun ListeningBar(dictator: Dictator, modifier: Modifier = Modifier) {
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SECOND_MILLIS)
            seconds++
        }
    }
    val beat by rememberInfiniteTransition(label = "recording").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(BEAT_MILLIS), RepeatMode.Reverse),
        label = "recording dot",
    )
    val grow by animateFloatAsState(1f + dictator.level * 0.6f, label = "voice level")
    Row(
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = dictator::cancel) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cancel), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.size(UiSize.iconL), contentAlignment = Alignment.Center) {
            Box(Modifier.size(RECORDING_DOT).scale(grow).alpha(beat).background(MaterialTheme.colorScheme.error, CircleShape))
        }
        Text(
            "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60),
            Modifier.padding(horizontal = Space.s),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            dictator.partial.ifEmpty { stringResource(R.string.voice_listening) },
            Modifier.weight(1f).padding(end = Space.l),
            style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
            color = if (dictator.partial.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Above the message box while listening: that it stops by itself, and who turns the voice into text. */
@Composable
fun ListeningNote(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.voice_auto_stop) + " " +
            stringResource(if (BuildConfig.ON_DEVICE_SPEECH) R.string.voice_privacy_device else R.string.voice_privacy_service),
        modifier.fillMaxWidth().padding(horizontal = Space.m),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Why listening stopped, with the way out: the app's settings for the microphone, or OK. */
@Composable
fun DictationProblem(dictator: Dictator) {
    val context = LocalContext.current
    val error = dictator.error ?: return
    Row(
        Modifier.fillMaxWidth().padding(start = Space.m).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(error.message()),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        if (error == DictationError.PERMISSION) {
            TextButton(onClick = { openAppInfo(context) }) { Text(stringResource(R.string.voice_open_settings)) }
        } else {
            TextButton(onClick = dictator::dismissError) { Text(stringResource(R.string.voice_dismiss)) }
        }
    }
}

private const val SECOND_MILLIS = 1_000L
private const val BEAT_MILLIS = 600
private val RECORDING_DOT = 10.dp

private fun DictationError.message(): Int = when (this) {
    DictationError.NOTHING_HEARD -> R.string.voice_error_nothing
    DictationError.PERMISSION -> R.string.voice_error_permission
    DictationError.BUSY -> R.string.voice_error_busy
    DictationError.NETWORK -> R.string.voice_error_network
    DictationError.LANGUAGE -> if (BuildConfig.ON_DEVICE_SPEECH) R.string.voice_error_language_device else R.string.voice_error_language
    DictationError.FAILED -> R.string.voice_error_failed
}

/** WAReply's app info page, where the microphone can be allowed after the dialog was refused. */
private fun openAppInfo(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    } catch (_: ActivityNotFoundException) {
        // Nothing to open on this phone.
    }
}
