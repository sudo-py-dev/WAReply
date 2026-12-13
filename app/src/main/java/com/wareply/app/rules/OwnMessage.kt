// Tells the owner's own messages from a contact's, so a contact who shares the owner's name still gets replies.
package com.wareply.app.rules

object OwnMessage {
    /** An absent sender is Android's other representation of the owner. */
    fun isIncoming(hasSender: Boolean, senderKey: String?, userKey: String?): Boolean =
        hasSender && !isOwn(senderKey, userKey)

    /**
     * True when the sender is the owner. Names are never compared: two people can have the same name. A message from the
     * owner has no sender at all, which the caller already skips; some apps instead send the owner as a person, which
     * is told apart by its key, and only when both keys exist and match.
     */
    fun isOwn(senderKey: String?, userKey: String?): Boolean =
        !senderKey.isNullOrEmpty() && senderKey == userKey
}
