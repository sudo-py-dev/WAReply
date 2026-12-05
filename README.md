<div align="center">

<img src="docs/assets/wareply-icon.svg" width="112" height="112" alt="WAReply app icon">

# WAReply

**Automatically reply to WhatsApp and WhatsApp Business messages on Android.**

[![Build](https://img.shields.io/github/actions/workflow/status/sudo-py-dev/WAReply/build.yml?branch=main&label=build&logo=github)](https://github.com/sudo-py-dev/WAReply/actions/workflows/build.yml)
[![CodeQL](https://img.shields.io/github/actions/workflow/status/sudo-py-dev/WAReply/codeql.yml?branch=main&label=CodeQL&logo=github)](https://github.com/sudo-py-dev/WAReply/actions/workflows/codeql.yml)
[![Release](https://img.shields.io/github/v/release/sudo-py-dev/WAReply?include_prereleases&label=release&color=blue)](https://github.com/sudo-py-dev/WAReply/releases)
[![Downloads](https://img.shields.io/github/downloads/sudo-py-dev/WAReply/total?color=blue)](https://github.com/sudo-py-dev/WAReply/releases)
[![Last commit](https://img.shields.io/github/last-commit/sudo-py-dev/WAReply)](https://github.com/sudo-py-dev/WAReply/commits/main)
[![Android 9+](https://img.shields.io/badge/Android-9%2B-3DDC84?logo=android&logoColor=white)](#requirements)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?logo=kotlin&logoColor=white)](DEVELOPMENT.md)
[![License: MIT](https://img.shields.io/github/license/sudo-py-dev/WAReply)](LICENSE)

<a href="https://github.com/sudo-py-dev/WAReply/releases">
  <img src="https://img.shields.io/badge/Download_APK-latest-2ea44f?style=for-the-badge&logo=android&logoColor=white" alt="Download the latest APK" height="44">
</a>

[Install](#install) · [Get started](#get-started) · [Report a bug](https://github.com/sudo-py-dev/WAReply/issues/new)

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
- Renamed clones made by dual-app or app-cloning tools work too, as long as the clone keeps a package name inside the `com.whatsapp` namespace.
- Notification access for WAReply so it can read incoming messages and use that action.

## Install

1. On your phone, open the [Releases page](https://github.com/sudo-py-dev/WAReply/releases) and pick the newest version. Releases are marked pre-release while WAReply is in alpha.
2. Under **Assets**, download `WAReply-<version>.apk`. The `fdroid` and `play` files are for those stores, and each APK has a `.sha256` file to check the download.
3. Open the downloaded file. If Android asks, allow your browser or file manager to install apps from this source.
4. Open WAReply and follow the first-run steps. The GitHub build checks for new versions itself.

## Get started

1. Open the [latest release](https://github.com/sudo-py-dev/WAReply/releases) and follow [Install](#install).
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
