// Settings saved by an earlier release must read back the same, whichever class holds them now.
package com.wareply.app

import android.content.SharedPreferences
import androidx.core.content.edit
import com.wareply.app.automation.AutomationPrefs
import com.wareply.app.automation.EventTarget
import com.wareply.app.rules.FakePreferences
import com.wareply.app.rules.LoopLimits
import com.wareply.app.service.ChatPackages
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.update.UpdatePrefs
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.DialogflowPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedSettingsTest {
    private fun saved(fill: SharedPreferences.Editor.() -> Unit) = FakePreferences().apply { edit { fill() } }

    @Test fun `opt-out words, blocked phrases and limits survive an update`() {
        val prefs = ReplyPrefs(
            saved {
                putString("opt_out_word", "stop")
                putString("opt_in_word", "start")
                putString("never_reply", "code, password")
                putInt("loop_cooldown_seconds", 30)
                putInt("loop_per_minute", 7)
                putString("chat_sources", "101")
                putBoolean("pending_notifications", true)
                putString("log_url", "https://example.com/log")
            },
        )
        assertEquals("stop", prefs.optOutWord)
        assertEquals("start", prefs.optInWord)
        assertEquals(listOf("code", "password"), prefs.neverReply)
        assertEquals(LoopLimits.of(30, 7), prefs.loopLimits)
        assertEquals(ChatPackages.Sources(business = false), prefs.chatSources)
        assertTrue(prefs.pendingNotifications)
        assertEquals("https://example.com/log", prefs.logUrl)
    }

    @Test fun `a chat that opted out is still opted out`() {
        val store = FakePreferences()
        ReplyPrefs(store).optOuts.stop("d:Dana", "Dana", 5L)
        assertTrue(store.all.keys.single().startsWith("opted_out_chat:"))
        assertTrue(ReplyPrefs(store).optOuts.contains("d:Dana"))
    }

    @Test fun `appearance, update and automation choices survive an update`() {
        val store = saved {
            putString("theme_mode", "DARK")
            putString("language", "he")
            putBoolean("doodle", true)
            putBoolean("auto_update", false)
            putBoolean("auto_download_updates", true)
            putString("update_auto_attempted", "0.1.3")
            putString("update_prompted", "0.1.2")
            putLong("last_update_check", 9L)
            putBoolean("automation_on", true)
            putString("automation_token", "abc")
            putString("automation_events", "TASKER")
        }
        val app = AppPrefs(store)
        assertEquals(ThemeMode.DARK, app.themeMode)
        assertEquals("he", app.legacyLanguage)
        assertTrue(app.doodle)
        val updates = UpdatePrefs(store)
        assertFalse(updates.autoUpdate)
        assertTrue(updates.autoDownloadUpdates)
        assertEquals(listOf("0.1.3", "0.1.2"), listOf(updates.updateAutoAttempted, updates.updatePrompted))
        assertEquals(9L, updates.lastUpdateCheck)
        val automation = AutomationPrefs(store)
        assertTrue(automation.automationOn)
        assertEquals("abc", automation.automationToken)
        assertEquals(EventTarget.TASKER, automation.automationEvents)
    }

    @Test fun `the chosen model, address and Dialogflow language survive an update`() {
        val store = saved {
            putString("ai_model", "my-model")
            putString("ai_endpoint", "https://example.com/v1/chat/completions")
            putString("dialogflow_language", "he")
        }
        assertEquals("my-model", AiPrefs(store).aiModel)
        assertEquals("https://example.com/v1/chat/completions", AiPrefs(store).aiEndpoint)
        assertEquals("he", DialogflowPrefs(store).dialogflowLanguage)
    }
}
