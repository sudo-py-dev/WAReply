// Receives broadcasts from Tasker, MacroDroid and similar apps. Off until the user turns it on.
package com.wareply.app.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wareply.app.AppPrefs
import com.wareply.app.rules.RuleStore

class AutomationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = AppPrefs(context)
        val command = Automation.parse(
            intent.action,
            intent.getStringExtra(Automation.EXTRA_TOKEN),
            prefs.automationToken,
            prefs.automationOn,
        ) ?: return
        val store = RuleStore(context)
        val settings = store.read()
        store.save(settings.copy(enabled = Automation.apply(settings.enabled, command)))
    }
}
