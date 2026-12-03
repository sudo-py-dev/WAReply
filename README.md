# WAReply

WAReply is an Android app for sending automatic replies through WhatsApp notifications.

1. Create a rule for any direct chat, a specific international phone number, or a named group.
2. Try the pattern on a sample message. For example, `(?i)\bhours\b` matches “What are your HOURS?”
3. Grant notification access, then turn on automatic replies.

Save up to 50 rules. For direct chats, a matching number rule takes priority over a
general direct-chat rule. When several rules of the same type match, the earliest
saved rule wins. Rules from the original single-rule version carry over as direct-chat rules.

WAReply requires Android 9 or later. WhatsApp must expose message text and a reply
action in the notification. Number rules require a phone number in the sender metadata.
Group rules require an exact notification group title, so groups with the same title
share the rule. WAReply sends at most one automatic reply every 30 seconds.
