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
import com.wareply.app.rules.ChatIdMigration
import com.wareply.app.rules.ChatIdShape
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.HistoryStore
import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.MultiPartReply
import com.wareply.app.rules.NeverReply
import com.wareply.app.rules.OptCommand
import com.wareply.app.rules.OptOut
import com.wareply.app.rules.Outcome
import com.wareply.app.rules.OwnMessage
import com.wareply.app.rules.PendingHistory
import com.wareply.app.rules.ReplyGuard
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
    private val guard = ReplyGuard()

    @Volatile private var session: ListenerSession? = null

    override fun onListenerConnected() {
        if (handler == null) {
            val worker = HandlerThread("WAReply notifications", android.os.Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
            thread = worker
            handler = Handler(worker.looper)
        }
        session = ListenerSession(System.currentTimeMillis())
        // Fix the moment chat ids came into use as early as possible, so later opt-outs are never copied by name.
        handler?.post { prefs.idsSince() }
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
                    val incoming = read(event.packageName, event.notification)
                    if (incoming != null) applyCommands(incoming, session, System.currentTimeMillis())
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

    /** Applies every fresh command in the bundle. Only a newly applied STOP on the latest message can get a final reply. */
    private fun applyCommands(incoming: Incoming, session: ListenerSession, now: Long, cancel: () -> Unit = {}): Boolean {
        val stop = prefs.optOutWord
        val resume = prefs.optInWord
        if (stop.isBlank() && resume.isBlank()) return false
        val chat = incoming.chat
        val commands = incoming.messages.mapNotNull { message ->
            if (!session.accepts(message.timestamp, now) || !message.incomingTo(incoming.userKey)) return@mapNotNull null
            val text = message.text?.takeIf(RuleEngine::acceptsIncomingText) ?: return@mapNotNull null
            val command = OptOut.command(stop, resume, text.toString()) ?: return@mapNotNull null
            ListenerSession.Command(message.timestamp, command, message === incoming.latest)
        }
        if (commands.isEmpty()) return false
        return session.recordCommands(chat.key, commands) { command ->
            if (this.session !== session) return@recordCommands false
            when (command) {
                OptCommand.RESUME -> {
                    prefs.optOuts.resume(chat.key)
                    false
                }

                OptCommand.STOP -> {
                    val added = prefs.optOuts.stop(chat.key, chat.title ?: chat.sender.orEmpty(), now)
                    cancel()
                    added
                }
            }
        }
    }

    private fun appLocale(): java.util.Locale {
        val locales = withAppLanguage().resources.configuration.locales
        return if (locales.isEmpty) java.util.Locale.getDefault() else locales.get(0)
    }

    private fun process(event: StatusBarNotification, worker: Handler, session: ListenerSession) {
        val notification = event.notification
        if (event.key.length > MAX_EVENT_KEY) return
        val incoming = read(event.packageName, notification) ?: return
        val chat = incoming.chat

        moveToStableKey(chat)
        val now = System.currentTimeMillis()
        val lastReply = applyCommands(incoming, session, now) {
            guard.cancelChat(chat.key)
            PendingReplies.cancelChat(this, chat.key)
        }
        val message = incoming.latest
        if (!message.incomingTo(incoming.userKey)) return
        if (!session.accepts(message.timestamp, now)) return
        if (message.timestamp <= (answered[event.key] ?: 0L)) return
        val text = message.text ?: return
        if (!RuleEngine.acceptsIncomingText(text)) return
        val body = text.toString()
        val (settings, revision) = store.snapshot()
        if (!settings.enabled) {
            record(event.key, message.timestamp, chat, Outcome.AUTOMATION_OFF)
            return
        }
        if (session.recordReceived(event.key, message.timestamp)) stats.recordReceived()
        if (NeverReply.matches(prefs.neverReply, body)) {
            return record(event.key, message.timestamp, chat, Outcome.FILTERED)
        }
        if (!lastReply && prefs.optOuts.contains(chat.key)) return record(event.key, message.timestamp, chat, Outcome.OPTED_OUT)

        val local = LocalDateTime.now()
        val phone = if (settings.rules.any { it.phone.isNotEmpty() }) DeviceState.read(this) else emptySet()
        val waiting = guard.hasWaiting(chat.key)
        val (rule, verdict) = RuleEngine.decide(settings.rules, chat, body, local, now, if (waiting) saved else history, phone, Random.Default)
        if (rule == null || (waiting && !rule.cancelPending)) {
            record(event.key, message.timestamp, chat, Outcome.NO_RULE, verdict = verdict)
            return
        }
        when (guard.check(chat.key, SystemClock.elapsedRealtime(), prefs.loopLimits, replace = rule.cancelPending)) {
            ReplyGuard.Result.COOLDOWN -> return record(event.key, message.timestamp, chat, Outcome.COOLDOWN)
            ReplyGuard.Result.RATE_LIMIT -> return record(event.key, message.timestamp, chat, Outcome.RATE_LIMIT)
            ReplyGuard.Result.OK -> Unit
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
        // Counts as answered while it waits, so a delayed rule cannot fire twice, and the chat is blocked from starting
        // a second reply. The pause and the per-minute budget start only when the reply is really sent.
        if (rule.cancelPending) PendingReplies.cancelChat(this, chat.key)
        val hold = history.hold(rule.id, chat.key, now, rule.once)
        val ticket = guard.begin(chat.key) { history.release(hold) }
        val release = { guard.dropped(ticket) }
        val chatLabel = ReplyLog.label(chat.title ?: chat.sender)
        val live = {
            !ticket.cancelled && session === this.session && fromChat(event.packageName) &&
                !NeverReply.matches(prefs.neverReply, body) && RuleEngine.inSchedule(rule, LocalDateTime.now()) &&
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
                val delay = RuleEngine.remainingDelay(plan.delaySeconds * 1000L, SystemClock.elapsedRealtime() - asked)
                PendingReplies.schedule(
                    this, worker, REPLY_CALLBACK, chat.key, chatLabel, texts.first(), delay,
                    onDrop = { release() },
                ) {
                    // Counted as answered only when the reply was really handed to WhatsApp.
                    val gaps = RuleEngine.gaps(rule, texts.size, Random.Default)
                    val reply = Reply(event.packageName, event.key, chat, chatLabel, rule)
                    var attempted = false
                    val deliverPart: (ReplyAction, String) -> Boolean = { target, partText ->
                        session.handOver {
                            store.deliverIfCurrent(revision) {
                                live() && run {
                                    attempted = true
                                    handOver(target, partText)
                                }
                            }
                        }
                    }
                    if (send(action, reply, texts, 0, worker, gaps, ticket, live, deliverPart)) {
                        history.commit(hold)
                        log.add(
                            LogEntry(
                                System.currentTimeMillis(), chatLabel, chat.group, Outcome.REPLIED, ReplyLog.label(ruleLabel(rule)),
                                fallback = answer.fallback, stale = answer.stale,
                            ),
                        )
                        logReply(body, texts, chat, rule)
                        announce(chat, rule)
                        if (rule.notify) RuleAlerts.show(this, ruleLabel(rule), chatLabel)
                    } else {
                        val shouldRecord = attempted && live()
                        release()
                        if (shouldRecord) record(event.key, message.timestamp, chat, Outcome.NO_REPLY_BUTTON, rule = rule)
                    }
                }
            }
        }
        // Return to the listener worker before scheduling, so late results see the current session.
        val deliver: (Answer) -> Unit = { answer -> worker.post { later(answer) } }
        // The rule's own replies: as planned, or standing in for an online answer that did not come.
        val written = Answer(plan.texts, fallback = false)
        val failed = Answer(plan.texts, fallback = true)
        val webUrl = rule.webUrl
        if (WebReply.validUrl(webUrl)) {
            val payload = WebReply.payload(body, chat.sender, chat.title, chat.number, now, ruleLabel(rule))
            val headers = WebReply.headers(rule.webHeaders).orEmpty()
            network.run(failed, {
                WebClient.fetch(webUrl, payload, headers, live).let { Answer(WebReply.choose(it, plan.texts), fallback = it.isEmpty()) }
            }, deliver)
            return
        }
        val dialogflow = if (rule.dialogflow) prefs.dialogflowConfig() else null
        if (dialogflow != null) {
            network.run(failed, {
                DialogflowClient.ask(dialogflow, chat.key, body) { live() && dialogflow.matches(prefs.dialogflowConfig()) }
                    ?.let { Answer(listOf(it)) } ?: failed
            }, deliver)
            return
        }
        val ai = if (rule.aiPrompt.isNotBlank()) prefs.aiConfig() else null
        if (ai != null && AiReply.ready(ai.key, ai.endpoint, ai.model, rule.aiPrompt)) {
            val request = AiReply.requestBody(ai.model, rule.aiPrompt, body, ai.endpoint)
            network.run(failed, {
                WebClient.ask(ai.endpoint, ai.key, request) { live() && prefs.aiConfig() == ai }
                    ?.let { Answer(listOf(it)) } ?: failed
            }, deliver)
        } else if (SheetReply.validUrl(rule.sheetUrl)) {
            val sheetUrl = rule.sheetUrl.trim()
            network.run(failed, {
                if (!live()) return@run written
                // No rows means the sheet could not be read. A sheet without a matching row is a normal "no answer".
                val rows = sheetRows(sheetUrl)
                if (rows.isEmpty()) return@run failed
                // A sheet that could not be read answers from its older rows, and the log says so.
                val stale = sheets.failing(sheetUrl)
                SheetReply.find(rows, body)
                    ?.let { Answer(listOf(RuleEngine.fill(it, chat, body, LocalDateTime.now(), locale)), stale = stale) }
                    ?: Answer(plan.texts, stale = stale)
            }, deliver)
        } else {
            later(written)
        }
    }

    /**
     * The texts to send; whether they are the rule's own replies standing in for an online answer that
     * failed; and whether a sheet answered from its older rows because it could not be read.
     */
    private class Answer(val texts: List<String>, val fallback: Boolean = false, val stale: Boolean = false)

    private val movedChats = LinkedHashMap<String, Long>()

    /**
     * A chat that has a stable id takes over what was saved under its old name-based key, once per chat. History (pauses,
     * first-message marks) moves; opt-outs are copied, because two chats with one name share the old key and both must stay
     * opted out. The user can remove the wrong one in the Opted-out chats screen. After that a rename no longer resets anything.
     */
    private fun moveToStableKey(chat: Conversation) {
        if (chat.id == null || chat.key in movedChats) return
        if (BuildConfig.DEBUG) Log.i(TAG, "Chat id shape: ${ChatIdShape.of(chat.id)}")
        remember(movedChats, chat.key, 1L)
        saved.moveChat(chat.legacyKey, chat.key)
        val since = prefs.idsSince()
        if (prefs.optOuts.contains(chat.legacyKey)) {
            prefs.updateOptedOut { ChatIdMigration.copyOptOut(it, chat, since, System.currentTimeMillis()) }
        }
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

    private class Incoming(
        val latest: NotificationCompat.MessagingStyle.Message,
        val messages: List<NotificationCompat.MessagingStyle.Message>,
        val userKey: String?,
        val chat: Conversation,
    )

    private fun NotificationCompat.MessagingStyle.Message.incomingTo(userKey: String?): Boolean {
        val sender = person
        return OwnMessage.isIncoming(sender != null, sender?.key, userKey)
    }

    private fun read(packageName: String, notification: Notification): Incoming? {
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
                val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification) ?: return null
                val latest = style.messages.lastOrNull() ?: return null
                val sender = style.messages.lastOrNull { it.incomingTo(style.user.key) }?.person
                val name = sender?.name
                val user = style.user.name
                val title = style.conversationTitle
                if (sender == null || name.exceedsNameLimit() || user.exceedsNameLimit() || (group && title.exceedsNameLimit())) {
                    null
                } else {
                    val number = sender.uri?.takeIf { it.length <= Rule.MAX_NAME_ENTRY }?.let(Uri::parse)?.takeIf { it.scheme == "tel" }
                        ?.schemeSpecificPart?.let(RuleEngine::phoneNumber)
                    val id = (NotificationCompat.getShortcutId(notification) ?: NotificationCompat.getLocusId(notification)?.id)
                        ?.takeIf { it.isNotBlank() && it.length <= Conversation.MAX_ID }
                    val chat = Conversation(
                        group, if (group) title?.toString() else null, name?.toString(), number, ChatPackages.kind(packageName)?.name, id,
                        source = packageName,
                    )
                    Incoming(latest, style.messages, style.user.key, chat)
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

    /** Sends a copy of the reply to the user's own log address, when one is set. Never delays the reply. */
    private fun logReply(body: String, texts: List<String>, chat: Conversation, rule: Rule) {
        val url = prefs.logUrl
        if (!WebReply.validUrl(url)) return
        val payload = WebReply.logPayload(
            body, texts.joinToString("\n"), chat.sender, chat.title, chat.number, ruleLabel(rule), System.currentTimeMillis(),
        )
        // Its own queue: a slow log address must never hold up the servers that write replies.
        logNetwork.run(Unit, { WebClient.post(url, payload) }, {})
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

    /**
     * The log holds only replies that were sent. A message that got none leaves no entry; only a missing Reply button is noted
     * (its time, once per message), so the Doesn't work? check can still tell the user.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun record(key: String, timestamp: Long, chat: Conversation, outcome: Outcome, rule: Rule? = null, verdict: Verdict? = null) {
        if (outcome != Outcome.NO_REPLY_BUTTON) return
        if (timestamp <= (logged[key] ?: 0L)) return
        remember(logged, key, timestamp)
        log.noteNoReplyButton(System.currentTimeMillis())
    }

    /** Hands one reply to WhatsApp and schedules the rest. False when it could not be handed over. */
    private fun send(
        action: ReplyAction,
        reply: Reply,
        texts: List<String>,
        index: Int,
        worker: Handler,
        gaps: List<Long>,
        ticket: ReplyGuard.Ticket,
        live: () -> Boolean,
        deliverPart: (ReplyAction, String) -> Boolean,
    ): Boolean {
        val used = MultiPartReply<ReplyAction>({ current, part -> deliverPart(current, texts[part]) }, { freshAction(reply) }, live).send(action, index)
        if (used == null) {
            if (index > 0) {
                guard.dropped(ticket)
                val rule = ReplyLog.label(ruleLabel(reply.rule))
                val entry = LogEntry(System.currentTimeMillis(), reply.label, reply.chat.group, Outcome.PARTIAL_REPLY, rule, null, index, texts.size)
                log.add(entry)
            }
            return false
        }
        // One answer counts once, however many messages it sends.
        if (index == 0) stats.recordReplied(reply.rule.id)
        val hasMore = if (index + 1 < texts.size) {
            val gap = gaps.getOrElse(index) { RuleEngine.BETWEEN_REPLIES_MS }
            StayAwake.forAtLeast(this, gap)
            worker.postDelayed({
                send(used, reply, texts, index + 1, worker, gaps, ticket, live, deliverPart)
            }, REPLY_CALLBACK, gap)
        } else {
            false
        }
        if (index == 0) {
            guard.sent(ticket, SystemClock.elapsedRealtime(), hasMore)
        } else if (!hasMore) {
            guard.dropped(ticket)
        }
        return true
    }

    /** Sends one text through the reply action. False when the chat app withdrew the action. */
    private fun handOver(action: ReplyAction, text: String): Boolean {
        try {
            val intent = Intent()
            val results = Bundle().apply { putCharSequence(action.input.resultKey, text) }
            RemoteInput.addResultsToIntent(arrayOf(action.input), intent, results)
            RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
            action.target.send(this, 0, intent)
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

    /** The reply action of the chat's current notification, for when the one used so far was replaced. Null if there is none. */
    private fun freshAction(reply: Reply): ReplyAction? = try {
        val source = activeNotifications.orEmpty().singleOrNull {
            it.packageName == reply.packageName && it.key == reply.eventKey &&
                read(it.packageName, it.notification)?.let { incoming ->
                    incoming.latest.incomingTo(incoming.userKey) && sameReplyRecipient(reply.chat, incoming.chat)
                } == true
        }
        source?.let { replyAction(it.packageName, it.notification) }
    } catch (_: SecurityException) {
        null
    } catch (_: RuntimeException) {
        null
    }

    /** What the later parts of a reply need to find the chat again and to log. */
    private class Reply(val packageName: String, val eventKey: String, val chat: Conversation, val label: String, val rule: Rule)

    private class ReplyAction(val target: PendingIntent, val input: RemoteInput)

    private fun hasAccess(session: ListenerSession): Boolean =
        session === this.session && accessGranted(this) && session === this.session

    companion object {
        private val connectionState = MutableStateFlow(false)
        val connection = connectionState.asStateFlow()

        fun accessGranted(context: Context): Boolean =
            context.getSystemService(NotificationManager::class.java)
                ?.isNotificationListenerAccessGranted(ComponentName(context, ReplyListener::class.java)) == true

        fun requestConnection(context: Context) {
            if (connection.value || !accessGranted(context)) return
            try {
                requestRebind(ComponentName(context, ReplyListener::class.java))
            } catch (error: RuntimeException) {
                Log.w(TAG, "Listener rebind failed: ${error.javaClass.simpleName}")
            }
        }

        /**
         * Some phones keep notification access granted after an update or a force stop but never
         * reconnect the listener, so no reply is ever sent. Turning the component off and on makes
         * Android bind it again. Reserve the component reset for a deliberate retry in the UI.
         */
        fun reconnect(context: Context) {
            if (connection.value || !accessGranted(context)) return
            val component = ComponentName(context, ReplyListener::class.java)
            val packages = context.packageManager
            try {
                try {
                    packages.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
                } finally {
                    packages.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
                }
                requestConnection(context)
            } catch (error: RuntimeException) {
                Log.w(TAG, "Listener reconnect failed: ${error.javaClass.simpleName}")
            }
        }

        /** Marks a notification posted by the debug fake chat. */
        const val FAKE_CHAT_EXTRA = "com.wareply.app.FAKE_CHAT"
        private const val TAG = "WAReply"
        private const val MAX_REMEMBERED = 256
        private const val MAX_PENDING_NOTIFICATIONS = 8
        private const val MAX_NOTIFICATION_MESSAGES = 25
        private const val MAX_EVENT_KEY = 512
        private val REPLY_CALLBACK = Any()

        /** One worker with a short queue for the reply log; when it is full a log copy is skipped, never a reply. */
        private val logNetwork = SafeWorker(SafeWorker.pool("WAReply log", threads = 1, queue = 8))

        private fun CharSequence?.exceedsNameLimit(): Boolean = this != null && length > Rule.MAX_NAME_ENTRY

        private fun remember(map: LinkedHashMap<String, Long>, key: String, value: Long) {
            map[key] = value
            if (map.size > MAX_REMEMBERED) map.keys.firstOrNull()?.let(map::remove)
        }
    }
}
