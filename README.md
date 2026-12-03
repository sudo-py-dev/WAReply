# WAReply

WAReply is an Android app for replying to incoming WhatsApp notifications using a regex rule.

1. Enter a pattern and reply, then save the rule.
2. Try the pattern on a sample message. For example, `(?i)\bhours\b` matches “What are your HOURS?”
3. Grant notification access, then turn on automatic replies.

The alpha supports one saved rule and requires Android 9 or later. It checks new
individual WhatsApp notifications that include message text and a direct reply action.
It skips group notifications and allows at most one automatic reply every 30 seconds.
