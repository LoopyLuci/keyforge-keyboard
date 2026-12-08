# KeyForge Keyboard

A fast, private on-device keyboard for Android. Typing works fully offline, and dictation hands off to **KeyForge Voice** — a separate companion app that runs its speech-to-text model on-device — so the keyboard itself stays lightweight.

- Package: `io.loopyluci.keyforge`
- Minimum SDK: 26 (Android 8.0) · Target / Compile SDK: 35 (Android 15)

## Features

- **Private keyboard** — suggestions and personal-word learning happen on-device.
- **Dictation via KeyForge Voice** — tapping the mic in the keyboard opens KeyForge Voice, which recognizes speech locally. The recognized text is sent back to the keyboard through an explicit-result `ResultReceiver` handoff (with a broadcast fallback), so the keyboard inserts the transcript directly.
- **Voice integration** — the keyboard can detect whether KeyForge Voice is installed, and offer to install or open it from Settings.

## Install

Download the latest `app-release.apk` from the
[Releases page](../../releases) and install it (allow "install unknown apps" for your browser/file manager).

Or from this repo's release APK:

```bash
adb install app-release.apk
```

## Settings overview

Open the app's settings to configure:

**General**
- Enable KeyForge — toggle the keyboard on / make it the active input method.

**KeyForge Voice**
- Shows whether Voice is installed and its version, with **Open**, **Update**, or **Install** actions depending on state.

**Typing**
- Haptics — keystroke vibration.
- Key sounds — click/audio feedback on keys.
- Suggestions — on-screen word suggestions.
- Learn my words — remember words you type for better suggestions. Learned words are stored on-device and persist across restarts; **Clear learned words** wipes them (and takes effect on the live keyboard immediately).
- Paste — the 📋 key on the symbols page (after `?123`) inserts the current clipboard text at the cursor.

**Updates**
- Current version shown, plus the update mode and update controls (below).

## Updates (GitHub Releases)

The keyboard checks the latest **GitHub Release** for `LoopyLuci/keyforge-keyboard` and lets you download and install updates. Update modes:

| Mode | Behavior |
|------|----------|
| **Manual** (default) | Check and install updates when you choose. |
| **Automatic downloads** | Download updates silently in the background and notify you; you install when you choose. |
| **Automatic downloads and installs** | Download and install updates automatically in the background. |

Features:
- Shows the current app version.
- Silent background downloads with a progress notification (and a completion/error notification).
- **Share APK** — share the downloaded/update APK from Settings.
- **Share installed APK** — share the currently installed APK.
- The update check uses the GitHub Releases API (`/releases/latest`).

Updates are delivered from this repo's GitHub Releases. See [Updating](#updating) and [Releasing / building](#releasing--building).

## Building from source

Requirements: Android SDK (compileSdk 35), JDK 17+, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Gradle 8.9 (wrapper included).

```bash
# Debug build
./gradlew :app:assembleDebug

# Release build (requires a configured release keystore — see below)
./gradlew :app:assembleRelease
```

### Release signing

Release builds are signed with a private release keystore. The keystore and its credentials are **not** committed. Locally, provide a gitignored `keystore.properties` at the repo root:

```properties
storeFile=release-key.jks
storePassword=<password>
keyAlias=keyforge
keyPassword=<password>
```

Or supply environment variables (used by CI):

```
KEYSTORE_FILE=release-key.jks
KEYSTORE_PASSWORD=<password>
KEY_ALIAS=keyforge
KEY_PASSWORD=<password>
```

> **Back up your keystore and passwords.** A release build signed with a different key cannot update the existing install in place (it would require uninstall + reinstall, losing app data).

### CI / releases

The release workflow (`.github/workflows/release.yml`) builds the release APK and attaches it to a GitHub Release when a `v*` tag is pushed (or manually). It expects these repository secrets:

- `KEYSTORE_BASE64` — base64-encoded `release-key.jks`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS` (usually `keyforge`)
- `KEY_PASSWORD`

## Packages & architecture

- `io.loopyluci.keyforge` — the keyboard IME (`ime.KeyboardService`) and its UI/settings.
- `io.loopyluci.keyforge.voice` — the separate KeyForge Voice app (installed independently). The keyboard talks to it via an explicit-result intent (`VoiceLink`) and receives the transcript back through a `ResultReceiver`.

## Upgrading

Check the [Releases page](../../releases) for the latest build, or use the in-app Updates card. Updates are signed with the same release key, so they install over your current copy without losing data.

## License

No license file is included in this repository yet. Contact the maintainer before reusing the code.
