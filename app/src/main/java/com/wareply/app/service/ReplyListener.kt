// Reads fresh WhatsApp notifications and answers through their own reply action.
package com.wareply.app.service

import android.app.Notification
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.wareply.app.BuildConfig
import com.wareply.app.automation.AutomationPrefs
import com.wareply.app.rules.ChatIdShape
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.HistoryStore
import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.NeverReply
import com.wareply.app.rules.Outcome
import com.wareply.app.rules.PendingHistory
import com.wareply.app.rules.ReplyBuilder
import com.wareply.app.rules.ReplyGuard
import com.wareply.app.rules.ReplyLog
import com.wareply.app.rules.ReplyLogStore
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleStore
import com.wareply.app.rules.RuleTimes
import com.wareply.app.rules.TextMatcher
import com.wareply.app.service.ChatNotifications.MAX_EVENT_KEY
import com.wareply.app.service.ChatNotifications.ReplyAction
import com.wareply.app.service.ChatNotifications.incomingTo
import com.wareply.app.service.ChatNotifications.read
import com.wareply.app.service.ChatNotifications.replyAction
import com.wareply.app.stats.StatsStore
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.DialogflowPrefs
import com.wareply.app.withAppLanguage
import java.time.LocalDateTime
import java.util.Locale
import java.util.concurrent.Semaphore
import kotlin.random.Random

class ReplyListener : NotificationListenerService() {
    private val store by lazy { RuleStore(applicationContext) }
    private val saved by lazy { HistoryStore(applicationContext) }
    private val history by lazy {
        PendingHistory(saved, { rule, chat, at, once -> saved.record(rule, chat, at, once) })
    }
    private val stats by lazy { StatsStore(applicationContext) }
    private val log by lazy { ReplyLogStore(applicationContext) }
    private val prefs by lazy { ReplyPrefs(applicationContext) }
    private val online by lazy { OnlineAnswers(AiPrefs(applicationContext), DialogflowPrefs(applicationContext)) }
    private val reports by lazy { ReplyReports(applicationContext, prefs, AutomationPrefs(applicationContext)) }
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private val intake = Semaphore(MAX_PENDING_NOTIFICATIONS)
    private val answered = LatestTimes()
    private val logged = LatestTimes()
    private val movedChats = LatestTimes()
    private val commands by lazy { OptCommands(prefs) { it === session } }
    private val guard = ReplyGuard()
    private val sender by lazy { ReplySender(applicationContext, guard, stats, log) { activeNotifications } }

    @Volatile private var session: ListenerSession? = null

    override fun onListenerConnected() {
        if (handler == null) {
            val worker = HandlerThread("WAReply notifications", android.os.Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
            thread = worker
            handler = Handler(worker.looper)
        }
        session = ListenerSession(System.currentTimeMillis())
        ListenerConnection.changed(true)
        if (BuildConfig.ISOLATED_FAKE_CHAT) Log.i("WAReplyFakeChat", "listener connected")
    }

    override fun onListenerDisconnected() {
        session = null
        ListenerConnection.changed(false)
        handler?.removeCallbacksAndMessages(ReplySender.CALLBACK)
        // Serialize cleanup with an in-flight send and any work from the next connection.
        handler?.let { worker ->
            worker.post {
                PendingReplies.clear(this, worker)
                history.releaseAll()
                guard.clearInFlight()
            }
        }
    }

    override fun onDestroy() {
        onListenerDisconnected()
        thread?.quitSafely()
        thread = null
        handler = null
        super.onDestroy()
    }

    override fun onNotificationPosted(event: StatusBarNotification) {
        if (!fromChat(event.packageName)) return
        if (event.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val worker = handler ?: return
        val session = session ?: return
        session.notificationQueued()
        if (!intake.tryAcquire()) {
            // The reply queue is bounded. Still inspect this notification for STOP or RESUME.
            try {
                if (event.key.length <= MAX_EVENT_KEY && hasAccess(session)) {
                    val incoming = read(packageName, event.packageName, event.notification)
                    if (incoming != null) commands.apply(incoming, session, System.currentTimeMillis())
                }
            } catch (error: RuntimeException) {
                Log.w(TAG, "Could not inspect a notification: ${error.javaClass.simpleName}")
            } finally {
                session.notificationInspected()
            }
            return
        }
        val queued = SystemClock.elapsedRealtimeNanos()
        val posted = worker.post {
            val started = SystemClock.elapsedRealtimeNanos()
            try {
                if (hasAccess(session)) process(event, worker, session)
            } catch (error: RuntimeException) {
                // A notification shaped in a way nobody foresaw, or a storage error, must cost one
                // message, not the whole process: an uncaught throw here would stop every later reply.
                // Only the kind of error is logged: the exception text can carry message content.
                Log.w(TAG, "Skipped a notification: ${error.javaClass.simpleName}")
            } finally {
                session.notificationInspected()
                intake.release()
                if (BuildConfig.ISOLATED_FAKE_CHAT) {
                    val done = SystemClock.elapsedRealtimeNanos()
                    Log.i("WAReplyFakeChat", "handled in ${(done - started) / 1000} us after ${(started - queued) / 1000} us queued")
                }
            }
        }
        if (!posted) {
            session.notificationInspected()
            intake.release()
        }
    }

    private fun appLocale(): Locale {
        val locales = withAppLanguage().resources.configuration.locales
        return if (locales.isEmpty) Locale.getDefault() else locales.get(0)
    }

    private fun process(event: StatusBarNotification, worker: Handler, session: ListenerSession) {
        val notification = event.notification
        if (event.key.length > MAX_EVENT_KEY) return
        val incoming = read(packageName, event.packageName, notification) ?: return
        val chat = incoming.chat

        moveToStableKey(chat)
        val now = System.currentTimeMillis()
        val lastReply = commands.apply(incoming, session, now) {
            guard.cancelChat(chat.key)
            PendingReplies.cancelChat(this, chat.key)
        }
        val message = incoming.latest
        if (!message.incomingTo(incoming.userKey)) return
        if (!session.accepts(message.timestamp, now)) return
        if (!answered.isNew(event.key, message.timestamp)) return
        val text = message.text ?: return
        if (!TextMatcher.acceptsIncomingText(text)) return
        val body = text.toString()
        val (settings, revision) = store.snapshot()
        if (!settings.enabled) return
        if (session.recordReceived(event.key, message.timestamp)) stats.recordReceived()
        if (NeverReply.matches(prefs.neverReply, body)) return
        if (!lastReply && prefs.optOuts.contains(chat.key)) return

        val local = LocalDateTime.now()
        val phone = if (settings.rules.any { it.phone.isNotEmpty() }) DeviceState.read(this) else emptySet()
        val waiting = guard.hasWaiting(chat.key)
        val rule = RuleEngine.decide(settings.rules, chat, body, local, now, if (waiting) saved else history, phone, Random.Default).first
        if (rule == null || (waiting && !rule.cancelPending)) return
        if (guard.check(chat.key, SystemClock.elapsedRealtime(), prefs.loopLimits, replace = rule.cancelPending) != ReplyGuard.Result.OK) return
        if (rule.silent) {
            if (rule.notify) RuleAlerts.show(this, ruleLabel(rule), ReplyLog.label(chat.title ?: chat.sender))
            return
        }
        val action = replyAction(event.packageName, notification)
        if (action == null) {
            noteNoReplyButton(event.key, message.timestamp)
            return
        }
        val locale = appLocale()
        val plan = ReplyBuilder.plan(rule, chat, body, LocalDateTime.now(), locale, Random.Default)
        if (plan.texts.isEmpty()) return

        answered.remember(event.key, message.timestamp)
        // Counts as answered while it waits, so a delayed rule cannot fire twice, and the chat is blocked from starting
        // a second reply. The pause and the per-minute budget start only when the reply is really sent.
        if (rule.cancelPending) PendingReplies.cancelChat(this, chat.key)
        val hold = history.hold(rule.id, chat.key, now, rule.once)
        val ticket = guard.begin(chat.key) { history.release(hold) }
        val release = { guard.dropped(ticket) }
        val chatLabel = ReplyLog.label(chat.title ?: chat.sender)
        val live = {
            !ticket.cancelled && session === this.session && fromChat(event.packageName) &&
                !NeverReply.matches(prefs.neverReply, body) && RuleTimes.inSchedule(rule, LocalDateTime.now()) &&
                (rule.phone.isEmpty() || DeviceState.read(this).containsAll(rule.phone)) &&
                (!prefs.optOuts.contains(chat.key) || (lastReply && session.isLastStop(chat.key, message.timestamp))) &&
                store.isCurrent(revision) &&
                hasAccess(session) && !ticket.cancelled
        }
        // The rule's delay counts from now, so time spent waiting on a server is not added on top of it.
        val asked = SystemClock.elapsedRealtime()
        val later = { answer: Answer ->
            val texts = answer.texts
            if (texts.isEmpty() || !live()) {
                release()
            } else {
                val delay = ReplyBuilder.remainingDelay(plan.delaySeconds * 1000L, SystemClock.elapsedRealtime() - asked)
                PendingReplies.schedule(
                    this, worker, ReplySender.CALLBACK, chat.key, chatLabel, texts.first(), delay,
                    onDrop = { release() },
                ) {
                    // Counted as answered only when the reply was really handed to WhatsApp.
                    val gaps = ReplyBuilder.gaps(rule, texts.size, Random.Default)
                    val reply = Reply(event.packageName, event.key, chat, chatLabel, rule)
                    var attempted = false
                    val deliverPart: (ReplyAction, String) -> Boolean = { target, partText ->
                        session.handOver {
                            store.deliverIfCurrent(revision) {
                                live() && run {
                                    attempted = true
                                    ChatNotifications.handOver(this, target, partText)
                                }
                            }
                        }
                    }
                    if (sender.send(action, reply, texts, 0, worker, gaps, ticket, live, deliverPart)) {
                        history.commit(hold)
                        log.add(
                            LogEntry(
                                System.currentTimeMillis(), chatLabel, chat.group, Outcome.REPLIED, ReplyLog.label(ruleLabel(rule)),
                                fallback = answer.fallback, stale = answer.stale,
                            ),
                        )
                        reports.logReply(body, texts, chat, rule)
                        reports.announce(chat, rule)
                        if (rule.notify) RuleAlerts.show(this, ruleLabel(rule), chatLabel)
                    } else {
                        val shouldRecord = attempted && live()
                        release()
                        if (shouldRecord) noteNoReplyButton(event.key, message.timestamp)
                    }
                }
            }
        }
        // Return to the listener worker before scheduling, so late results see the current session.
        val deliver: (Answer) -> Unit = { answer -> worker.post { later(answer) } }
        if (!online.ask(rule, chat, body, now, plan.texts, locale, live, deliver)) later(Answer(plan.texts))
    }

    /**
     * Move pauses and first-message marks to the stable key when a chat starts providing an id.
     */
    private fun moveToStableKey(chat: Conversation) {
        if (chat.id == null || !movedChats.isNew(chat.key, 1L)) return
        if (BuildConfig.DEBUG) Log.i(TAG, "Chat id shape: ${ChatIdShape.of(chat.id)}")
        movedChats.remember(chat.key, 1L)
        saved.moveChat(chat.legacyKey, chat.key)
    }

    /**
     * WhatsApp chats, or in debug builds the built-in fake chat. While "fake chat only" is on, a
     * debug build ignores real WhatsApp messages so testing never answers a real person.
     */
    private fun fromChat(packageName: String): Boolean =
        ChatPackages.isAnswered(packageName, this.packageName.takeIf { BuildConfig.FAKE_CHAT }, prefs.fakeChatOnly, prefs.chatSources)

    /**
     * The log holds only replies that were sent. A message that got none leaves no entry; only a missing Reply button is noted
     * (its time, once per message), so the Doesn't work? check can still tell the user.
     */
    private fun noteNoReplyButton(key: String, timestamp: Long) {
        if (!logged.isNew(key, timestamp)) return
        logged.remember(key, timestamp)
        log.noteNoReplyButton(System.currentTimeMillis())
    }

    private fun hasAccess(session: ListenerSession): Boolean =
        session === this.session && ListenerConnection.accessGranted(this) && session === this.session

    private companion object {
        const val TAG = "WAReply"
        const val MAX_PENDING_NOTIFICATIONS = 8
    }
}
