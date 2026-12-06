package com.wareply.app.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// These parts run on a phone (shared preferences, handlers, notifications) and the unit tests have
// no device, so these tests read the sources and pin the ordering that keeps replies correct.
class ReplyFlowGuardTest {
    private fun source(path: String) = File("src/main/java/com/wareply/app/$path").readText()

    @Test fun `automation changes the switch in one atomic update`() {
        val receiver = source("automation/AutomationReceiver.kt")
        assertTrue(receiver.contains("store.update {"))
        assertFalse("no separate read then save", receiver.contains("store.save("))
        val store = source("rules/RuleStore.kt")
        assertTrue(store.contains("private val LOCK = Any()"))
        assertFalse("no per-instance lock", store.contains("@Synchronized"))
        assertTrue(store.substringAfter("fun saveRules(").substringBefore("fun setEnabled(").contains("synchronized(LOCK)"))
        assertTrue(store.substringAfter("fun setEnabled(").substringBefore("fun update(").contains("synchronized(LOCK)"))
        val viewModel = source("ui/AppViewModel.kt")
        assertTrue(viewModel.contains("store.saveRules(settings.rules)"))
    }

    @Test fun `a reply counts as answered only after it was handed over`() {
        val listener = source("service/ReplyListener.kt")
        val callback = listener.substringAfter("PendingReplies.schedule(").substringBefore("val webUrl")
        val sendAt = callback.indexOf("send(action")
        val commitAt = callback.indexOf("history.commit(hold)")
        assertTrue(sendAt in 0 until commitAt)
        assertTrue("the pause starts only after the send", sendAt in 0 until callback.indexOf("guard.sent("))
        assertTrue(callback.contains("onDrop = { release() }"))
        assertTrue(listener.contains("history.release(hold)\n            guard.dropped(chat.key)"))
        val send = listener.substringAfter("private fun send(").substringBefore("private class ReplyAction")
        assertTrue(send.indexOf("!hasAccess(session)") in 0 until send.indexOf("action.target.send("))
    }

    @Test fun `queued network jobs check that replies are still on before calling out`() {
        val listener = source("service/ReplyListener.kt")
        // The web, Dialogflow, AI and sheet jobs each check before calling out.
        assertEquals(4, Regex("if \\(!live\\(\\)\\)").findAll(listener).count())
    }

    @Test fun `cancelling a waiting reply releases its hold and a late notification is removed`() {
        val pending = source("service/PendingReplies.kt")
        val schedule = pending.substringAfter("fun schedule(").substringBefore("fun cancelChat(")
        val clear = pending.substringAfter("fun clear(").substringBefore("internal fun cancel(")
        val sendNow = pending.substringAfter("internal fun sendNow(").substringBefore("private fun take(")
        assertTrue(schedule.contains(")) onDrop()"))
        assertTrue(schedule.contains("take(id)?.onDrop?.invoke()"))
        assertTrue(clear.contains("it.handler === handler"))
        assertTrue(clear.contains("entry.onDrop()"))
        assertTrue(sendNow.contains("take(id)?.onDrop?.invoke()"))
        assertTrue(pending.contains("id !in entries"))
    }

    @Test fun `results from an old listener connection cannot queue another reply`() {
        val listener = source("service/ReplyListener.kt")
        val disconnect = listener.substringAfter("override fun onListenerDisconnected()").substringBefore("override fun onDestroy()")
        assertTrue(disconnect.indexOf("session = null") in 0 until disconnect.indexOf("removeCallbacksAndMessages"))
        assertTrue(listener.contains("session === this.session && accessGranted(this)"))
        assertTrue(listener.contains("texts.isEmpty() || !live()"))
        assertTrue(listener.contains("worker.post { later(answer) }"))
    }

    @Test fun `the listener reads the chat id and moves old history to it`() {
        val listener = source("service/ReplyListener.kt")
        assertTrue(listener.contains("NotificationCompat.getShortcutId(notification)"))
        assertTrue(listener.contains("NotificationCompat.getLocusId(notification)"))
        assertTrue(listener.indexOf("moveToStableKey(chat)") in 0 until listener.indexOf("guard.check(chat.key"))
    }

    @Test fun `a cut-short reply is logged with how many parts went out`() {
        val listener = source("service/ReplyListener.kt")
        val send = listener.substringAfter("private fun send(").substringBefore("private class ReplyAction")
        assertTrue(send.contains("MultiPartReply<ReplyAction>"))
        assertTrue(send.contains("Outcome.PARTIAL_REPLY"))
        assertTrue(send.contains("freshAction(reply)"))
    }
}
