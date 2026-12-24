# Working on WAReply

Instructions for coding agents. Read DEVELOPMENT.md for the layout and build setup.

## Tests

- Test behaviour through pure functions: `rules/`, `stats/`, `update/`, `web/` and pure helpers in `ui/` such as `home/HomeStatus.kt` and `TabSwipe.kt`. When UI logic needs a test, move the decision into a small pure function first and test that.
- Do not write tests that read a source file and assert it contains, or lacks, some text. They pin the implementation, break on every refactor and prove nothing about behaviour. The only text checks allowed are guards that protect something outside the code itself: the manifest and permissions, release build settings, translations, docs that must match the code, right-to-left start/end layout, and merge markers.
- Never add a test whose only job is to show that deleted code stays deleted.
- Storage tests use `FakePreferences` with the constructors that take `SharedPreferences` (`RuleStore`, `HistoryStore`).

## Structure

- One job for each file, under 200 lines when possible and never over 300.
- A screen goes in the `ui/` folder of its feature. A part used by two features goes in `ui/components`, which never imports a feature folder.
- Sizes, colors and shapes come from `ui/theme`, not from numbers in a screen.
- `rules/` never imports `web/`, `service/` or `ui/`.
- Classes named in the manifest, such as `service/ReplyListener`, keep their name and package: a move would drop the notification access users gave.

## Changes

- Remove what you replace in the same change: old functions, preference keys, strings in all three languages, their tests and the docs that describe them.
- A change to stored data (preference keys, `Rule` fields, the backup format) needs a migration that runs once and a test for it. Bump `Backup.VERSION` when old files need converting on import.
- Who gets a reply, opt-outs, first-message and once-per-chat marks: when a choice is unclear, choose the one that sends fewer replies. Replying to someone who opted out or was excluded is the worst bug this app can have.
- Never log message text, names, numbers or chat ids, not even in debug builds.
- New user-facing text goes in `values`, `values-iw` and `values-ar`.

## CHANGELOG

- The `Unreleased` section lists the net change since the last release, written for users. If a change undoes or reworks something that was never released, edit or delete that entry instead of adding another one.

## Before you finish

```sh
./ktlint 'app/src/**/*.kt' '**/*.kts'   # ktlint 1.8.0, rules in .editorconfig; the binary is not in the repo, see .github/workflows/build.yml for the download
./gradlew testGithubDebugUnitTest lintGithubDebug
```

CI also runs the `fdroid` and `play` flavors; run them when you touch flavor code or the manifest.
