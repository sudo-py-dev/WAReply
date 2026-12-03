# Security

WAReply uses Android notification access and the reply action supplied by WhatsApp.
It filters for the WhatsApp package before reading notification text and checks that
the action belongs to WhatsApp before sending. Automatic replies start disabled.
Only user-authored rules, their targets and replies, and the enable setting are saved in private storage. Android
backup is disabled and WAReply has no internet permission. The most recent answered
timestamps are held in memory for duplicate suppression.

RE2/J bounds regex running time against backtracking blowups. Pattern, sample, and reply
lengths are capped. Contact the project maintainer privately to report a security issue.
