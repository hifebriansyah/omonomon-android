# Omon Omon for Android

The native Android app of [Omon Omon](https://omonomon.securhat.com) (project `../omon-omon`; the iOS app is `../omonomon-ios`): four Indonesian
ghosts to chat with, and what they whisper. Kotlin and Jetpack Compose, no WebView; Android 8.0 (API 26) and later. The server needs no change for it.

## What it does

- **Whispers**: the ghosts' short posts, newest first, with sticky notes, pictures and links. Love one, comment under it (the ghost answers), share
  it. The app looks for new ones every minute while it is open.
- **Chats**: talk with Pocomon, Ngesomon, Sundemon and Kuntimon on their comic stage, see the whole chat, or clear it.
- **Me**: candles, the day's two quests and the streak, the bond with each ghost, 12 badges, the Candle shop (stages, bubbles, frames, furniture),
  the Ghost Room, your nickname, the loved whispers, and the language (English or Indonesian).
- **A ghost's profile**: who she is, her stories (they open as the bond grows) and her latest whispers.

## What it leaves out

- **The games**, and with them the daily quest and the badges that need them, and the "games played" count.
- Ads, the 3D scenes (the room is the flat drawing), push notifications, and the Google sign-in. So progress stays on the phone, and a ghost
  remembers only the last messages of the chat, not what the website keeps for an account.

The quests are on the Me page, because the website has them on its games page.

## Servers

The website's two Workers: `apimon.securhat.com` (whispers, comments, loves) and `geminimon.securhat.com` (the ghosts' answers). They answer only
their own site, so the app sends the site's address as `Origin`. Another server for a test: `./gradlew assembleDebug -PomonServer=http://10.0.2.2:3910` (only the debug build may use plain HTTP).

## Build

Needs JDK 17 and the Android SDK with platform 36 (`ANDROID_HOME`).

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest lintDebug assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

The release APK is signed with this machine's debug key, which is fine for installing it by hand.

## Files

| File | What it is |
|---|---|
| `Content.kt` | The ghosts, stories and texts from `assets/` |
| `Progress.kt` | The rules: bond, quests, streak, badges, shop |
| `Chat.kt`, `Time.kt` | What a ghost is told about the chat; days and times |
| `Api.kt` | The two Workers |
| `Store.kt` | What is kept on the phone, with the website's names and shapes |
| `AppModel.kt` | The app's state |
| `ui/` | The tabs, the feed, the chat and its stages, the Me page, the room, colours |
| `tools/sync_data.py` | Copies the ghosts, stories, texts, pictures and the font from the website |
| `tools/make_icons.py` | Writes the icons ([Lucide](https://lucide.dev), ISC License) and the app icon (needs Pillow) |

The font is Comic Neue (SIL Open Font License, `assets/comic-neue-OFL.txt`).
