# Quiet TV

A native Kotlin home screen for Android TV and Google TV, Android 9 (API 28) and up. The launcher has no Internet permission, ads, previews, analytics, or background services. Network status reads Android's default connection locally. System voice assistants, keyboards and apps you open have their own privacy policies.

## Build and download

Push the repository to GitHub with Actions enabled. **Build** runs on pushes and pull requests. To start it manually, open **Actions → Build → Run workflow**. The standard hosted Ubuntu runner is free for public repositories. Private repositories consume the account's included minutes and storage.

The workflow installs Temurin 17 and the command-line SDK, restores Gradle caches, runs unit tests and assembles both variants. Open the completed run and download **quiet-tv-debug** or **quiet-tv-release** under **Artifacts**. Extract the ZIP before installing. Release uses R8 and resource shrinking. Both variants use the same application ID.

For a terminal build, see [local-build.md](local-build.md). The first build needs network access for build tools, open-source libraries and [Inter 4.1](https://github.com/rsms/inter/releases/tag/v4.1). The APK includes the font and its SIL Open Font License. No fonts are fetched at runtime.

## Install and choose Home

Enable Developer options on the TV and turn on USB or wireless debugging. Use Android SDK platform-tools. For wireless debugging, use the pairing and connection ports shown separately on the TV. Skip pairing on devices that only expose legacy ADB. Accept the TV's authorization prompt.

```sh
adb pair TV_IP:PAIRING_PORT
adb connect TV_IP:DEBUG_PORT
adb devices
adb install -r app-release.apk
adb shell am start -n dev.quiet.tv/.HomeActivity
```

Substitute the TV address, ports and APK filename. For USB, start at `adb devices`. Try launching an app and opening **Settings → Device settings** before changing Home.

Press Home and choose **Quiet TV → Always**, or use **Settings → Apps → Default apps → Home app** where available. If your TV allows shell selection, record the existing Home component first, then set Quiet TV and test Home.

```sh
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
adb shell cmd package set-home-activity dev.quiet.tv/.HomeActivity
adb shell input keyevent KEYCODE_HOME
```

To revert, select your original launcher in Default apps or run `adb shell cmd package set-home-activity PACKAGE/ACTIVITY` with the original component. Keep the stock launcher installed and enabled. Some Google TV and OEM builds lock Home, ignore the shell command or intercept the remote button. On those devices Quiet TV runs as a normal TV app.

## Controls

* Use arrows and Select. Up from the first row reaches All Apps, Search and Settings. Back returns to the previous home control.
* The first five TV apps by name are initial pins. Hold Select or press Menu on a tile to pin, unpin, add to Favorites, move left or right, hide, or request uninstall. Android handles confirmation and restrictions.
* Favorites appears when populated. Hidden apps leave both rows and search. Find their dimmed tiles in All Apps to unhide or pin them.
* Search uses the system keyboard and matches app names locally, with prefix matches first. Submit or press Down for results.
* Select a setting to cycle clock format, background, motion and focus size. Performance mode removes elevation and animation. No mode runs a live wallpaper, blur or parallax.
* Media keys follow Android's media session routing. Voice invokes a system handler if Android delivers the key and a handler is available.

## Signing

Under **Settings → Secrets and variables → Actions**, add four repository secrets.

| Secret | Value |
| --- | --- |
| ANDROID_KEYSTORE_BASE64 | Output of `openssl base64 -A -in quiettv.jks` |
| KEYSTORE_PASSWORD | Keystore password |
| KEY_ALIAS | Signing key alias |
| KEY_PASSWORD | Private key password |

Keep the original keystore backed up outside the repository. Only trusted branches should have access to signing secrets. Pull requests always use debug signing. Missing or incomplete credentials also select the debug key. A supplied invalid keystore fails the build.

**Debug keys may change between runners.** To update in place, use the same signing key and application ID. If signatures differ, restore the original Home first. Uninstalling Quiet TV erases its pins and settings.

## Tests and performance

**D-pad tests** runs on pull requests or manually on API 28 AOSP with KVM. **Startup benchmark** is manual and uses the optional Macrobenchmark module on API 33 against a release build. Download **startup-metrics** for JSON. Emulator benchmarks are indicative only. Confirm results on real hardware.

Targets on a 1–2 GB TV are cold start below 1.5 s, interactive return below 300 ms, idle PSS below 80 MB and smooth 60 Hz focus movement. These are acceptance targets, not measured results. Check the fully drawn startup metric, time remote response after returning from an app, and inspect memory and frame statistics after navigating both rows.

```sh
adb shell dumpsys meminfo dev.quiet.tv
adb shell dumpsys gfxinfo dev.quiet.tv framestats
```

## Limitations and roadmap

Only apps exposing LEANBACK_LAUNCHER are listed, once per package. Search does not send queries into other apps. Uninstalled packages retain saved positions for reinstalls. App discovery refreshes on resume. Large libraries create a view per app, with offscreen artwork released. Menus and keyboard use system styling. The UI is English and left-to-right.

Next steps are low-end hardware profiling, broader remote and OEM testing, localized labels and opt-in search integrations for apps with documented deep links.

See [Architecture](architecture.md) for state, focus, animation and rendering details.
