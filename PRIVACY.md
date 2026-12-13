# WAReply privacy policy

**In short.** WAReply processes messages on your phone by default. It has no WAReply account,
ads or tracking. Optional online integrations use destinations you configure.

**What WAReply reads.** With notification access, WAReply reads new WhatsApp and WhatsApp
Business notifications: the sender's name or number, the group name and the message text.
It uses them only to choose a rule and answer through the notification's reply button.
Other apps' notifications are ignored. When you choose a contact for a rule, Android's
contact picker shares only that one contact; WAReply has no contacts permission.

**What is saved.** Your rules and settings are saved in WAReply's private storage. To pause
chats and greet new ones, it keeps a history made only of hashes and times, never
names or messages: pauses for up to a week, and which chats were already greeted or answered once for up to
the 10,000 most recently active chats. Statistics are counts only. The reply log keeps up to 100 recent replies that were sent, as a time,
the sender or group name and the rule, never the message text, plus the time of the last message that came without a Reply button, and you can clear it in
Settings. Chats that opted out with your stop word are kept on the phone as a list of chat keys, a date and a short label.
A chat key is the chat's name or number, or the id WhatsApp gives the chat, which for most chats contains the
phone number; Settings shows the list and lets you remove one or clear it. Backup files contain rules only,
so the opt-out list is never in them. Nothing is included in Android backups.

WAReply keeps its latest crash report in private storage. It includes app and Android
version information, exception types and code locations. Exception messages and
notification contents are excluded. In Settings → About → Crash reports, you can
review, copy or delete the report. Posting it to GitHub is your choice.

**Internet.** WAReply uses the internet only for the optional connections below, and only after
you set one up. The GitHub build also checks GitHub for new versions; you can turn that check off
in Settings. The F-Droid and Google Play builds leave updates to their store. The optional
connections, in every build:

- **Web replies.** WAReply sends the incoming message, available sender and group details,
  rule label, and timestamp to the address you enter, with any headers you configure.
- **AI replies.** WAReply sends the incoming message and the rule's AI instructions to the
  AI endpoint you choose. It stores the API key in private app storage and sends it to that
  endpoint for authentication.
- **Create a rule with AI.** WAReply sends your description, the follow-up questions and answers
  from that draft, and the reply style and language you pick to the AI endpoint you selected.
  It uses your API key for authentication. WAReply does not pull in chats, contacts, messages
  or existing rules for this request.
- **Speaking a description.** On the same page you can speak the description instead of typing
  it. WAReply asks for the microphone the first time and listens only while the microphone
  button is on. The audio goes to your phone's speech recognizer, never to WAReply or the AI
  provider, and is not stored; only the text it hears lands in the description field. The F-Droid
  build uses only your phone's on-device recognizer, so the audio never leaves the phone. The
  GitHub and Google Play builds use your phone's default speech service, usually Google's, which
  may send the audio to its provider to turn it into text.
- **Google Sheets.** WAReply downloads the sheet from the link you enter and looks up the answer
  on your phone.
- **Reply log webhook.** WAReply posts the incoming message, planned reply text, available sender
  and group details, rule label, and timestamp to the log address you enter.

**Background status.** The optional silent status notification contains no names or message text. It lets Android give WAReply higher priority while automatic replies are on. Blocking the status notification does not revoke notification access.

**Your control.** Turn off notification access in Android settings at any time. Back up
your rules to a file you choose. Uninstalling WAReply deletes everything it saved.

Debug builds write one log line per chat with the kind of id the chat app gave it (a phone id, a hidden-number id, a group id or other), never the id. A chat the app first names with a phone id and later with a hidden-number id has two keys, so it can be migrated twice and its pauses may start over once.
