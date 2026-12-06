// Reads fresh WhatsApp notifications and answers through their own reply action.
package com.wareply.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.os.BundleCompat
import com.wareply.app.AppPrefs
import com.wareply.app.BuildConfig
import com.wareply.app.automation.Automation
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.HistoryStore
import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.NeverReply
import com.wareply.app.rules.OptCommand
import com.wareply.app.rules.OptOut
import com.wareply.app.rules.OptOuts
import com.wareply.app.rules.Outcome
import com.wareply.app.rules.PendingHistory
import com.wareply.app.rules.ReplyLog
import com.wareply.app.rules.ReplyLogStore
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleStore
import com.wareply.app.rules.Verdict
import com.wareply.app.stats.StatsStore
import com.wareply.app.web.AiReply
import com.wareply.app.web.DialogflowClient
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.SheetCache
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply
import com.wareply.app.withAppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDateTime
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
    private val prefs by lazy { AppPrefs(applicationContext) }
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private val network = SafeWorker()
    private val intake = Semaphore(MAX_PENDING_NOTIFICATIONS)
    private val answered = LinkedHashMap<String, Long>()
    private val logged = LinkedHashMap<String, Long>()
    private val chatCooldown = LinkedHashMap<String, Long>()
    private val recentSends = ArrayDeque<Long>()

    @Volatile private var session: ListenerSession? = null

    override fun onListenerConnected() {
        if (handler == null) {
            val worker = HandlerThread("WAReply notifications", android.os.Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
            thread = worker
            handler = Handler(worker.looper)
        }
        session = ListenerSession(System.currentTimeMillis())
        connectionState.value = true
        if (BuildConfig.ISOLATED_FAKE_CHAT) Log.i("WAReplyFakeChat", "listener connected")
    }

    override fun onListenerDisconnected() {
        session = null
        connectionState.value = false
        handler?.removeCallbacksAndMessages(REPLY_CALLBACK)
        // Serialize cleanup with an in-flight send and any work from the next connection.
        handler?.let { worker ->
            worker.post {
                PendingReplies.clear(this, worker)
                history.releaseAll()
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
        if (!intake.tryAcquire()) {
            if (BuildConfig.ISOLATED_FAKE_CHAT) Log.i("WAReplyFakeChat", "busy, skipped a notification")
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
                intake.release()
                if (BuildConfig.ISOLATED_FAKE_CHAT) {
                    val done = SystemClock.elapsedRealtimeNanos()
                    Log.i("WAReplyFakeChat", "handled in ${(done - started) / 1000} us after ${(started - queued) / 1000} us queued")
                }
            }
        }
        if (!posted) intake.release()
    }

    /** Applies a stop or resume word. True when this message is the chat's last answered one. */
    private fun applyOptOut(chat: Conversation, body: String): Boolean {
        var lastReply = false
        when (OptOut.command(prefs.optOutWord, prefs.optInWord, body)) {
            OptCommand.RESUME -> optedOut().let { if (it.remove(chat.key)) saveOptedOut(it) }

            OptCommand.STOP -> {
                // This message is still answered, so a rule can send a last reply. Later ones are not.
                val chats = optedOut()
                if (chat.key !in chats) {
                    chats.add(chat.key)
                    saveOptedOut(chats)
                    lastReply = true
                }
            }

            null -> Unit
        }
        return lastReply
    }

    private fun appLocale(): java.util.Locale {
        val locales = withAppLanguage().resources.configuration.locales
        return if (locales.isEmpty) java.util.Locale.getDefault() else locales.get(0)
    }

    private fun process(event: StatusBarNotification, worker: Handler, session: ListenerSession) {
        val notification = event.notification
        if (event.key.length > MAX_EVENT_KEY) return
        val incoming = read(event.packageName, notification) ?: return
        val (message, chat) = incoming

        moveToStableKey(chat)
        val now = System.currentTimeMillis()
        if (!session.accepts(message.timestamp, now)) return
        if (message.timestamp <= (answered[event.key] ?: 0L)) return
        val text = message.text ?: return
        if (BuildConfig.ISOLATED_FAKE_CHAT) Log.i("WAReplyFakeChat", "received length for ${chat.key}: ${text.length}")
        if (!RuleEngine.acceptsIncomingText(text)) return
        val body = text.toString()
        val settings = store.read()
        if (!settings.enabled) {
            record(event.key, message.timestamp, chat, Outcome.AUTOMATION_OFF)
            return
        }
        if (message.timestamp > (logged[event.key] ?: 0L)) stats.recordReceived()
        if (NeverReply.matches(prefs.neverReply, body)) {
            return record(event.key, message.timestamp, chat, Outcome.FILTERED)
        }
        val lastReply = applyOptOut(chat, body)
        if (!lastReply && chat.key in optedOut()) return record(event.key, message.timestamp, chat, Outcome.OPTED_OUT)
        when (allowed(chat.key)) {
            Guard.COOLDOWN -> return record(event.key, message.timestamp, chat, Outcome.COOLDOWN)
            Guard.RATE_LIMIT -> return record(event.key, message.timestamp, chat, Outcome.RATE_LIMIT)
            Guard.OK -> Unit
        }

        val local = LocalDateTime.now()
        val phone = if (settings.rules.any { it.phone.isNotEmpty() }) DeviceState.read(this) else emptySet()
        val (rule, verdict) = RuleEngine.decide(settings.rules, chat, body, local, now, history, phone, Random.Default)
        if (rule == null) {
            record(event.key, message.timestamp, chat, Outcome.NO_RULE, verdict = verdict)
            return
        }
        if (rule.silent) {
            record(event.key, message.timestamp, chat, Outcome.EXCEPTION, rule = rule)
            if (rule.notify) RuleAlerts.show(this, ruleLabel(rule), ReplyLog.label(chat.title ?: chat.sender))
            return
        }
        val action = replyAction(event.packageName, notification)
        if (action == null) {
            record(event.key, message.timestamp, chat, Outcome.NO_REPLY_BUTTON, rule = rule)
            return
        }
        val locale = appLocale()
        val plan = RuleEngine.plan(rule, chat, body, LocalDateTime.now(), locale, Random.Default)
        if (plan.texts.isEmpty()) return

        remember(answered, event.key, message.timestamp)
        remember(chatCooldown, chat.key, SystemClock.elapsedRealtime())
        recentSends.addLast(SystemClock.elapsedRealtime())
        // Counts as answered while it waits, so a delayed rule cannot fire twice. It is stored for
        // good only when the reply is really sent.
        val hold = history.hold(rule.id, chat.key, now, rule.once)
        if (rule.cancelPending) PendingReplies.cancelChat(this, chat.key)
        val chatLabel = ReplyLog.label(chat.title ?: chat.sender)
        val live = { hasAccess(session) && store.read().enabled }
        val later = { texts: List<String> ->
            if (texts.isEmpty() || !live()) {
                history.release(hold)
            } else {
                PendingReplies.schedule(
                    this, worker, REPLY_CALLBACK, chat.key, chatLabel, texts.first(), plan.delaySeconds * 1000L,
                    onDrop = { history.release(hold) },
                ) {
                    // Counted as answered only when the reply was really handed to WhatsApp.
                    if (live() && send(action, rule.id, texts, 0, worker, session, RuleEngine.gaps(rule, texts.size, Random.Default))) {
                        history.commit(hold)
                        log.add(LogEntry(System.currentTimeMillis(), chatLabel, chat.group, Outcome.REPLIED, ReplyLog.label(ruleLabel(rule))))
                        logReply(body, texts, chat, rule)
                        announce(chat, rule)
                        if (rule.notify) RuleAlerts.show(this, ruleLabel(rule), chatLabel)
                    } else {
                        history.release(hold)
                        if (live()) record(event.key, message.timestamp, chat, Outcome.NO_REPLY_BUTTON, rule = rule)
                    }
                }
            }
        }
        // Return to the listener worker before scheduling, so late results see the current session.
        val deliver = { texts: List<String> ->
            if (!worker.post { later(texts) }) history.release(hold)
        }
        val webUrl = rule.webUrl
        if (WebReply.validUrl(webUrl)) {
            val payload = WebReply.payload(body, chat.sender, chat.title, chat.number, now, ruleLabel(rule))
            val headers = WebReply.headers(rule.webHeaders).orEmpty()
            network.run(plan.texts, { if (!live()) plan.texts else WebReply.choose(WebClient.fetch(webUrl, payload, headers), plan.texts) }, deliver)
            return
        }
        val dialogflow = if (rule.dialogflow) prefs.dialogflowConfig() else null
        if (dialogflow != null) {
            network.run(plan.texts, {
                if (live()) DialogflowClient.ask(dialogflow, chat.key, body)?.let(::listOf) ?: plan.texts else plan.texts
            }, deliver)
            return
        }
        val ai = if (rule.aiPrompt.isNotBlank()) prefs.aiConfig() else null
        if (ai != null && AiReply.ready(ai.key, ai.endpoint, ai.model, rule.aiPrompt)) {
            val request = AiReply.requestBody(ai.model, rule.aiPrompt, body, ai.endpoint)
            network.run(plan.texts, {
                if (!live()) plan.texts else WebClient.ask(ai.endpoint, ai.key, request)?.let(::listOf) ?: plan.texts
            }, deliver)
        } else if (SheetReply.validUrl(rule.sheetUrl)) {
            val sheetUrl = rule.sheetUrl.trim()
            network.run(plan.texts, {
                if (!live()) return@run plan.texts
                SheetReply.find(sheetRows(sheetUrl), body)
                    ?.let { listOf(RuleEngine.fill(it, chat, body, LocalDateTime.now(), locale)) } ?: plan.texts
            }, deliver)
        } else {
            later(plan.texts)
        }
    }

    private val movedChats = LinkedHashMap<String, Long>()

    /**
     * A chat that has a stable id takes over what was saved under its old name-based key (pauses, first-message marks,
     * opt-outs), once per chat. After that a rename no longer resets them.
     */
    private fun moveToStableKey(chat: Conversation) {
        if (chat.id == null || chat.key in movedChats) return
        remember(movedChats, chat.key, 1L)
        saved.moveChat(chat.legacyKey, chat.key)
        val chats = optedOut()
        if (chats.rename(chat.legacyKey, chat.key)) saveOptedOut(chats)
    }

    private var optedOutChats: OptOuts? = null

    /** The chats that opted out. Read once, then kept; all notifications run on one thread. */
    private fun optedOut(): OptOuts = optedOutChats ?: OptOuts.decode(prefs.optedOutChats).also { optedOutChats = it }

    private fun saveOptedOut(chats: OptOuts) {
        prefs.optedOutChats = OptOuts.encode(chats.toList())
    }

    private val sheets = SheetCache(SystemClock::elapsedRealtime, WebClient::download)

    private fun sheetRows(url: String): List<SheetReply.Row> = sheets.rows(url)

    /**
     * WhatsApp chats, or in debug builds the built-in fake chat. While "fake chat only" is on, a
     * debug build ignores real WhatsApp messages so testing never answers a real person.
     */
    private fun fromChat(packageName: String): Boolean = when {
        BuildConfig.FAKE_CHAT && packageName == this.packageName -> true
        ChatPackages.isChat(packageName) -> !prefs.fakeChatOnly && ChatPackages.isAllowed(packageName, prefs.chatSources)
        else -> false
    }

    private fun read(packageName: String, notification: Notification): Pair<NotificationCompat.MessagingStyle.Message, Conversation>? {
        return try {
            val extras = notification.extras
            if (extras == null || !extras.containsKey(Notification.EXTRA_IS_GROUP_CONVERSATION) ||
                (packageName == this.packageName && !extras.getBoolean(FAKE_CHAT_EXTRA))
            ) {
                null
            } else {
                val group = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
                val messages = BundleCompat.getParcelableArray(extras, Notification.EXTRA_MESSAGES, Bundle::class.java)
                if (messages == null || messages.size !in 1..MAX_NOTIFICATION_MESSAGES) return null
                val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
                val latest = style?.messages?.lastOrNull()
                val sender = latest?.person
                val name = sender?.name
                val user = style?.user?.name
                val title = style?.conversationTitle
                if (style == null || sender == null || name.exceedsNameLimit() || user.exceedsNameLimit() ||
                    (group && title.exceedsNameLimit()) || name?.toString() == user?.toString()
                ) {
                    null
                } else {
                    val number = sender.uri?.takeIf { it.length <= Rule.MAX_NAME_ENTRY }?.let(Uri::parse)?.takeIf { it.scheme == "tel" }
                        ?.schemeSpecificPart?.let(RuleEngine::phoneNumber)
                    val id = (NotificationCompat.getShortcutId(notification) ?: NotificationCompat.getLocusId(notification)?.id)
                        ?.takeIf { it.isNotBlank() && it.length <= Conversation.MAX_ID }
                    latest to Conversation(
                        group, if (group) title?.toString() else null, name?.toString(), number, ChatPackages.kind(packageName)?.name, id,
                    )
                }
            }
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun replyAction(packageName: String, notification: Notification): ReplyAction? {
        return try {
            val action = notification.actions.orEmpty().singleOrNull {
                it?.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY
            } ?: return null
            val target = action.actionIntent ?: return null
            if (target.creatorPackage != packageName) return null
            val input = action.remoteInputs.orEmpty().singleOrNull { it?.allowFreeFormInput == true } ?: return null
            if (input.resultKey.isNullOrBlank() || input.resultKey.length > MAX_EVENT_KEY) return null
            ReplyAction(target, input)
        } catch (_: RuntimeException) {
            // An unusable external action cannot safely receive a reply.
            null
        }
    }

    private enum class Guard { OK, COOLDOWN, RATE_LIMIT }

    /** Guards against reply loops with another bot and against flooding WhatsApp. */
    private fun allowed(chatKey: String): Guard {
        val elapsed = SystemClock.elapsedRealtime()
        val limits = prefs.loopLimits
        if (chatCooldown[chatKey]?.let { elapsed - it < limits.cooldownMs } == true) return Guard.COOLDOWN
        while (recentSends.isNotEmpty() && elapsed - recentSends.first() > RATE_WINDOW_MS) recentSends.removeFirst()
        return if (recentSends.size < limits.perMinute) Guard.OK else Guard.RATE_LIMIT
    }

    /** Sends a copy of the reply to the user's own log address, when one is set. Never delays the reply. */
    private fun logReply(body: String, texts: List<String>, chat: Conversation, rule: Rule) {
        val url = prefs.logUrl
        if (!WebReply.validUrl(url)) return
        val payload = WebReply.logPayload(
            body, texts.joinToString("\n"), chat.sender, chat.title, chat.number, ruleLabel(rule), System.currentTimeMillis(),
        )
        network.run(Unit, { WebClient.post(url, payload) }, {})
    }

    /** Tells the app the user chose, if any, that a reply went out. Never carries names or text. */
    private fun announce(chat: Conversation, rule: Rule) {
        val spec = Automation.replied(prefs.automationEvents, ruleLabel(rule), chat.group, System.currentTimeMillis()) ?: return
        try {
            val intent = Intent(spec.action).setPackage(spec.packageName)
            intent.putExtra(Automation.EXTRA_RULE, spec.rule)
            intent.putExtra(Automation.EXTRA_GROUP, spec.group)
            intent.putExtra(Automation.EXTRA_TIME, spec.timeMillis)
            sendBroadcast(intent)
        } catch (_: RuntimeException) {
            // The chosen app is missing or refuses the broadcast; the reply was already sent.
        }
    }

    /** The name shown in the log: the rule's own name, or its first keyword. */
    private fun ruleLabel(rule: Rule): String =
        rule.name.ifBlank { RuleEngine.keywords(rule.trigger).firstOrNull().orEmpty() }

    /** Logs a message that got no reply, once per message even when WhatsApp updates its notification. */
    private fun record(key: String, timestamp: Long, chat: Conversation, outcome: Outcome, rule: Rule? = null, verdict: Verdict? = null) {
        if (timestamp <= (logged[key] ?: 0L)) return
        remember(logged, key, timestamp)
        log.add(
            LogEntry(
                System.currentTimeMillis(),
                ReplyLog.label(chat.title ?: chat.sender),
                chat.group,
                outcome,
                rule?.let { ReplyLog.label(ruleLabel(it)) },
                verdict,
            ),
        )
    }

    /** Hands one reply to WhatsApp and schedules the rest. False when it could not be handed over. */
    private fun send(
        action: ReplyAction,
        ruleId: String,
        texts: List<String>,
        index: Int,
        worker: Handler,
        session: ListenerSession,
        gaps: List<Long>,
    ): Boolean {
        if (index >= texts.size || !hasAccess(session) || !store.read().enabled) return false
        try {
            val intent = Intent()
            val results = Bundle().apply { putCharSequence(action.input.resultKey, texts[index]) }
            RemoteInput.addResultsToIntent(arrayOf(action.input), intent, results)
            RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
            action.target.send(this, 0, intent)
            // One answer counts once, however many messages it sends.
            if (index == 0) stats.recordReplied(ruleId)
            if (index + 1 < texts.size && session === this.session) {
                worker.postDelayed({
                    send(action, ruleId, texts, index + 1, worker, session, gaps)
                }, REPLY_CALLBACK, gaps.getOrElse(index) { RuleEngine.BETWEEN_REPLIES_MS })
            }
            return true
        } catch (_: PendingIntent.CanceledException) {
            // WhatsApp withdrew the action before the reply could be sent.
        } catch (_: SecurityException) {
            // The notification action is no longer available to this listener.
        } catch (_: IllegalArgumentException) {
            // A malformed remote input cannot receive a reply.
        }
        return false
    }

    private class ReplyAction(val target: PendingIntent, val input: RemoteInput)

    private fun hasAccess(session: ListenerSession): Boolean =
        session === this.session && accessGranted(this)

    companion object {
        private val connectionState = MutableStateFlow(false)
        val connection = connectionState.asStateFlow()

        fun accessGranted(context: Context): Boolean =
            context.getSystemService(NotificationManager::class.java)
                ?.isNotificationListenerAccessGranted(ComponentName(context, ReplyListener::class.java)) == true

        /**
         * Some phones keep notification access granted after an update or a force stop but never
         * reconnect the listener, so no reply is ever sent. Turning the component off and on makes
         * Android bind it again; asking politely first covers the phones that honor a rebind.
         */
        fun reconnect(context: Context) {
            if (connection.value || !accessGranted(context)) return
            val component = ComponentName(context, ReplyListener::class.java)
            val packages = context.packageManager
            try {
                requestRebind(component)
                packages.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
                packages.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
            } catch (error: RuntimeException) {
                Log.w(TAG, "Listener reconnect failed: ${error.javaClass.simpleName}")
            }
        }

        /** Marks a notification posted by the debug fake chat. */
        const val FAKE_CHAT_EXTRA = "com.wareply.app.FAKE_CHAT"
        private const val TAG = "WAReply"
        private const val RATE_WINDOW_MS = 60_000L
        private const val MAX_REMEMBERED = 256
        private const val MAX_PENDING_NOTIFICATIONS = 8
        private const val MAX_NOTIFICATION_MESSAGES = 25
        private const val MAX_EVENT_KEY = 512
        private val REPLY_CALLBACK = Any()

        private fun CharSequence?.exceedsNameLimit(): Boolean = this != null && length > Rule.MAX_NAME_ENTRY

        private fun remember(map: LinkedHashMap<String, Long>, key: String, value: Long) {
            map[key] = value
            if (map.size > MAX_REMEMBERED) map.keys.firstOrNull()?.let(map::remove)
        }
    }
}
