# Changelog

All notable changes to WAReply. Versions follow [SemVer](https://semver.org).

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
