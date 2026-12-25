# Focus Brick (personal/hobbyist)

A super-strict Android app that combines:

- **Dumb-phone launcher** (default HOME) — allowlist-only home screen
- **Pomodoro app blocker** — focus sessions block distracting apps
- **Coin-based habit/to-do tracker** — earn coins by completing habits/focus, spend coins for temporary unlocks (only when not focusing)

## Super-strict rules

- Default deny: apps not marked **Allowed** are blocked.
- During an active focus session: **no pause, no paid unlock**. Finish the session.
- Outside focus (strict/dumb mode): blocked apps can be unlocked for **10 minutes** by spending coins.
- PIN protects disabling strict mode, opening a settings window, and emergency exit.
- Emergency exit: disables strict mode temporarily (PIN gated).

## Build

This is a standard Android/Gradle project (Kotlin + Jetpack Compose + Hilt + Room + DataStore).

Requirements:
- Android Studio / Android SDK (API 35)
- JDK 17

Build:

```bash
./gradlew assembleDebug
```

(If you don't have the Gradle wrapper jar, generate it with a local Gradle install: `gradle wrapper`.)

## Setup on device (important)

1. Install the APK.
2. Open **Focus Brick** and go to **Settings** tab.
3. Grant:
   - Accessibility service (Focus Brick blocker)
   - Usage access
   - Display over other apps
   - Notifications
   - Set as default Home/Launcher
   - (Optional) Device admin (prevents easy uninstall while enabled)
4. Set a PIN.

### WRITE_SECURE_SETTINGS (recommended, super strict)

This lets the app self-heal its Accessibility service if it gets turned off (unless you open the 2-min settings window / emergency exit).

Grant once via ADB:

```bash
adb shell pm grant com.focusbrick android.permission.WRITE_SECURE_SETTINGS
```

Revoke (recovery):

```bash
adb shell pm revoke com.focusbrick android.permission.WRITE_SECURE_SETTINGS
```

The app also shows this command in Settings.

## Safety / recovery

- **Always-allowed baseline:** phone/dialer/system UI/keyboard/permission controller are never blocked.
- **2-min settings window (PIN):** temporarily pauses self-heal so you can change system settings intentionally.
- **Emergency exit (PIN):** turns strict mode off for 5 minutes.
- If you enabled Device Admin, disable it inside the app (or via Settings) before uninstalling.

## Notes

- Personal/hobbyist project. Not designed for Play Store policy compliance.
- Blocking is "soft" enforcement via Accessibility + overlay; with WRITE_SECURE_SETTINGS self-heal and device admin it is much harder to bypass, but not a true OS kiosk without device-owner/lock-task provisioning.
- Sounds in `app/src/main/res/raw/` are small CC-licensed UI sounds downloaded from Google Actions sound library.
- UI ("Quiet Focus"): midnight ink, frosted glass, soft indigo bloom, champagne gold coins; color/typography direction informed by Opal, ScreenZen, HabitKit, Focus Keeper and Forest screenshots, plus design galleries (Screenlane / Godly / Awwwards).
- Bundled fonts from [google/fonts](https://github.com/google/fonts) under the SIL Open Font License 1.1: `Outfit` (variable) and `Instrument Serif` (Regular, Italic).

## Release builds / CI

`.github/workflows/build.yml` builds a **signed release APK** on every push to `main`, on `v*` tags, and manually via **Actions → Build Release APK → Run workflow**.

Signing uses repository secrets (set via `gh secret set` or Settings → Secrets and variables → Actions):

- `RELEASE_KEYSTORE_BASE64` — base64 of the release `.jks` keystore
- `RELEASE_KEYSTORE_PASSWORD` — store password
- `RELEASE_KEY_ALIAS` — key alias
- `RELEASE_KEY_PASSWORD` — key password

The APK is uploaded as the `focus-brick-release` artifact, and on `v*` tags it is attached to a GitHub Release automatically.

Keep the keystore safe: if you lose it, you cannot update the app in-place on devices signed with it (Android requires the same signature for updates).
