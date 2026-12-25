// The frame of every page below the main tabs: top bar, scrolling column and section headers.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** A page with a back arrow (none when [onBack] is null, as on the tab pages), a title and a scrolling column that stays above the keyboard. */
@Composable
fun SubPage(
    title: String,
    onBack: (() -> Unit)?,
    snackbar: SnackbarHostState? = null,
    spacing: Dp = Space.s,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        snackbarHost = { snackbar?.let { ToastHost(it) } },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                title = { Text(title) },
                actions = actions,
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        if (bottomBar == null) {
            Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
                PageColumn(Modifier, spacing, content)
            }
        } else {
            // A bar pinned under the page, like a chat's message box. It spans the full width down to the bottom
            // edge, and keeps its own controls clear of the gesture bar, the keyboard and cutouts (see [BarInsets]).
            Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), horizontalAlignment = Alignment.CenterHorizontally) {
                PageColumn(Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), spacing, content)
                bottomBar()
            }
        }
    }
}

/**
 * What a bar pinned under a [SubPage] keeps its controls clear of: the gesture or button bar, the
 * keyboard (whichever is taller) and, in landscape, cutouts and side bars. Its background may go under them.
 */
val BarInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)

@Composable
private fun PageColumn(modifier: Modifier, spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.widthIn(max = UiSize.contentMaxWidth).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** A small heading above a group of settings rows. */
@Composable
fun SectionHeader(text: String) {
    Text(
        text,
        Modifier.fullBleed().padding(start = Space.l, top = Space.l, bottom = Space.xs).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}
