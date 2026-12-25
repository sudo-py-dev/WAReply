// Ties the speech recognizer to the describe-a-rule page: its lifetime and the microphone permission.
package com.wareply.app.ui.draft

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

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
