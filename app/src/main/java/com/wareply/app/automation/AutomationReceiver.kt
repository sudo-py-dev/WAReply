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
        if (!prefs.automationOn) return
        val token = try {
            intent.getStringExtra(Automation.EXTRA_TOKEN)
        } catch (_: RuntimeException) {
            return
        }
        val command = Automation.parse(
            intent.action,
            token,
            prefs.automationToken,
            prefs.automationOn,
        ) ?: return
        val store = RuleStore(context)
        val settings = store.read()
        store.save(settings.copy(enabled = Automation.apply(settings.enabled, command)))
    }
}
