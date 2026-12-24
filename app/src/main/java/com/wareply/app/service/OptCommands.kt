// Applies the stop and resume words people send, before any rule looks at the message.
package com.wareply.app.service

import com.wareply.app.rules.OptCommand
import com.wareply.app.rules.OptOut
import com.wareply.app.rules.TextMatcher
import com.wareply.app.service.ChatNotifications.Incoming
import com.wareply.app.service.ChatNotifications.incomingTo

/** [isCurrent] says whether a session is still the listener's own, so an old connection changes nothing. */
internal class OptCommands(private val prefs: ReplyPrefs, private val isCurrent: (ListenerSession) -> Boolean) {
    /** Applies every fresh command in the bundle. Only a newly applied STOP on the latest message can get a final reply. */
    fun apply(incoming: Incoming, session: ListenerSession, now: Long, cancel: () -> Unit = {}): Boolean {
        val stop = prefs.optOutWord
        val resume = prefs.optInWord
        if (stop.isBlank() && resume.isBlank()) return false
        val chat = incoming.chat
        val commands = incoming.messages.mapNotNull { message ->
            if (!session.accepts(message.timestamp, now) || !message.incomingTo(incoming.userKey)) return@mapNotNull null
            val text = message.text?.takeIf(TextMatcher::acceptsIncomingText) ?: return@mapNotNull null
            val command = OptOut.command(stop, resume, text.toString()) ?: return@mapNotNull null
            ListenerSession.Command(message.timestamp, command, message === incoming.latest)
        }
        if (commands.isEmpty()) return false
        return session.recordCommands(chat.key, commands) { command ->
            if (!isCurrent(session)) return@recordCommands false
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
}
