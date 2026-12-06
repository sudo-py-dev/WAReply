# Submitting WAReply to F-Droid

F-Droid builds the `fdroid` flavor from a pinned release commit and checks it against the signed APK on the GitHub release. [`com.wareply.app.yml`](com.wareply.app.yml) is the build recipe. The store listing (title, descriptions, changelogs) comes from [`fastlane/metadata/android/`](../../fastlane/metadata/android/en-US), so F-Droid picks up changes there with each release.

## Before you submit

1. **Publish the GitHub release.** Bump `appVersion` in `app/build.gradle.kts`, add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, merge, and push the matching `v<version>` tag. Wait for the three signed APKs on the release.
2. **Update the recipe.** Put the full hash of the tagged commit in `commit:` (`git rev-parse v<version>^{commit}`) and update the version fields. The signing fingerprint stays the same while the release key does.
3. **Check the F-Droid build.** From an fdroiddata checkout with the recipe in `metadata/`, run `fdroid rewritemeta com.wareply.app`, `fdroid lint com.wareply.app` and `fdroid build -v -l com.wareply.app`. See the [build metadata reference](https://f-droid.org/docs/Build_Metadata_Reference/).

The version code comes from the version name (`versionCodeOf` in `app/build.gradle.kts`): `0.1.0-alpha.2` is `10002`.

## Submit

Fork [fdroiddata](https://gitlab.com/fdroid/fdroiddata), add `metadata/com.wareply.app.yml`, and open a merge request. Check its pipeline and answer the review threads there.

## Things to know

- **What the F-Droid build contains.** Everything except the in-app updater. It has `INTERNET`, used only for the online replies (web server, AI, Google Sheets) and the reply log address that the user sets up; nothing goes online by default. Check the release APK: its permissions are `POST_NOTIFICATIONS`, `INTERNET`, `WAKE_LOCK` (held only while a delayed reply waits) and the app's own receiver permission, and not `REQUEST_INSTALL_PACKAGES`.
- **Reproducible builds, one signing key.** Each GitHub release publishes `WAReply-<version>-fdroid.apk`, signed with the release key. F-Droid builds the same commit, checks that it matches that file apart from the signature, and then ships the signed copy (`Binaries:` and `AllowedAPKSigningKeys:`). People can switch between the GitHub and F-Droid versions without uninstalling. To keep builds matching, the release build leaves out the git commit file, ships the prebuilt `libandroidx.graphics.path.so` unstripped, and the recipe installs the same JDK major version (25) as the release workflow.
- **No library list in the APK.** `dependenciesInfo` is off, so there is no Google-only dependency block in the signing block. The release packaging also drops `META-INF/*.version` files, Kotlin reflection data and the coroutine debug file. Library license texts stay.
- **The signing key lives only in GitHub secrets.** Release APKs are built and signed by the release workflow. Losing the `WAREPLY_KEYSTORE_*` secrets means later versions can no longer update installed copies.
- **Review questions to expect.** WAReply only works with WhatsApp, which is not free software, and its optional AI replies can use closed online services. Reviewers may add the `NonFreeDep` or `NonFreeNet` anti-features; accept their call. The listing says the app is not affiliated with WhatsApp or Meta.
- **Updates after inclusion.** With `AutoUpdateMode: Version` and `UpdateCheckMode: Tags`, every new `v*` tag with a higher version code is built and published automatically. Add a Fastlane changelog for each release.
