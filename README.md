# WAReply

WAReply sends automatic replies to WhatsApp and WhatsApp Business messages. It reads
incoming notifications and answers with their reply button. Everything stays on the phone.

1. Tap **New rule**.
2. Choose when it answers: any message, messages with keywords, or the first message
   from a chat. Try a sample message to see whether it matches.
3. Write one or more replies. Insert the sender's name, the time or the date if you like.
4. Optionally limit who gets the reply, when the rule is active, how long to wait before
   replying, and how long to stay quiet in a chat after replying.
5. Allow notification access, then turn on automatic replies with the switch at the top.

Rules are checked from top to bottom, and the first one that matches answers. Use a rule's
menu to move it up or down. You can save up to 50 rules with up to 5 replies each.

Keywords match regardless of capitals, accents and extra spaces. Expert patterns use RE2,
which runs in linear time. Saved contacts are senders WhatsApp shows by name. Unknown
numbers are senders it shows only by phone number. Group lists match the exact group name.

WAReply requires Android 9 or later. WhatsApp must show the message text and a reply
button in the notification. To avoid reply loops, WAReply answers a chat at most once
every 10 seconds and sends at most 20 replies a minute. Delayed replies are lost if
Android stops the app before they are sent.
