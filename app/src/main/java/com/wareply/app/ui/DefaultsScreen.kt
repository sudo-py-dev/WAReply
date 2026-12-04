// Settings pages for what a new rule starts with. They reuse the rule editor's own screens.
package com.wareply.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.wareply.app.AppPrefs
import com.wareply.app.rules.Rule

@Composable
fun DefaultsScreen(vm: AppViewModel, delay: Boolean) {
    val prefs = AppPrefs(LocalContext.current.applicationContext)
    var rule by remember { mutableStateOf(prefs.ruleDefaults) }
    val change: ((Rule) -> Rule) -> Unit = { edit ->
        rule = edit(rule)
        prefs.ruleDefaults = rule
        rule = prefs.ruleDefaults
    }
    if (delay) DelayScreen(rule, change, vm::back) else WhoScreen(rule, emptyList(), change, vm::back, defaults = true)
}
