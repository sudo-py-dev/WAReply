# Changelog

All notable changes to WAReply. Versions follow [SemVer](https://semver.org).

## Unreleased

## 0.1.4-beta.2

### Changed

- Battery Setup uses the same card style as the rest of the app.
- The app's code was reorganized. Rules, opt-outs, settings and replies are meant to work exactly as before; please report anything that does not.

## 0.1.4-beta.1

### Changed

- When an AI rule draft needs more detail, it can ask a short follow-up question in the chat before showing the rules for review.
- Opt-outs use the per-chat entries. Upgrading from an older test build skips importing its single-list opt-outs or copying name-based opt-outs to chat IDs.
- AI drafts retry shortened answers when the provider runs out of room, accept trailing commas without changing reply text, and retry a server error once. Drafts with detected invented contact details, clock times or currency amounts are held back if the correction fails.

### Fixed

- AI-generated menus keep working when a follow-up ID differs only in capitalization or surrounding spaces and has one possible target. Duplicate choices, ambiguous links and unreachable submenus are sent back for correction.

- Pending replies honor STOP during notification bursts and respect changes to reply rules and the automation switch. An older RESUME cannot undo a newer STOP, and adding opted-out chats preserves existing opt-outs. Cancel and reconnect no longer interfere with newer replies, and later parts only retry when the chat can be identified reliably.
- Updating an existing chat notification no longer counts the same received message again.
- Replacing Dialogflow credentials clears tokens from the previous key, including tokens from requests still in progress.
- Follow-up and pause timers start when a reply is sent. Rules set to replace waiting replies can now cancel the older reply.
- Rule saves preserve web credentials if encrypted storage is unavailable. The automation switch updates on screen when another app changes it.
- Online replies time out while connecting, uploading, or waiting for a server response.

## 0.1.4-alpha.3

### Changed
- AI settings show a checkmark and "Saved" after an edit is saved automatically, separate from the connection test.
- The AI model list moved into the model field itself: its arrow opens the models your key can use, typing narrows the list, and the last item enters a model name manually. The list is remembered for an hour and shows at once while a fresh one downloads; a failed lookup keeps the older list.
- Google Sheets setup is clearer. The link field says when the link is missing or is not a Google Sheets publish or export link, and such a link can no longer be saved. A Test button reads the sheet and says whether it can be reached and holds keyword and reply rows (columns A and B). Picking Google Sheets makes the rule answer any message, so the sheet's keywords do the matching. A refresh that cannot read the sheet, or finds no keyword rows in it, keeps the last good version; the reply log marks those replies, the Doesn't work? check reports the sheet, and when there is no good version yet the rule's written replies are sent and marked as a fallback.

## 0.1.4-alpha.2

- Turn follow-up choices on individually, including in menus you've already generated. Nothing turns on automatically.
- New AI-generated menus match numbered choices by the number alone. If the menu is invalid, WAReply asks for one correction. If it still isn't valid, nothing is saved.

## 0.1.4-alpha.1

### Added
- Create a rule with AI: the small button above the add-rule button, or "Describe it in your own words" among the rule starters, opens a page laid out like a chat: type what the replies should do in the message box at the bottom, with the reply style and language just above it; each opens a list from the bottom of the screen, and each style shows a sample reply. Your own AI provider (set up in Settings > AI) drafts the rules, complex ones and follow-up menus included. In a menu, every option it offers has its own follow-up, submenus lead back to the main menu, the menu opens on a greeting instead of on every message, and anything your description leaves out, such as opening hours, shows as a [placeholder] to fill in. If the AI makes up a link, email address or phone number your description doesn't give, or offers a menu option with nothing behind it, it is asked to fix that once before you see the rules. Names and replies are written in the language of your description, or in a reply language you pick, in the style you choose: professional, day-to-day, warm or short. The AI picks how each rule recognizes a message: exact menu choices, keywords with typos, synonyms and both languages, or patterns that catch order numbers and dates and repeat them in the reply. Start from an idea such as an away message or a menu, write your own, or tap the microphone and say it; it stops listening by itself a few seconds after you stop talking. Speech is turned into text by your phone: on the device only in the F-Droid build (Android 12 and later), and by the phone's speech service, usually Google's, in the GitHub and Play builds. The rules open on a page of their own, each shown as the chat it would produce (what the person sends and every reply), with who it answers and when. Add them there, or go back and change the description; nothing is saved before that. If the AI's answer is unusable it gets one more try, then the page says what went wrong. Generated rules start turned off and never carry online settings. Without an AI key, the page walks you through setting one up.
- GitHub updates can download automatically while WAReply is open, if you turn on the new setting. The update dialog can also download and open the Android installer in one tap, shows what's new in the update and how far the download has got. Android still asks before installing.

### Changed
- Rules on Home no longer show a drag handle. To change their order, touch and hold a rule and choose Move up or Move down; TalkBack offers both on the rule row.
- Setting up a rule is cleaner. Next and Save stay in a bar at the bottom of every step, the first question no longer shows a step count, and every way to start a rule has a short description. The reply is typed in a rounded message box, the days of the week fit on one row, the times look like buttons, and the last step shows the reply as a chat bubble.
- In the rule editor, every option has the same icon colour and its value stays on one line, and titles are no longer greyed out.
- The app is about 0.5 MB (10%) smaller. It no longer carries built-in Android texts, such as screen reader labels, in languages WAReply doesn't offer; on a phone set to another language these now show in English, like the rest of the app.

### Changed
- In-app messages such as Saved and Undo now go away after 5 seconds, and you can swipe them away.

## 0.1.3

### Added
- A silent background status notification helps Android keep automatic replies running. Use the yellow-orange prompt on Home or Settings > Phone setup to allow WAReply to send it. The existing notification access and battery settings still matter.

### Fixed
- Home no longer flashes a red access warning while the notification listener is starting. Automation stays off if you turned it off, and Home distinguishes a disconnected listener from revoked notification access.

### Changed
- Home: the Today card is gone, the reply log button in the top bar replaces it.
- Home: a reply log button in the top bar opens the log in one tap.
- The bottom tabs show a filled icon for the current tab and an outlined icon for the others, with a short fade and pop when you switch. The animation follows the system animation setting (off when animations are off).
- The rule editor and its pages (Who, When, Delay, Pause, Follow-up rules, More options) draw each card as a solid, rounded block that stands out from the page, and the Only if rows form one rounded list with thin dividers between rows. The rest of the app keeps its flat look.
- The rule editor fits more on one screen: the numbered step cards use less padding and spacing, so the "Only if" rows start higher. Nothing changes in what the editor does.
- The Who page is shorter: the summary line on top is gone (the Who row in the editor already shows it) and the sender choices (Everyone, Saved contacts, Unknown numbers) lose their second line.
- More options has one card less: the priority notification switch now sits with the chance switch, under one heading ("Replying and alerts"). Same switches and behavior.
- Short choices take less room: the phone states on the When page (locked, charging, silent, do not disturb, car mode) and the delay presets are chips that wrap, instead of one row each. Same options and behavior.

## 0.1.3-alpha.2

### Changed
- The first screen after install is quieter: the large app icon and the extra title and sentence are gone, so the only heading is "Add your first rule". The notification access banner drops its second sentence and keeps the Allow access button. The last row of the starter list now reads "Create your own rule".
- The reply log reads like a conversation: each reply is a pair of bubbles, the message that arrived (chat name and time) and the reply (rule and time, with double ticks), with a date pill between days. The log still keeps no message text.
- The reply log shows and stores only replies that were sent (a reply cut short counts). Messages that got no reply are no longer logged, and older entries of that kind are dropped the first time the log is opened. The Doesn't work? check still warns about a missing Reply button: it keeps only the time of the last one, with no chat or text. Because of this, the Why? button and the red marks for skipped messages are rarely seen now; use the check page to test a message against your rules.

### Fixed
- In the rule editor, the warning above the conditions (chat list set while the sender is not Everyone, or a rule turned off by an update) no longer draws on top of the "Who gets replies" row. It now sits in its own space above the rows, at any font size and in right-to-left languages.

## 0.1.3-alpha.1

### Added
- Home has a status card: it says whether replies are working, shows the last logged message, and holds the automation switch (no longer in the top bar). When notification access is lost the card turns red and a tap reconnects the service or opens the access page. With automation on but every rule off, it says so instead of "on".
- Home has a Today card with the replies sent today and the last three log entries. Messages with no Reply button, a pause or the rate limit are marked in red. Tap it to open the reply log.
- Every rule on Home shows a chip for its trigger (every message, first message, a keyword, a pattern) and small marks for a schedule, chat limits, a delay, an online reply or silent mode. The round icon follows the trigger.
- Rules on Home show their position number and a drag handle to reorder them (touch and hold the handle, then drag). Move up and move down stay in the long-press menu and are offered to TalkBack on the handle. Both are hidden while searching.
- Settings > Reply safeguards > Opted-out chats: see the chats that opted out with your stop word and when, let one back in, or clear the list after a confirmation. Backup files still hold rules only, so the list is not in them (see PRIVACY.md).
- Reply log rows for messages that got no reply have a "Why?" button that opens the check page. The row keeps showing the stored reason, since the log never keeps message text.
- The Who page starts with a summary line of what is set, in the same words as the rule editor's Who row.
- A contact picked for a chat list is kept as its name and number together, and keeps its number even when it was saved the local way (such as 050-123-4567). It matches a chat shown by either one, including a renamed contact whose WhatsApp chat id carries the number ("@lid" and group ids are not used for this). Entries saved earlier keep working.
- Settings > Appearance > Doodle background: the pattern is now a choice, off by default, and drawn only on Home.

### Changed
- The accent color is blue instead of WhatsApp green, in the light and dark themes. The "WA" in the title keeps the brand green.
- Home: the setup checklist is gone; the status card and, on a new install, the access banner take its place. Search and the on/off filter appear once there are six or more rules.
- Condition pages save as you go and have only the back arrow.
- In a chat list the contacts button is an icon at the end of the name field, and "Skip these chats" stays behind "+ Add an exception" until it has names. Hints with a longer explanation end in a "More" link instead of a separate info icon.
- When "Reply only to these chats" has names, the list alone decides who gets replies and the sender setting is greyed out with a note (before, both applied). Rules that used both are turned off once on update and marked "Turned off by an update" on Home and in the editor, so none silently starts answering people it skipped before; the mark goes when the rule's Who page is opened. Rules for groups only are not affected.
- Backup files are version 2. Restoring a version 1 file applies the same review to its rules. Older WAReply versions cannot read version 2 files.

### Fixed
- A busy phone no longer greets old chats again. Which chats were already greeted or answered once is now kept apart from the pause history, for the 10,000 most recently active chats; before, those marks were dropped with the pause history once it held about 500 chats.
- A chat is recognised by the id its app gives it, tied to the app's package, so renaming a contact or group no longer resets its pauses, first-message marks or opt-out, and the same id in two apps or clones is two chats. History saved under the old name moves over once. A name-based opt-out is copied to the id only if it was made before this version first ran, and only in the first 30 days, so a later chat with the same name does not inherit it; the name-based entry stays for chats without an id. Without an id, chats are told apart by name and number as before.
- The pause after a reply and the per-minute limit count only replies that were really sent. A dropped reply (the web answer failed, automation was switched off, there was no reply button) no longer makes the next message in that chat show as "pause". A chat with a reply still waiting cannot start a second one.
- Settings and Statistics are tabs, so they no longer show a back arrow. The system back button still returns to Rules, and pushed pages keep their arrow.
- Rules that used both "Reply only to these chats" and a sender setting (saved contacts, or numbers not in contacts) are turned off once on update and marked "Turned off by an update" on Home and in the editor, because the list now decides on its own and such a rule could otherwise start answering people it skipped before. The mark goes when the rule's Who page is opened; turn the rule back on after checking. Rules for groups only are not affected.
- A name-based opt-out is copied to a chat's id only if it was made before this version first ran, and only during the first 30 days. Before, every later chat with the same name inherited it. The name-based entry itself stays, for chats that have no id.
- A chat id is now tied to the app's package, not just its kind, so two WhatsApp clones with the same chat id are two chats. Very long package names are hashed so the key still fits the opt-out list.
- Condition pages save as you go and have only the back arrow: the Done button is gone, so every one behaves the same way.
- The doodle pattern is drawn only on Home (when switched on), no longer behind the editor, settings, statistics or other pages.
- A sender WhatsApp shows as "~Name" is now treated as not saved, and a leading "~" or spaces no longer fool the number check.
- When "Reply only to these chats" has names, the sender setting is greyed out with a note, the editor warns if one was set, and the list alone decides who gets replies (before, both applied). Existing rules with both set are turned off for review (see above).
- When a chat first gets a stable id, its opt-out is now copied to the new key instead of moved, so two chats with the same name that shared one opt-out both stay opted out. Remove the wrong one in Settings > Reply safeguards > Opted-out chats.
- A chat id is now tied to the chat app: the same id from WhatsApp and WhatsApp Business is two chats.
- The rule editor no longer shows the "How it looks on Home" card at the top.
- Home no longer shows the "How it works" setup checklist next to the status card. The status card fixes lost notification access and turns automation back on; the access banner covers a new install without rules.
- The switch on each rule row is announced by TalkBack as "Turn rule NAME off" or "on", not just the name.
- A chat is now recognised by the id the chat app gives it when there is one, so renaming a contact or group no longer resets its pauses, first-message marks or opt-out. What was saved under the old name moves over once. Without an id, chats are told apart by name and number as before.
- The pause after a reply and the per-minute limit now count only replies that were really sent. A reply that is dropped (the web answer failed, automation was switched off, there was no reply button) no longer makes the next message in that chat show as "pause". A chat with a reply still waiting cannot start a second one.
- A contact who has the same name as you now gets replies. Your own messages are told apart by their sender, not by a name match.
- When a reply has several messages and WhatsApp replaces its notification between them, the next message is sent with the chat's new Reply button instead of being lost. If there is none, the log shows "only part of the reply was sent" and how many went out.
- A contact who has the same name as you now gets replies. Your own messages are told apart by their sender, not by a name match.
- A sender WhatsApp shows as "~Name" is treated as not saved, and a leading "~" or spaces no longer fool the number check.
- A change to the opted-out list is seen by the next notification at once, without restarting the service.
- The switch on each rule row is announced by TalkBack as "Turn rule NAME off" or "on", not just the name.
- A delayed reply, and the pause between the parts of a multi-part reply, now take the time you set while the screen is off. Before, the wait stopped while the phone slept, so a one-minute delay could turn into many minutes. WAReply keeps the phone awake only while a reply waits (the new Wake lock permission, granted at install).
- The delay is counted from the incoming message. Time spent waiting on a web server, AI, Google Sheet or Dialogflow is no longer added on top of it.
- A slow or unreachable reply log address no longer holds up web, AI, sheet or Dialogflow replies: log copies have their own queue and are skipped when it is full.
- The reply log marks replies where the online source did not answer and your written reply was sent instead. Before, they looked like normal replies.
- Web server headers (which often hold a token) are stored encrypted with the phone's Keystore key, like the AI key. Headers saved by an earlier version are encrypted on first start. On a phone whose Keystore does not work they are not stored.

## 0.1.2

### Added
- Swipe left and right on the main screen to move between Home, Statistics and Settings. It is a pager: the page follows your finger and snaps into place.
- Dialogflow ES reply type: a rule can send the message to your own Dialogflow ES agent and reply with its answer. Add your service account file in Settings, pick a language and press Test. The account is stored sealed on the phone and is never included in backups.
- AI replies: once the key is added, the settings page lists the models the key can use and lets you pick one. Typing a model still works.
- Automation pages with the Tasker and MacroDroid commands and events that WAReply supports.
- A guide for the custom server option (docs/custom-server.md) and a small example server to run locally (examples/custom-server).

### Changed
- A new look in the chat-app style: flat rows that run edge to edge, a quieter doodle background with more shapes, a darker palette, a round add button, and one dialog style everywhere.
- Home: a two-step setup checklist and one starter list for the first rule. Back from a starter returns to Home, and "Start from scratch" opens a blank rule.
- Rule rows are formatted more clearly.
- Follow-ups open in place with an Advanced section: how their answer is matched, the wait before replying and the time limit. Adding a reply is a plus row.
- Cards, banners and the add button on Home fade and move with the same motion as the rules.
- The notification icon is the WAReply mark, sized to fill the status bar icon.
- Cold start: no orange banner flash, and the first window is dark in dark mode.
- Tests now run the custom server request and answer code against a real local server.

### Fixed
- A reply you just sent is saved to the history before the app moves on, so killing the app right after a reply cannot make a chat get answered twice.
- Replies waiting to be sent stay counted until their mark is stored, and a Google Sheet is never downloaded twice at the same moment.
- Swiping quickly between tabs no longer makes a page jump back.

## 0.1.2-alpha.1

### Added
- Dialogflow ES reply type: a rule can send the message to your own Dialogflow ES agent and reply with its answer. Add your service account file in Settings, pick a language and press Test. The account is stored sealed on the phone and is never included in backups.
- A guide for the custom server option (docs/custom-server.md) and a small example server to run locally (examples/custom-server).

### Changed
- Tests now run the custom server request and answer code against a real local server.
- Includes the 0.1.1-beta.1 fixes. Nothing else changed.

## 0.1.1-beta.1

### Fixed
- A reply you just sent is saved to the history before the app moves on, so killing the app right after a reply cannot make a chat get answered twice.
- Replies waiting to be sent stay counted until their mark is stored, and a Google Sheet is never downloaded twice at the same moment.

### Changed
- Everything from 0.1.1-alpha.1, with no other changes.

## 0.1.1-alpha.1

### Changed
- A new look in the chat-app style: flat rows that run edge to edge, a faint doodle background, a darker palette, a round add button, and one dialog style everywhere.
- Home: a two-step setup checklist and one starter list for the first rule. Back from a starter returns to Home, and "Start from scratch" opens a blank rule.
- Cards, banners and the add button on Home fade and move with the same motion as the rules.
- Follow-ups open in place with an Advanced section: how their answer is matched, the wait before replying and the time limit. Adding a reply is a plus row.
- AI replies: once the key is added, the settings page lists the models the key can use and lets you pick one. Typing a model still works.
- The notification icon is the WAReply mark, sized to fill the status bar icon.
- Cold start: no orange banner flash, and the first window is dark in dark mode.
- Internal cleanup with no change in behavior: unused code, strings and imports removed, and spacing values shared.

## 0.1.0 (2026-12-05)

First stable release. It rolls up the three alpha builds, with no new behavior since alpha.3.

- Reply rules, schedules and delays, follow-up menus, reply log and checkup, battery setup guides, backups, statistics and Tasker and MacroDroid switches.
- Web, AI and Google Sheets replies, set up by you, with the internet used only for these (and for update checks in the GitHub build).
- Settings in two pages (Rule defaults, Reply safeguards) and a WhatsApp apps page to choose which WhatsApp apps get replies.
- English, Hebrew and Arabic.
- Three signed APKs: the GitHub build with in-app updates, the F-Droid build and the Play build.

## 0.1.0-alpha.3

### Added
- Settings are now two pages: Rule defaults (who gets replies and the delay) and Reply safeguards (loop limits, opt-out words and the never-reply list), plus the WhatsApp apps page.
- A ktlint style check runs in CI, so the code stays in one style.

### Changed
- The main Settings page is shorter and keeps one-line rows.
- A reply job that gets interrupted now keeps the interrupt flag and still falls back to the plain reply.
- Internal cleanup with no change in behavior: the disk dispatcher is injected, and the home, settings, editor and reply listener code is split into smaller pieces.
- More tests: all combinations of the WhatsApp app switches, odd stored values, and checks that guard the project layout.

## 0.1.0-alpha.2

### Added
- Settings > WhatsApp apps: choose whether WAReply answers WhatsApp, WhatsApp Business and other or cloned apps. All are on by default.
- Web, AI and Google Sheets replies and the reply log address in the F-Droid and Play builds too. The internet is used only for these, once you set one up, and in the GitHub build for update checks.

### Changed
- Release APKs no longer carry library version lists, unused Kotlin files or a git commit file. The F-Droid build reproduces from source.
- Store listing and F-Droid build recipe added.

## 0.1.0-alpha.1 (2026-12-04)

First public build: reply rules, schedules and delays, follow-up menus, reply log and checkup, battery setup guides, backups, statistics, Tasker and MacroDroid switches, web, sheet and AI replies in the GitHub build, English, Hebrew and Arabic. Each release has three signed APKs: the GitHub build with in-app updates, the F-Droid build and the Play build.

### Added
- AI setup with provider presets, a connection test and a short explanation of how it works.
- Starter rules and a first-run checklist on the home screen. Each step can be tapped, and the list goes away once all three are done.
- Optional replied event for Tasker or MacroDroid, off by default. It carries only the rule name, group flag and time.

### Changed
- Icon, avatar, chart and spinner sizes come from shared UI tokens.

### Added
- AI setup with provider presets, a connection test and a short explanation of how it works.
- Starter rules and first-run steps on the empty home screen.
- Optional replied event for Tasker or MacroDroid, off by default. It carries only the rule name, group flag and time.

### Changed
- Icon, avatar and chart sizes come from shared UI tokens.

### Fixed
- Unchecked casts and unsafe list lookups replaced with safe forms.
- Raw invisible direction characters in source replaced with explicit escapes.
- The Android version code now follows the version name, so every release can update the one before it.
- Web, AI and sheet replies run on a bounded worker. Any failure sends the rule's own replies instead of crashing the app.
- A chat counts as answered only once the reply is really sent. A reply that is dropped during its delay no longer blocks later replies.

### Security
- The AI key is sealed with an Android Keystore key. A key saved by an older version is migrated on first read.
