<div align="center">

<img src="docs/assets/wareply-icon.svg" width="96" height="96" alt="WAReply app icon">

# WAReply

**Automatic replies for WhatsApp and WhatsApp Business on Android.**

Set an away message, answer common questions, or greet new chats with rules you control.

[Download APK](https://github.com/sudo-py-dev/WAReply/releases) · [Set up your first reply](#first-reply) · [Get help](#troubleshooting)

Android 9+ · Open source · No ads or WAReply account

</div>

## Install

1. Open [GitHub Releases](https://github.com/sudo-py-dev/WAReply/releases) on your phone and select the newest release. Releases of alpha and beta builds are marked **Pre-release**.
2. Under **Assets**, download `WAReply-<version>.apk` for the GitHub build. Its matching `.sha256` file is available to verify the download.
3. Open the APK. If Android asks, allow your browser or file manager to install apps from that source.

The GitHub build can check for updates in the app. In Settings > Updates, you can also turn on automatic downloads while WAReply is open. Android still asks you to confirm installation.

## First reply

1. Open WAReply and tap **Allow access**. Android uses this permission to let WAReply read incoming WhatsApp notifications and reply through their **Reply** action.
2. Tap **Add your first rule** or choose a starter example. Pick which messages should match, write your reply, and save the rule.
3. Turn on **Automatic replies** in the status card at the top of Home. Ask someone to send a matching message while WhatsApp is in the background, then check the **Reply log** in WAReply.

WAReply checks rules from top to bottom and uses the first match. Put specific rules above catch-all rules.

## What you can do

- **Choose what triggers a reply.** Match a keyword or pattern, answer every message, or greet a chat the first time it writes.
- **Choose who gets a reply and when.** Filter contacts or groups, set active hours, add a delay, or pause replies in a chat.
- **Build a numbered menu.** Send “1 for hours, 2 for directions,” then use **Follow-up rules** to add a keyword for each number. A follow-up applies in the same chat after the menu reply, within the time limit you set.
- **Connect an online reply source.** Use an AI provider with your own key, a web endpoint ([how your server connects](docs/custom-server.md)), or a Google Sheet.
- **Manage your rules.** Back up and restore your rules, track reply counts, and use light or dark mode in English, Hebrew, or Arabic.

## Import rules from JSON (guide for agents)

Generate a UTF-8 `.json` file containing one object with `"app": "WAReply"`, `"version": 2`, and a non-empty `"rules"` array. Use JSON types as shown below: strings in double quotes, numbers and booleans without quotes, and arrays for lists. Output only JSON in the file: no Markdown fences, comments, or trailing commas. Use the exact field names and enum values in [Rule.kt](app/src/main/java/com/wareply/app/rules/Rule.kt). Unknown keys are ignored, so a typo can change what a rule does without stopping the import.

- Give each rule a unique string `id` (1–128 characters, not blank, no control characters). Use at most 50 rules total, including follow-ups, and keep the file at or below 1 MiB. Put specific rules before broad ones. WAReply checks eligible follow-ups before top-level rules, then takes the first match in each list.
- Make the intended audience and reply text explicit. Use `"enabled": false` for rules the user has not reviewed. Do not add catch-all triggers, group replies, or wider audiences unless requested. Avoid real names, phone numbers and secrets in examples.
- Keep follow-ups in the same flat `rules` array. `parentId` points to the rule whose reply opens that branch; leave it out for top-level rules. Include all parents in the same file, avoid parent cycles, and use no more than four follow-up levels. `followUpMinutes` is set on the child and defaults to 10 (range: 1–10,080). A child is eligible in the same chat while its window is open and its parent is the most recent reply, or that reply's `goTo` targets its parent. Set `goTo` to another rule's ID to use that rule's follow-ups after replying. This does not send the target rule's reply. A child has its own chat, app, schedule and phone filters; it does not inherit its parent's.

| Setting | What to write |
| --- | --- |
| Trigger | `kind`: `TEXT` (default), `ANY`, or `FIRST_MESSAGE` (a chat WAReply has not answered before). For `TEXT`, give `trigger` as a string up to 256 characters. |
| Match | `matchType`: `EXACT`, `CONTAINS` (default), `STARTS_WITH`, `ENDS_WITH`, `WILDCARD`, `SIMILAR`, or `REGEX`. For non-regex match types, separate alternatives with commas or newlines; case, accents and extra whitespace are ignored. `WILDCARD` matches the whole message and `*` matches any text. `SIMILAR` uses `similarity` from 50 to 100 (default 75). For `REGEX`, write one RE2 pattern. It searches for a match unless you anchor it with `^` and `$`, and is case-sensitive unless the pattern says otherwise. Escape backslashes for JSON: `"^order (\\d+)$"`. |
| Replies | `replies`: 1–5 non-blank strings, at most 1,000 characters each. `replyMode`: `ALL` (default, in order) or `RANDOM` (one). Use placeholders such as `{first_name}`, `{group}`, `{message}`, or `{capture_1}` through `{capture_9}` for regex groups. A `"silent": true` rule needs no reply text and stops lower-priority rules when selected. |
| Audience | `chats`: `DIRECT` (default), `GROUPS`, or `ALL`. `only` and `ignore` are arrays of names or international `+` numbers (up to 50 entries each, 128 characters per entry). In group chats a name can match the group title or sender. `ignore` wins for that rule but does not stop other rules. `contacts`: `EVERYONE` (default), `SAVED`, or `UNKNOWN`. It applies only to direct chats with no `only` list. `apps`: an array of `WHATSAPP`, `BUSINESS`, or `CLONE`; omit it to use all enabled apps. |
| Hours | `schedule`: an object with `days` (1 is Monday, 7 is Sunday) and integer `start` and `end` (0–1439, minutes after midnight in the phone's local time; `540` is 09:00). Use at least one day. The end is exclusive. Equal times mean all day; an end before the start rolls into the next day. `moreTimes` adds up to six alternative windows and is ignored without `schedule`. |
| Delay and pause | `delayMin` and `delayMax` are seconds (0–300, min ≤ max). `pauseMinutes` is a per-chat cooldown after a reply (0–10,080). `pauseUntil` is a time of day in minutes (0–1439; `-1` is off) and takes priority over `pauseMinutes`. `"once": true` takes priority over both. |
| Other options | `chance`: 1–100 percent (100 is default); a miss falls through to other rules. `phone`: an array of `LOCKED`, `CHARGING`, `SILENT`, `DO_NOT_DISTURB`, or `CAR_MODE`; all listed states must hold. `"cancelPending": true` drops other pending replies in the same chat when this rule queues a reply. `"notify": true` shows a notification when the rule replies or is selected as a silent exception. `label` is up to 30 characters and `name` up to 60. |

Do not put online settings or secrets in the file. Restore clears `webUrl`, `webHeaders`, `sheetUrl`, `aiPrompt`, and `dialogflow`. Set up any intended online source in the app after review.

### Example: a menu with hours and an order-number follow-up

This sample starts disabled. It is scoped to a sample direct chat, `Test Contact`. After review, use a test contact you control. The menu opens on `help` during its listed hours. For the next 10 minutes, `1` shows hours and `order 123` echoes the number. The order reply then returns the chat to the menu's follow-ups without resending the menu text.

```json
{
  "app": "WAReply",
  "version": 2,
  "rules": [
    {
      "id": "help-menu",
      "name": "Help menu",
      "enabled": false,
      "kind": "TEXT",
      "matchType": "EXACT",
      "trigger": "help",
      "chats": "DIRECT",
      "only": ["Test Contact"],
      "schedule": {"days": [1, 2, 3, 4, 5], "start": 540, "end": 1020},
      "moreTimes": [{"days": [6], "start": 600, "end": 720}],
      "replies": ["Reply 1 for hours, or send an order number like order 123."]
    },
    {
      "id": "help-hours",
      "parentId": "help-menu",
      "name": "Hours",
      "enabled": false,
      "matchType": "EXACT",
      "trigger": "1",
      "chats": "DIRECT",
      "only": ["Test Contact"],
      "followUpMinutes": 10,
      "replies": ["Hours: Mon–Fri 09:00–17:00 and Sat 10:00–12:00."]
    },
    {
      "id": "help-order",
      "parentId": "help-menu",
      "goTo": "help-menu",
      "name": "Order number",
      "enabled": false,
      "matchType": "REGEX",
      "trigger": "^order (\\d+)$",
      "chats": "DIRECT",
      "only": ["Test Contact"],
      "followUpMinutes": 10,
      "delayMin": 2,
      "delayMax": 4,
      "replies": ["Got order {capture_1}. Reply 1 for hours."]
    }
  ]
}
```

### Check before enabling

1. Parse the file as JSON. If you have the source checkout, pass its bytes to [`Backup.read`](app/src/main/java/com/wareply/app/rules/Backup.kt). Check that the resulting rule count, IDs, links and settings match what you intended, and that `RuleEngine.problems(rule)` returns no errors for each rule. A file can parse even when fields are ignored, values are clamped, or broken follow-ups are dropped.
2. In WAReply, use **Home → ⋮ → Restore rules** and select the file. Check the rule count. **Add to my rules** appends the rules and assigns new IDs while keeping their links. **Replace my rules** replaces your current rules; back them up first if you want to keep them.
3. Review who each rule can reply to. Use **Settings → Phone setup → Doesn't work?** to check a matching and a non-matching message. For a follow-up, test in a chat you control: send the parent keyword, wait for its reply, then send the follow-up within the time limit. Check that it does not fire before the parent has replied, in a different chat, or after the limit.

## Troubleshooting

- Open **Settings → Phone setup → Doesn't work?** for a check of your setup and a test that explains which rule would answer.
- Make sure WhatsApp notifications show the message text and offer a **Reply** action. Use **Settings → Replies → WhatsApp apps** to select the WhatsApp apps WAReply should answer. Compatible clones must use a package name in the `com.whatsapp` namespace.
- Allow the silent **Background replies** notification in **Settings → Phone setup** to help Android keep WAReply running while automatic replies are on. If replies still stop in the background, open **Battery setup** there for steps specific to your phone. After a force-stop, reopen WAReply.
- If the app crashes, review the latest report under **Settings → About → Crash reports**. Remove any private details before attaching it. [Report an issue](https://github.com/sudo-py-dev/WAReply/issues/new/choose)

## Privacy

WAReply evaluates rules on your phone by default. Optional online services can receive message data when you configure and use them. The GitHub build can also connect to GitHub for updates. [Privacy policy](PRIVACY.md)

## Project links

[Development guide](DEVELOPMENT.md) · [Changelog](CHANGELOG.md) · [Security policy](SECURITY.md) · [MIT license](LICENSE)
