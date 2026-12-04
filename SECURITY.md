# Security

WAReply uses Android notification access and the reply action supplied by WhatsApp.
It filters for the WhatsApp package before reading notification text and checks that
the action belongs to WhatsApp before sending. Automatic replies start disabled.
Only user-authored rules, their targets and replies, and the enable setting are saved in private storage. Android
backup is disabled. Every flavor has the internet permission, used only for the online
replies and reply log address the user sets up; nothing goes online by default. Only the
`github` flavor also checks GitHub releases over HTTPS and installs updates: hosts are
allow-listed, responses are size-limited, the APK must match the release's SHA-256 file, its
package and version, and it is handed only to the system installer, which also enforces the
signing key. The `fdroid` and `play` flavors have no updater and no install permission. The most recent answered
timestamps are held in memory for duplicate suppression.

RE2/J bounds regex running time against backtracking blowups. Pattern, sample, and reply
lengths are capped. Contacts are chosen with the system picker, which grants access to the
chosen contact only; WAReply has no contacts permission. Debug builds add a fake chat
receiver that release builds do not contain. Contact the project maintainer privately to report a security issue.
