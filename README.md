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

Follow-up rules build menus and conversations. A follow-up answers only right after its
parent rule replied in the same chat, within its time limit (10 minutes by default), and
it comes before your other rules. For a menu, list numbered options in a rule's reply,
then open **Follow-up rules** and add one follow-up per number. Follow-ups can have their
own follow-ups, up to four levels deep. Deleting a rule deletes its follow-ups too.

Use the menu at the top to back up your rules to a file you choose, or to restore them.
When restoring, you can replace your rules or add the backup after them. **Statistics**
shows messages and replies for today and the last 7 days, and which rules answer most.
It keeps counts only, never messages, names or numbers.

Keywords match regardless of capitals, accents and extra spaces. Expert patterns use RE2,
which runs in linear time. Saved contacts are senders WhatsApp shows by name. Unknown
numbers are senders it shows only by phone number. Group lists match the exact group name.

WAReply requires Android 9 or later. WhatsApp must show the message text and a reply
button in the notification. To avoid reply loops, WAReply answers a chat at most once
every 5 seconds and sends at most 20 replies a minute. Delayed replies are lost if
Android stops the app before they are sent.

Open **Settings** from the menu at the top to check notification access and battery
setup, read the privacy policy and open-source licenses, and see the version you run.

WAReply comes in three builds. The **GitHub** build is the only one with internet access:
it checks GitHub for a newer version once a day (you can turn this off) and installs it
after checking the file's SHA-256 checksum. The **F-Droid** and **Google Play** builds have
no internet access at all and leave updates to their store. No build ever sends your
messages, contacts or rules anywhere. See [PRIVACY.md](PRIVACY.md).

License: [MIT](LICENSE).
