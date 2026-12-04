# Changelog

All notable changes to WAReply. Versions follow [SemVer](https://semver.org).

## Unreleased

### Fixed
- The Android version code now follows the version name, so every release can update the one before it.
- Web, AI and sheet replies run on a bounded worker. Any failure sends the rule's own replies instead of crashing the app.
- A chat counts as answered only once the reply is really sent. A reply that is dropped during its delay no longer blocks later replies.

### Security
- The AI key is sealed with an Android Keystore key. A key saved by an older version is migrated on first read.

## 0.1.0-alpha.1

First public build: reply rules, schedules and delays, follow-up menus, reply log and checkup, battery setup guides, backups, statistics, Tasker and MacroDroid switches, web, sheet and AI replies in the GitHub build, English, Hebrew and Arabic.
