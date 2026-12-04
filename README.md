<div align="center">

<img src="docs/assets/wareply-icon.svg" width="112" height="112" alt="WAReply app icon">

# WAReply

**Automatically reply to WhatsApp and WhatsApp Business messages on Android.**

[![Android 9+](https://img.shields.io/badge/Android-9%2B-17694B)](#requirements)
[![License MIT](https://img.shields.io/badge/license-MIT-17694B)](LICENSE)

[**Download APK**](https://github.com/sudo-py-dev/WAReply/releases) · [Get started](#get-started) · [Report a bug](https://github.com/sudo-py-dev/WAReply/issues/new)

<sub>Open source · No ads · No account · Replies work offline</sub>

</div>

## Features

| | |
|---|---|
| **Reply rules** | Answer any message, match keywords or patterns, or reply only to the first message in a chat. Preview a match before saving, and search or filter your rules. |
| **Help** | Battery setup steps for each phone brand, a reply log that shows what happened to each recent message, and a "Doesn't work?" check finds why replies are not sent and explains why a test message gets no reply. |
| **Contacts and schedules** | Choose who gets a reply, set active hours, add a delay, or pause replies in a chat for a set time. |
| **Starter rules** | On a fresh install, pick an example (away, closed hours, welcome, common question) and edit it. |
| **AI replies** | Pick a provider (OpenAI, Claude, Gemini, Groq, Mistral, DeepSeek, OpenRouter or your own endpoint), paste a key, and test the connection. The key is sealed with the Android Keystore. |
| **Follow-up menus** | Send a numbered menu and answer each choice with its own follow-up rule. |
| **Backups and statistics** | Export or restore rules and see which rules answer most often. |
| **Language and appearance** | Light and dark themes in English, Hebrew, and Arabic, with right-to-left layouts. |

## Requirements

- Android 9 or later.
- WhatsApp or WhatsApp Business notifications that show the message text and offer a **Reply** action.
- Notification access for WAReply so it can read incoming messages and use that action.

## Get started

1. Open [GitHub Releases](https://github.com/sudo-py-dev/WAReply/releases) and download the APK under **Assets**. Open it on your phone and follow Android’s installation prompt.
2. In WAReply, follow the three first-run steps, then tap **New rule** or start from an example. Choose when it should answer and write a reply.
3. Try a sample message, then save the rule.
4. Grant notification access and turn on automatic replies at the top of the rule list.

WAReply checks rules from top to bottom and uses the first match. Move specific rules above general ones using each rule’s menu. You can save up to 50 rules with up to five replies each.

### Make a numbered menu

Write a reply that lists your options, such as “1 for hours” and “2 for directions.” Open **Follow-up rules** and add a keyword rule for each number. A follow-up only applies in the same chat after its parent replies and within the time limit you set. The default is 10 minutes.

### If a reply doesn’t send

Check **Settings → Phone setup** and make sure WhatsApp shows both the message text and the **Reply** action in its notification. WAReply limits how often it answers to prevent reply loops. If Android stops WAReply while a reply is waiting, that delayed reply is lost.

## Privacy and crash reports

WAReply processes notifications on your phone by default and stores statistics as counts. It uses the internet only for the online reply and logging services you set up, and the GitHub build also checks GitHub for updates. See the [privacy policy](PRIVACY.md) for what each service receives.

If WAReply crashes, go to **Settings → About → Crash reports** to review and copy the latest report. Open a [GitHub issue](https://github.com/sudo-py-dev/WAReply/issues/new), paste the report, and describe what you were doing when the crash happened. Leave out names, phone numbers, and message text before posting.

## Development

WAReply is built with Kotlin and Jetpack Compose. See the [developer guide](DEVELOPMENT.md) for builds, tests, and a fake chat for testing replies.

| Build flavor | Updates |
|---|---|
| `github` | Checks GitHub Releases and verifies the APK checksum before installation. |
| `fdroid` | Store-managed updates. |
| `play` | Store-managed updates. |

For security issues, follow the [security policy](SECURITY.md).

## License

[MIT](LICENSE)
