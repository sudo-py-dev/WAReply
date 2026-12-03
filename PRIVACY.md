# WAReply privacy policy

**In short.** WAReply works only on your phone. It has no account, no server, no ads and no
tracking. Nobody, including the developer, sees your messages, contacts or rules.

**What WAReply reads.** With notification access, WAReply reads new WhatsApp and WhatsApp
Business notifications: the sender's name or number, the group name and the message text.
It uses them only to choose a rule and answer through the notification's reply button.
Other apps' notifications are ignored. When you choose a contact for a rule, Android's
contact picker shares only that one contact; WAReply has no contacts permission.

**What is saved.** Your rules and settings are saved in WAReply's private storage. To pause
chats and greet new ones, it keeps a short history made only of hashes and times, never
names or messages. Statistics are counts only. The reply log keeps up to 100 recent messages as a time,
the sender or group name and what happened, never the message text, and you can clear it in
Settings. Nothing is included in Android backups.

WAReply keeps its latest crash report in private storage. It includes app and Android
version information, exception types and code locations. Exception messages and
notification contents are excluded. In Settings → About → Crash reports, you can
review, copy or delete the report. Posting it to GitHub is your choice.

**Internet.** The GitHub build connects to github.com only to check for and download
WAReply updates, and you can turn off the automatic check in Settings. The F-Droid and
Google Play builds have no internet access at all. Your messages, contacts and rules are
never sent anywhere, with one exception you control: if you give a rule a web reply
address, the GitHub build sends that rule's incoming message text and sender name to that
address, and nowhere else. If you give a rule a Google Sheet link, it downloads that sheet
from Google; nothing about your messages is sent. If you add your own AI key and give a rule AI
instructions, the GitHub build sends that rule's incoming message text to the AI address
you chose. The key stays in WAReply's private storage on your phone.

**Your control.** Turn off notification access in Android settings at any time. Back up
your rules to a file you choose. Uninstalling WAReply deletes everything it saved.
