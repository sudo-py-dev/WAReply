// What shows while the app listens, and what to do when it cannot.
package com.wareply.app.ui.draft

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
