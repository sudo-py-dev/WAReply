// Sends the messages of one reply, one after the other, and counts what was sent.
package com.wareply.app.service

import android.content.Context
import android.os.Handler
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.MultiPartReply
import com.wareply.app.rules.Outcome
import com.wareply.app.rules.ReplyBuilder
import com.wareply.app.rules.ReplyGuard
import com.wareply.app.rules.ReplyLog
import com.wareply.app.rules.ReplyLogStore
import com.wareply.app.rules.Rule
import com.wareply.app.service.ChatNotifications.ReplyAction
import com.wareply.app.service.ChatNotifications.incomingTo
import com.wareply.app.stats.StatsStore

/** What the later parts of a reply need to find the chat again and to log. */
internal class Reply(val packageName: String, val eventKey: String, val chat: Conversation, val label: String, val rule: Rule)

/** [shown] gives the notifications on the phone right now. */
internal class ReplySender(
    private val context: Context,
    private val guard: ReplyGuard,
    private val stats: StatsStore,
    private val log: ReplyLogStore,
    private val shown: () -> Array<StatusBarNotification>?,
) {
    /** Hands one reply to WhatsApp and schedules the rest. False when it could not be handed over. */
    fun send(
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
            val gap = gaps.getOrElse(index) { ReplyBuilder.BETWEEN_REPLIES_MS }
            StayAwake.forAtLeast(context, gap)
            worker.postDelayed({
                send(used, reply, texts, index + 1, worker, gaps, ticket, live, deliverPart)
            }, CALLBACK, gap)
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

    /** The reply action of the chat's current notification, for when the one used so far was replaced. Null if there is none. */
    private fun freshAction(reply: Reply): ReplyAction? = try {
        val source = shown().orEmpty().singleOrNull {
            it.packageName == reply.packageName && it.key == reply.eventKey &&
                ChatNotifications.read(context.packageName, it.packageName, it.notification)?.let { incoming ->
                    incoming.latest.incomingTo(incoming.userKey) && sameReplyRecipient(reply.chat, incoming.chat)
                } == true
        }
        source?.let { ChatNotifications.replyAction(it.packageName, it.notification) }
    } catch (_: SecurityException) {
        null
    } catch (_: RuntimeException) {
        null
    }

    companion object {
        /** Marks every waiting message, so losing the connection can remove them all. */
        val CALLBACK = Any()
    }
}
