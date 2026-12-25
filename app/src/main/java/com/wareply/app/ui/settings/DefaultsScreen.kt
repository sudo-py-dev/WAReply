// New-rule defaults reuse the rule editor's recipient and delay controls.
package com.wareply.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.components.SectionHeader
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.editor.DelayOptions
import com.wareply.app.ui.editor.RecipientOptions
import com.wareply.app.ui.theme.Space

@Composable
fun DefaultsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { ReplyPrefs(context.applicationContext) }
    var rule by remember { mutableStateOf(prefs.ruleDefaults) }
    val change: ((Rule) -> Rule) -> Unit = { edit ->
        prefs.ruleDefaults = edit(rule)
        rule = prefs.ruleDefaults
    }
    SubPage(stringResource(R.string.rule_defaults_title), vm::back, spacing = Space.m) {
        SectionHeader(stringResource(R.string.who))
        RecipientOptions(rule, emptyList(), change)
        SectionHeader(stringResource(R.string.delay))
        DelayOptions(rule, change)
    }
}
