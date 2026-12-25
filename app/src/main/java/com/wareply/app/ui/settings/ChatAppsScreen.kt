// Settings for reply sources, with icons loaded from the installed WhatsApp packages.
package com.wareply.app.ui.settings

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.core.graphics.drawable.toBitmap
import com.wareply.app.R
import com.wareply.app.service.ChatPackages
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.components.SwitchRow
import com.wareply.app.ui.components.ltr
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class InstalledChatApp(
    val packageName: String,
    val kind: ChatPackages.Kind,
    val label: String,
    val icon: ImageBitmap,
)

private fun PackageManager.installedChatApps(): List<InstalledChatApp> {
    val official = listOf(ChatPackages.WHATSAPP, ChatPackages.BUSINESS).mapNotNull { name ->
        try {
            getApplicationInfo(name, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val clones = queryIntentActivities(launcher, 0)
        .mapNotNull { it.activityInfo?.applicationInfo }
        .filter { ChatPackages.kind(it.packageName) == ChatPackages.Kind.CLONE }
        .distinctBy { it.packageName }
    return (official + clones).mapNotNull { app ->
        val kind = ChatPackages.kind(app.packageName) ?: return@mapNotNull null
        val icon = getApplicationIcon(app).toBitmap(width = 96, height = 96).asImageBitmap()
        InstalledChatApp(app.packageName, kind, getApplicationLabel(app).toString(), icon)
    }.sortedBy { it.packageName }
}

@Composable
fun ChatAppsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { ReplyPrefs(context.applicationContext) }
    val installed by produceState(emptyList<InstalledChatApp>(), context.packageManager) {
        value = withContext(Dispatchers.IO) { context.packageManager.installedChatApps() }
    }
    var sources by remember { mutableStateOf(prefs.chatSources) }
    fun change(next: ChatPackages.Sources) {
        prefs.chatSources = next
        sources = prefs.chatSources
    }

    val whatsapp = installed.firstOrNull { it.kind == ChatPackages.Kind.WHATSAPP }
    val business = installed.firstOrNull { it.kind == ChatPackages.Kind.BUSINESS }
    val clones = installed.filter { it.kind == ChatPackages.Kind.CLONE }
    SubPage(stringResource(R.string.chat_apps_title), vm::back, spacing = Space.m) {
        Hint(stringResource(R.string.chat_apps_info))
        RowGroup(
            listOf(
                {
                    SwitchRow(
                        Icons.Outlined.Smartphone,
                        stringResource(R.string.chat_apps_whatsapp),
                        stringResource(R.string.chat_apps_whatsapp_info),
                        sources.whatsapp,
                        leading = { PackageIcon(whatsapp, Icons.Outlined.Smartphone) },
                    ) { change(sources.copy(whatsapp = it)) }
                },
                {
                    SwitchRow(
                        Icons.Outlined.Business,
                        stringResource(R.string.chat_apps_business),
                        stringResource(R.string.chat_apps_business_info),
                        sources.business,
                        leading = { PackageIcon(business, Icons.Outlined.Business) },
                    ) { change(sources.copy(business = it)) }
                },
            ),
        )
        RowGroup(
            buildList<@Composable () -> Unit> {
                add {
                    SwitchRow(
                        Icons.Outlined.Apps,
                        stringResource(R.string.chat_apps_clones),
                        stringResource(R.string.chat_apps_clones_info),
                        sources.clones,
                    ) { change(sources.copy(clones = it)) }
                }
                clones.forEach { app -> add { InstalledPackageRow(app) } }
            },
        )
        if (sources.enabledCount == 0) Hint(stringResource(R.string.chat_apps_none))
    }
}

@Composable
private fun InstalledPackageRow(app: InstalledChatApp) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = UiSize.listRowMinHeight).padding(horizontal = Space.l, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PackageIcon(app, Icons.Outlined.Apps)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
            Text(app.label, style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content))
            Hint(ltr(app.packageName))
        }
    }
}

@Composable
private fun PackageIcon(app: InstalledChatApp?, fallback: ImageVector) {
    Box(Modifier.size(UiSize.listIconSize), contentAlignment = Alignment.Center) {
        if (app != null) {
            Image(app.icon, contentDescription = null, modifier = Modifier.fillMaxSize())
        } else {
            // The app is not installed, so there is no icon to read: draw a plain tile so the rows line up.
            Box(
                Modifier.fillMaxSize().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(fallback, contentDescription = null, modifier = Modifier.fillMaxSize(FALLBACK_GLYPH), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private const val FALLBACK_GLYPH = 0.6f
