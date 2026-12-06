<div align="center">

<img src="docs/assets/wareply-icon.svg" width="96" height="96" alt="WAReply app icon">

# WAReply

**Automatic replies for WhatsApp and WhatsApp Business on Android.**

Set an away message, answer common questions, or greet new chats with rules you control.

[Download APK](https://github.com/sudo-py-dev/WAReply/releases) · [Set up your first reply](#first-reply) · [Get help](#troubleshooting)

Android 9+ · Open source · No ads or WAReply account

</div>

## Install

1. Open [GitHub Releases](https://github.com/sudo-py-dev/WAReply/releases) on your phone and select the newest release. WAReply is currently in alpha, so releases are marked **Pre-release**.
2. Under **Assets**, download `WAReply-<version>.apk` for the GitHub build. Its matching `.sha256` file is available to verify the download.
3. Open the APK. If Android asks, allow your browser or file manager to install apps from that source.

The GitHub build can check for updates in the app.

## First reply

1. Open WAReply and tap **Allow notification access**. Android uses this permission to let WAReply read incoming WhatsApp notifications and reply through their **Reply** action.
2. Tap **Add your first rule** or choose a starter example. Pick which messages should match, write your reply, and save the rule.
3. Tap **Turn automation on** in the setup checklist. Ask someone to send a matching message while WhatsApp is in the background, then check the **Reply log** in WAReply.

WAReply checks rules from top to bottom and uses the first match. Put specific rules above catch-all rules.

## What you can do

- **Choose what triggers a reply.** Match a keyword or pattern, answer every message, or greet a chat the first time it writes.
- **Choose who gets a reply and when.** Filter contacts or groups, set active hours, add a delay, or pause replies in a chat.
- **Build a numbered menu.** Send “1 for hours, 2 for directions,” then use **Follow-up rules** to add a keyword for each number. A follow-up applies in the same chat after the menu reply, within the time limit you set.
- **Connect an online reply source.** Use an AI provider with your own key, a web endpoint ([how your server connects](docs/custom-server.md)), or a Google Sheet.
- **Manage your rules.** Back up and restore your rules, track reply counts, and use light or dark mode in English, Hebrew, or Arabic.

## Troubleshooting

- Open **Settings → Phone setup → Doesn't work?** for a check of your setup and a test that explains which rule would answer.
- Make sure WhatsApp notifications show the message text and offer a **Reply** action. Use **Settings → Replies → WhatsApp apps** to select the WhatsApp apps WAReply should answer. Compatible clones must use a package name in the `com.whatsapp` namespace.
- If replies stop when WAReply is in the background, open **Settings → Phone setup → Battery setup** for steps specific to your phone.
- If the app crashes, review the latest report under **Settings → About → Crash reports**. Remove any private details before attaching it. [Report an issue](https://github.com/sudo-py-dev/WAReply/issues/new/choose)

## Privacy

WAReply evaluates rules on your phone by default. Optional online services can receive message data when you configure and use them. The GitHub build can also connect to GitHub for updates. [Privacy policy](PRIVACY.md)

## Project links

[Development guide](DEVELOPMENT.md) · [Changelog](CHANGELOG.md) · [Security policy](SECURITY.md) · [MIT license](LICENSE)
