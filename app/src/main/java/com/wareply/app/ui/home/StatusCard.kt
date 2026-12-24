// The card on Home that says whether replies are on, with the switch.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.home

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.ReplyLogStore
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleSearch
import com.wareply.app.rules.WizardGoal
import com.wareply.app.service.ReplyListener
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.ChatSwitch
import com.wareply.app.ui.help.label
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.update.Updates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * What the app is doing, what it did last, and the master switch. A stalled connection offers a
 * reconnect, while a missing grant opens Android settings.
 */
@Composable
internal fun StatusCard(state: UiState, accessGranted: Boolean, vm: AppViewModel, openAccessSettings: () -> Unit) {
    val context = LocalContext.current
    val connected by ReplyListener.connection.collectAsStateWithLifecycle()
    var last by remember { mutableStateOf<LogEntry?>(null) }
    LaunchedEffect(connected, state.statsCache, state.settings.enabled) {
        last = withContext(Dispatchers.IO) { ReplyLogStore(context.applicationContext).read().firstOrNull() }
    }
    val on = state.settings.enabled
    var waitingForListener by remember(connected, on, accessGranted) { mutableStateOf(true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, connected, on, accessGranted) {
        if (!connected && on && accessGranted) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                waitingForListener = true
                delay(LISTENER_GRACE_MILLIS)
                waitingForListener = false
            }
        }
    }
    val status = homeStatus(accessGranted, connected, on, anyRuleOn(state.settings.rules), waitingForListener)
    val colors = MaterialTheme.colorScheme
    val name = stringResource(R.string.automation)
    val title = stringResource(
        when (status) {
            HomeStatus.OK -> R.string.home_status_ok
            HomeStatus.NO_ACCESS -> R.string.home_status_lost
            HomeStatus.CONNECTING -> R.string.home_status_connecting
            HomeStatus.DISCONNECTED -> R.string.home_status_disconnected
            HomeStatus.OFF -> R.string.home_status_off
            HomeStatus.NO_RULE_ON -> R.string.home_status_no_rule_on
        },
    )
    val detail = last?.let {
        stringResource(
            R.string.home_status_last,
            stringResource(it.outcome.label()),
            DateUtils.getRelativeTimeSpanString(it.at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
        )
    } ?: stringResource(R.string.home_status_none)
    val reconnect = { ReplyListener.reconnect(context) }
    val fix: (() -> Unit)? = when (status) {
        HomeStatus.NO_ACCESS -> openAccessSettings
        HomeStatus.DISCONNECTED -> reconnect
        else -> null
    }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = if (status.isError) colors.errorContainer else colors.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().padding(start = Space.m, top = Space.s, bottom = Space.s, end = Space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when {
                    status.isError -> Icons.Outlined.NotificationsOff
                    status == HomeStatus.OK -> Icons.Outlined.CheckCircle
                    else -> Icons.Outlined.PauseCircle
                },
                contentDescription = null,
                tint = when {
                    status.isError -> colors.onErrorContainer
                    status == HomeStatus.OK -> colors.primary
                    else -> colors.onSurfaceVariant
                },
            )
            Column(
                Modifier.weight(1f).padding(horizontal = Space.m).heightIn(min = UiSize.touchTarget)
                    .let { if (fix != null) it.clickable(role = Role.Button, onClick = fix) else it },
                verticalArrangement = Arrangement.Center,
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = if (status.isError) colors.onErrorContainer else colors.onSurface)
                Text(
                    detail, style = MaterialTheme.typography.bodySmall,
                    color = if (status.isError) colors.onErrorContainer else colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.clip(MaterialTheme.shapes.extraLarge)
                    .toggleable(value = on, role = Role.Switch) { if (it && !accessGranted) openAccessSettings() else vm.setEnabled(it) }
                    .semantics { contentDescription = name }
                    .heightIn(min = UiSize.touchTarget).padding(horizontal = Space.s),
                contentAlignment = Alignment.Center,
            ) { ChatSwitch(on) }
        }
    }
}
