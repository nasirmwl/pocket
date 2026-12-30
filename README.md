# Pocket

**A minimal, text-only, keyboard-first home screen (launcher) for Android.**

Pocket replaces your phone's home screen with a black screen showing the time, the date, your battery and a short list of the apps you actually use, written as plain words. Everything else is one swipe and a few letters away. There are no icons, no widgets, no feeds, no wallpaper, no badges and no tracking.

```
              14:07:32
   ────────────────────────────
   tuesday            29 december
   ────────────────────────────
   ♪ some song — some artist
   ────────────────────────────
   ▯ 87%       ☑ 5 · 2       ⊂● vpn


                                  phone —
                                    sms —
                                    web —
```

---

## Table of contents

1. [Why Pocket exists](#why-pocket-exists)
2. [Screenshots](#screenshots)
3. [Features at a glance](#features-at-a-glance)
4. [Requirements](#requirements)
5. [Install](#install)
6. [Make Pocket your home screen](#make-pocket-your-home-screen)
7. [How to use it](#how-to-use-it)
   - [The home screen](#the-home-screen)
   - [Gestures](#gestures)
   - [Searching and opening apps](#searching-and-opening-apps)
   - [Long-press menu: favorites, rename, hide, info, uninstall](#long-press-menu)
   - [Commands you can type](#commands-you-can-type)
   - [Music](#music)
   - [VPN switch](#vpn-switch)
   - [Task count (optional companion app)](#task-count-optional-companion-app)
8. [Configuration](#configuration)
   - [First-run defaults: aliases, favorites, gestures (`defaults.tsv`)](#first-run-defaults-defaultstsv)
   - [Adding music categories](#adding-music-categories)
   - [Pointing the VPN switch at your profile](#pointing-the-vpn-switch-at-your-profile)
   - [Changing colours and sizes](#changing-colours-and-sizes)
9. [Privacy and permissions](#privacy-and-permissions)
10. [How it works inside](#how-it-works-inside)
11. [Project structure](#project-structure)
12. [Troubleshooting](#troubleshooting)
13. [FAQ](#faq)
14. [Contributing](#contributing)
15. [License](#license)

---

## Why Pocket exists

A normal home screen is designed to be *looked at*: colourful icons, notification badges, widgets, suggestions. Each of those is a small invitation to open something you didn't plan to open. Pocket is designed to be *used*: you unlock the phone, you already know what you want, and you get there in under a second without seeing anything else.

The ideas behind it:

- **Intent over browsing.** You don't scroll through icons hunting for an app. You swipe up and type two or three letters; if only one app matches, it opens by itself, without you pressing anything.
- **Words instead of icons.** App names are shown as plain lower-case text (`google maps` becomes `google-maps`). Without the bright logos, the screen stops pulling at your attention, and you can rename apps to whatever short word you like (`tg`, `mail`, `bank`).
- **Calm by default.** The home screen shows only the time, date, battery and up to 10 pinned apps. Android's own status bar is hidden on the home screen, because Pocket already shows the time and the battery. You can still pull it down from the top edge whenever you want.
- **Fast.** No XML layouts, no image loading, no animations, no network on startup. Pocket opens instantly when you press Home.
- **Power-user shortcuts in the same search box.** A calculator, quick links to system settings, web searches, a flashlight toggle and a music player all live behind the same text field. You never have to leave the keyboard.
- **Nothing leaves your phone.** No accounts, analytics, ads, crash reporting or trackers. The only network use is the optional music feature (see [Privacy](#privacy-and-permissions)).
- **Hackable.** About 1,200 lines of plain Kotlin in a handful of files. If you want something different, it's easy to find and change.

Pocket is in the same family as other minimalist launchers (for example Olauncher). It adds exact-match search with auto-open, typed commands, a built-in YouTube-playlist music player, a VPN switch and an optional task count.

---

## Screenshots

Taken on a real phone. The home screen is cropped above the favourites list.

<p align="center">
  <img src="screenshots/home.png" width="270" alt="Home screen: clock, date, battery, task count, VPN switch"><br>
  <sub><b>Home</b> — clock, date, battery, open tasks, VPN switch (favourites sit below)</sub>
</p>

| Alarm command | Timer command | Task command |
|:---:|:---:|:---:|
| <img src="screenshots/alarm.png" width="230" alt="Typing alarm fri 7:30 gym shows a preview row"> | <img src="screenshots/timer.png" width="230" alt="Typing timer 25m tea shows a preview row"> | <img src="screenshots/task.png" width="230" alt="Typing task review slides due:fri shows a preview row"> |
| `alarm fri 7:30 gym` | `timer 25m tea` | `task review slides due:fri` |

| Calculator | Settings shortcut |
|:---:|:---:|
| <img src="screenshots/calc.png" width="230" alt="Typing =2^10*3 shows = 3072"> | <img src="screenshots/settings.png" width="230" alt="Typing >blue shows the bluetooth shortcut"> |
| `=2^10*3` | `>blue` |

The row above the search line is what **Enter** runs.

---

## Features at a glance

| Area | What you get |
|---|---|
| **Clock block** | Big monospaced clock with seconds (digits don't wobble), `weekday ……… day month` on one line, thin divider lines. It sits right under the punch-hole camera on phones that have one. |
| **Status row** | Drawn-in-code battery icon with percentage (animates while charging), optional task count, optional VPN switch. |
| **Hidden status bar** | Android's status bar is hidden on the home screen; swipe from the top edge to peek at it. |
| **Favorites** | Up to 10 pinned apps, always on screen, right-aligned, each followed by a thin dash. |
| **Search** | Swipe up → keyboard opens. Exact (not fuzzy) matching on the name you see. One match → it opens automatically. The best match sits right above the keyboard; **Enter** opens it. |
| **Names** | Every app is shown lower-case with dashes instead of spaces. Rename any app to your own short word. |
| **Long-press menu** | Add/remove favorite · Rename · App info · Uninstall · Hide. |
| **Gestures** | Swipe up = search · swipe down = notifications (or close search) · swipe left / right = open an app of your choice · tap the clock = open an app of your choice (e.g. your alarm clock). |
| **Calculator** | `=12*3+4` or just `12*3+4` → tap the result to copy it. |
| **Settings shortcuts** | `>wifi`, `>bluetooth`, `>flashlight`, `>dnd`, `>battery`, … (full list below). |
| **Web search** | `g …` Google, `yt …` YouTube, `w …` Wikipedia, `maps …` Maps, `play …` Play Store; anything that matches nothing becomes a web search. |
| **Music** | Type a category name to play YouTube playlists in the background, with lock-screen and headphone controls. Add `-s` to shuffle. A now-playing line shows on the home screen: tap = pause/play, long-press = next song. |
| **VPN switch** | Shows whether *any* VPN is connected. Tap to connect/disconnect a strongSwan profile; long-press opens strongSwan. |
| **Task count** | Optional: shows open/due task counts from a companion app, if you have one installed. |

---

## Requirements

- **Android 8.0 (API 26) or newer.** Developed and tested on Android 17 (a recent OnePlus phone); it should work on any phone with a normal Android launcher setting.
- To **build** it yourself: JDK 17 or newer (JDK 21 recommended) and the Android SDK with platform **36**. Android Studio includes both. Gradle is downloaded automatically by the wrapper.

---

## Install

### Option A: build from source (recommended)

```bash
git clone https://github.com/<you>/pocket.git
cd pocket

# Tell Gradle where your Android SDK is (Android Studio does this for you):
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# Optimized build (minified, signed with the standard debug key):
./gradlew assembleRelease
#   -> app/build/outputs/apk/release/app-release.apk

# Or a quick debug build:
./gradlew assembleDebug
#   -> app/build/outputs/apk/debug/app-debug.apk
```

Install it on a phone that has **USB debugging** turned on (Settings → About phone → tap *Build number* 7 times → Developer options → USB debugging):

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

Or in one step: `./gradlew installDebug`.

If Gradle can't find Java, point it at your JDK, e.g. `JAVA_HOME=/path/to/jdk-21 ./gradlew assembleRelease`.

> **About signing:** the release build is signed with the standard Android *debug* key so it builds anywhere with no setup. That's fine for your own phone. If you want to distribute it, create your own keystore (`keytool -genkeypair -v -keystore my.jks -alias pocket -keyalg RSA -keysize 4096 -validity 10000`), add a `signingConfigs { create("release") { … } }` block in `app/build.gradle.kts`, and keep the keystore **out of git** (it's already in `.gitignore`).

### Option B: sideload an APK

If someone gives you a built `app-release.apk`, copy it to the phone and open it. Android will ask you to allow installing from that source (Settings → Apps → Special access → Install unknown apps). Only install APKs from people you trust.

---

## Make Pocket your home screen

Pocket only works as a launcher once Android uses it for the Home button.

**On the phone:** press **Home** after installing. Android usually asks which app to use, so pick **Pocket** → **Always**. If it doesn't ask:

- *Stock Android / Pixel:* **Settings → Apps → Default apps → Home app → Pocket**
- *Samsung:* **Settings → Apps → Choose default apps → Home app → Pocket**
- *OnePlus / Oppo / Realme:* **Settings → Apps → Default apps → Home screen app (Launcher) → Pocket**
- Or type **`>home app`** in Pocket's search to jump straight to that setting.

**With adb (Android 10+):**

```bash
adb shell cmd role add-role-holder android.app.role.HOME app.pocket
```

**To go back** to your old launcher, choose it again in the same setting.

---

## How to use it

### The home screen

From top to bottom:

1. **Clock** (`HH:mm:ss`). Tap it to open the app you assigned to the *clock* gesture (for example your alarm app).
2. **Day and date**: `tuesday` on the left, `29 december` on the right.
3. **Now playing**, only while music is loaded: `♪ title`, or `❚❚ title` when paused. **Tap** = pause/play, **long-press** = next song.
4. **Status row**:
   - **Battery**: an upright battery icon filled to your charge level, plus the percentage. It animates while charging.
   - **Tasks**: only if the companion app is installed (see below).
   - **VPN switch**: only if strongSwan is installed (see below).
5. **Favorites**: your pinned apps, right-aligned, each with a thin dash after it. Tap to open.

### Gestures

| Gesture | Where | What happens |
|---|---|---|
| **Swipe up** | home screen | Opens search and the keyboard |
| **Swipe down** | home screen | Opens the notification shade |
| **Swipe down** | while searching | Closes search and the keyboard |
| **Hide the keyboard** (back / keyboard's own button) | while searching | Closes search |
| **Swipe left** | home screen | Opens the app assigned to `left` |
| **Swipe right** | home screen | Opens the app assigned to `right` |
| **Tap the clock** | home screen | Opens the app assigned to `clock` |
| **Press Home** | anywhere in Pocket | Back to the calm home screen (search closed) |
| **Back** | while searching | Closes search |

Gesture apps come from [`defaults.tsv`](#first-run-defaults-defaultstsv) on first run.

### Searching and opening apps

Swipe up and start typing.

- **Exact matching, not fuzzy.** `tg` matches apps whose shown name *contains* `tg`, nothing else, so you never get surprising results. A space in what you type matches the dash in names (`google m` finds `google-maps`).
- **Ranking:** an exact name beats a name that starts with what you typed, which beats a match at the start of a word, which beats a match anywhere. Apps you open often get a small boost.
- **Auto-open:** as soon as only **one** app matches (and no command matches), it opens. You don't need to press anything.
- **Enter / Go** on the keyboard opens the best result. That's the one at the bottom of the list, right above the keyboard.
- **No match** → the bottom row becomes `search › what you typed`, which opens a web search.
- Search looks at the **name you see**: if you renamed `Telegram` to `tg`, type `tg`, not `telegram`.

### Long-press menu

Long-press any app (in favorites or in search results):

| Item | What it does |
|---|---|
| **Add to favorites / Remove from favorites** | Pins it to the home screen (max 10, in the order you add them) |
| **Rename** | Give it your own short name. **Real name** puts the original back. Names are always shown lower-case with dashes. |
| **App info** | Opens Android's app info page |
| **Uninstall** | Asks Android to uninstall it |
| **Hide** | Removes it from search and favorites. Type `>hidden` to see hidden apps and unhide them. |

### Commands you can type

Commands appear **above** normal app results, in a slightly different colour.

**Calculator**

| You type | You get |
|---|---|
| `=2^10` | `= 1024` |
| `12*3+4` | `= 40` (anything made only of numbers and `+ - * / ^ % ( ) . ,` counts as maths) |
| `=10/3` | `= 3.333333` |

Supports `+ - * / % ^` and parentheses; `,` works as a decimal point. **Tap the result** to copy it.

**Settings shortcuts:** type `>` followed by (part of) a name. `>` alone lists everything.

| Command | Opens |
|---|---|
| `>wifi` | Wi-Fi panel |
| `>internet` | Internet connectivity panel |
| `>bluetooth` | Bluetooth settings |
| `>volume` | Volume panel |
| `>flashlight` | **Toggles the flashlight** on/off |
| `>dnd` | Do Not Disturb settings |
| `>display` | Display settings |
| `>battery` | Battery usage |
| `>location` | Location settings |
| `>apps` | App settings |
| `>developer` | Developer options |
| `>home app` | Default home app setting |
| `>settings` | Android Settings |
| `>hidden` | Lists hidden apps, so you can tap one to unhide it |

**Web**

| Prefix | Searches |
|---|---|
| `g cats` | Google |
| `yt cats` | YouTube |
| `w cats` | Wikipedia |
| `maps cafe` | Your maps app |
| `play notes` | Play Store |
| *(anything with no match)* | Your default web search |

**Music** (see the next section): `lofi`, `lofi -s`, `music`, `stop`.

**Alarms, timers, reminders and tasks** (needs the optional [companion tasks app](#task-count-optional-companion-app))

| You type | You get |
|---|---|
| `alarm 7:30` · `alarm 7pm wake up` · `alarm tomorrow 9:00` · `alarm fri 8:00` | an alarm (tomorrow if that time has already passed today) |
| `timer 10m` · `timer 1h30m tea` · `timer 45` | a timer (a plain number means minutes) |
| `notf 10m drink water` · `notf 14:00 standup` · `remind 2h call back` | a reminder (one notification) |
| `task call bank due:tomorrow project:life +phone pri:H` | a task, with Taskwarrior-style words for project, due date, tags and priority |

A preview row shows exactly what will be created (for example `⏰ 07:30 tomorrow · wake up`); press **Enter** or tap it. Times accept `7`, `7:30`, `7.30`, `7pm`, `7:30am`, `18:45`, optionally after `today`, `tomorrow` or a weekday.

While you are still typing a command word (`tas`, `ala`, `tim`…), Pocket shows the command's hint instead of auto-opening the only matching app.

### Music

Pocket has a small built-in music player for **YouTube playlists**: type a word, music starts, the
screen goes off, it keeps playing. Type `rap`, you get rap; type `lofi`, you get lo-fi. No YouTube app, no video, no ads in between songs, no account.

**Why it is there.** Most music on a phone is "put on that one playlist again". With a normal app
that means: unlock, find the app, wait, search or scroll, tap. In Pocket it is: swipe up, type
`lofi`, Enter. Your playlists stay on YouTube, where you already keep them, and you give each
one a short name such as `rap` or `lofi`.

Out of the box there are no categories. You add your own in
[`MusicCategories.kt`](#adding-music-categories): a **name** plus one or more **playlist ids**.

#### Commands

| You type | What happens |
|---|---|
| `rap` | Plays your `rap` playlist **in order**, and **resumes** where you stopped last time, down to the second. |
| `rap -s` | Plays it **shuffled**, starting fresh. |
| `lofi` | Same for `lofi`: in order, resumes. Great to leave running while you work. |
| `lofi -s` | Lo-fi, shuffled. |
| `lo` | Every category starting with `lo` shows up; tap one or press Enter for the best match |
| `music` | Lists all your categories |
| `stop` | Shows `■ stop music` while something is loaded |

A category can also hold **several playlists** (say, three rap playlists under one `rap`). Then it
always mixes all their songs together, plays a song that is in two playlists only once, and
shuffles.

<p align="center">
  <img src="screenshots/music-rap.png" width="380" alt="Typing rap shows the music row ♪ rap"><br>
  <img src="screenshots/music-lofi.png" width="380" alt="Typing lofi -s shows ♪ lofi · shuffle"><br>
  <sub><code>rap</code> plays in order · <code>lofi -s</code> plays shuffled — press Enter to start</sub>
</p>

#### While it plays

- **Home screen:** a now-playing line appears under the status row: `♪ song title` (or `❚❚ song
  title` when paused). **Tap** = pause / play, **long-press** = next song.
- **Everywhere else:** the normal Android media notification, lock-screen controls, Bluetooth and
  headphone buttons (play/pause, next, previous) all work, because the player is a standard
  Android media session.
- **One player at a time.** Starting a category replaces whatever was playing; music never stacks.
- **Broken songs are skipped.** Deleted, private or region-blocked videos are skipped automatically.
  After 5 failures in a row it stops, which usually means you are offline.
- **Your place is kept.** For in-order categories, the position is saved every 15 seconds and when
  the song changes, so the next `lofi` continues mid-song, even after a reboot.

#### Data and battery

- Audio only, never video: roughly **50–70 MB per hour** on mobile data, a fraction of what the
  YouTube app uses for the same song with video.
- Playlist contents (titles and ids, not audio) are cached for **12 hours**, so starting a category
  again is instant and costs almost no data.
- Stream links are looked up only for the song about to play, and reused for 4 hours.
- Nothing is downloaded for offline listening: it streams.

> YouTube access uses the open-source [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor)
> library (the engine of the NewPipe app). When YouTube changes things, music may stop working until
> that library is updated: bump its version in `app/build.gradle.kts` and rebuild. Respect YouTube's
> terms and the rights of the artists in your country.

### VPN switch

The pill-shaped switch in the status row shows whether **any** VPN on the phone is connected (WireGuard, Proton, strongSwan, a work VPN…). Android reports it, so it is always accurate.

- It is shown only if the **strongSwan** VPN client (`org.strongswan.android`) is installed. Without it, the switch is hidden.
- **Tap**: connects or disconnects *your* strongSwan profile, if you configured its id (see [below](#pointing-the-vpn-switch-at-your-profile)). If you didn't, the tap simply opens strongSwan.
- **Long-press**: opens strongSwan.
- The knob only moves when Android confirms the VPN actually went up or down.

### Task count (optional companion app)

If you also use a companion **tasks app** with the package name `app.taskpocket` (not included in this repository), Pocket shows its open-task count and due-task count (`5 · 2`) in the status row, and tapping the number opens that app.

This is completely optional:

- If no such app is installed, the task count is hidden and nothing happens.
- Pocket reads the counts from the content provider `content://app.taskpocket.counts`: one row with two integer columns, `open` and `due`. It is protected by a **signature** permission, so only apps signed with the **same key** as Pocket can share the data.
- When you press Home, Pocket sends that app an explicit broadcast `app.taskpocket.SYNC` (at most once a minute) so it can refresh in the background.
- The `alarm` / `timer` / `notf` / `task` commands send it an explicit broadcast `app.taskpocket.ADD` to the receiver `app.taskpocket.CommandReceiver`, protected by the same signature permission, with these extras:
  - `type`: `alarm`, `timer`, `notf` or `task`
  - `at`: when to ring, in Unix seconds (alarms, timers, reminders)
  - `msg`: the message (alarms, timers, reminders)
  - `text`: the raw task text, e.g. `call bank due:tomorrow project:life` (tasks)

You can write your own companion app to that contract. Change `TASKPOCKET` in `MainActivity.kt` (and the permission names in the manifest) to use a different package name.

---

## Configuration

Pocket has **no settings screen**, on purpose. Everyday changes (favorites, names, hiding) are made with a long-press. Everything else lives in a few clearly marked places in the source, and you rebuild after editing.

### First-run defaults (`defaults.tsv`)

`app/src/main/assets/defaults.tsv` is read **once**, the very first time Pocket starts. It lets you arrive at a ready-made home screen instead of setting everything up by hand. The format is three columns separated by a single **TAB** character:

```
type<TAB>package/activity<TAB>value
```

| type | 2nd column | 3rd column | Meaning |
|---|---|---|---|
| `alias` | `package/activity` | your name | Show this app under your own name |
| `fav` | `package/activity` | *(empty)* | Pin to the home screen (in file order, max 10) |
| `gesture` | `left`, `right` or `clock` | `package/activity` | Swipe left / swipe right / tap the clock opens this app |

- Lines starting with `#` and empty lines are ignored.
- `package/*` matches any activity of that package, so you usually only need the **package name**.
- Apps that aren't installed are skipped silently.

Example:

```tsv
alias	org.telegram.messenger/*	tg
alias	com.google.android.gm/*	mail
fav	org.telegram.messenger/*	
fav	com.google.android.gm/*	
gesture	left	com.google.android.GoogleCamera/*
gesture	right	com.android.chrome/*
gesture	clock	com.google.android.deskclock/*
```

**Finding package names:**

- `adb shell pm list packages | grep -i telegram`
- or *Settings → Apps → the app → App details* (some phones show it there)
- or let Pocket tell you: every time it loads your apps, it writes a list (`label<TAB>package<TAB>activity`) to its app-specific storage. Get it with
  `adb pull /sdcard/Android/data/app.pocket/files/apps.tsv`

**Already installed?** The file is only read on first start. To apply a new one, either make the change on the phone with a long-press, or reset Pocket (this clears favorites, names, hidden apps and launch counts):

```bash
adb shell pm clear app.pocket
```

### Adding music categories

Edit `app/src/main/java/app/pocket/MusicCategories.kt`:

```kotlin
private val defined = listOf(
    Category("lofi", listOf("PLxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx")),             // one playlist: in order, resumes
    Category("rap", listOf("PLyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyyy")),
    Category("party", listOf("PLaaaaaaaaaaaaaaaa", "PLbbbbbbbbbbbbbbbb")),        // several: mixed + shuffled
)
```

- The **name** is what you type. Keep it short and lower-case.
- A **playlist id** is the part after `list=` in a YouTube playlist link: `https://www.youtube.com/playlist?list=`**`PLxxxxxxxx`**.
- Entries whose ids still start with `YOUR_` (the shipped placeholders) are ignored, so search stays clean until you add real ones.
- Rebuild and reinstall. Type `music` to check your list.

### Pointing the VPN switch at your profile

The switch can connect/disconnect a specific **strongSwan** profile in one tap. Put that profile's id in `local.properties` (which is *not* committed to git), then rebuild:

```properties
vpn.profile=01234567-89ab-cdef-0123-456789abcdef
```

The id is the profile's UUID. If you imported the profile from a `.sswan` file, it's the `"uuid"` field in that file. Without `vpn.profile`, tapping the switch just opens strongSwan. strongSwan may ask you to confirm the first time another app controls it.

The *status* part (on/off) works for any VPN app, whether or not you set this.

To use a different VPN app's open action, change `STRONGSWAN` and `toggleVpn()` in `MainActivity.kt`.

### Changing colours and sizes

All in `app/src/main/java/app/pocket/MainActivity.kt`:

- Colours: `GREY`, `DIM`, `LINE`, `RULE`, `ACCENT` in the `companion object` at the bottom, plus `Color.WHITE` / `Color.BLACK` in `buildUi()`.
- Sizes: `setTextSize(..., 60f)` for the clock, `22f` for day/date, `28f` for the status row, `30f` for app names (`row()`), `20f` for the search box.
- Max favorites: `MAX_FAV` in `Apps.kt`.

---

## Privacy and permissions

Pocket has **no** analytics, ads, accounts, crash reporters or trackers, and it never sends your app list or usage anywhere. App data is excluded from Android backups (`allowBackup="false"`).

| Permission | Why |
|---|---|
| `<queries>` for launchable apps (a package-visibility declaration, not a permission) | To see which apps are installed, so it can list and search them. Every launcher needs this. |
| `EXPAND_STATUS_BAR` | So **swipe down** can open the notification shade |
| `INTERNET` | **Music only**: to read YouTube playlists and stream audio. Nothing else uses the network. |
| `ACCESS_NETWORK_STATE` | To show whether a VPN is connected (the VPN switch) |
| `WAKE_LOCK`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | So music keeps playing with the screen off, with a media notification |
| `app.taskpocket.permission.READ_COUNTS` / `…SYNC` | **Optional** companion integration. These are *signature* permissions, so they're only granted if that app is signed with the same key as Pocket. |

The flashlight toggle uses Android's torch API, which needs **no** camera permission.

What is stored on the phone (in Pocket's private storage, never uploaded):

- favorites, your renamed names, hidden apps, gesture apps, how often you open each app (used for ranking)
- music: where each in-order category stopped; playlist contents cached for 12 hours
- `apps.tsv` (installed app names and packages) in Pocket's app-specific folder, as a convenience for writing `defaults.tsv`

---

## How it works inside

- **One activity, no layouts.** `MainActivity` builds its views in code (TextViews and LinearLayouts on a black FrameLayout). No Fragments, no Compose, no AppCompat: it starts instantly and stays tiny.
- **Launcher plumbing.** The activity has the `HOME` intent filter, `singleTask`, no preview window and no animations, so pressing Home shows it immediately. `onNewIntent` (Home pressed while already in front) closes search.
- **Insets.** It draws edge to edge. The top padding is the bottom of the **punch-hole camera** (from the display cutout), so the clock sits just under it. The status bar is hidden with `WindowInsetsController` and can be swiped in temporarily.
- **Apps** (`Apps.kt`). `AppStore` queries all `MAIN/LAUNCHER` activities, applies aliases, and keeps favorites, hidden apps, gesture apps and launch counts in `SharedPreferences`. A package broadcast receiver reloads the list when apps are installed or removed.
- **Search** (`Search.kt`). `score()` is a plain substring ranking on the shown name. `commands()` produces the calculator, settings shortcuts, music and web rows. `Calc` is a tiny recursive-descent parser.
- **Gestures.** A `GestureDetector` on `dispatchTouchEvent` handles flings: vertical for search and notifications, horizontal for the left/right apps.
- **Status row.** The battery, task and switch icons are `Drawable`s drawn in code (`Icons.kt`), sized to the height of the digits and aligned to them. Battery data comes from the sticky `ACTION_BATTERY_CHANGED` broadcast. VPN state comes from a `ConnectivityManager.NetworkCallback` on `TRANSPORT_VPN`.
- **Music** (`Music.kt`, `MusicService.kt`). `Tracks` reads all pages of each playlist through NewPipeExtractor and caches them. Each song becomes a media item with the URI `yt:<videoId>`. A Media3 `ResolvingDataSource` turns that into a real audio-stream URL only when the song is about to play (URLs expire, so they're cached for 4 hours). `MusicService` is a `MediaSessionService` hosting ExoPlayer, which gives you the notification, lock-screen and headset controls. `Music` talks to it through a `MediaController`, and the resume position is saved every 15 seconds.
- **Companion app.** It reads `content://app.taskpocket.counts` with a `ContentObserver` for live updates, and pings `app.taskpocket.SYNC` on Home (throttled to once a minute). Both are wrapped so a missing app is harmless.

---

## Project structure

```
pocket/
├── README.md                     this file
├── LICENSE                       MIT
├── build.gradle.kts              plugin versions (Android Gradle Plugin, Kotlin)
├── settings.gradle.kts           repositories (Google, Maven Central, JitPack for NewPipeExtractor)
├── gradle.properties             Gradle/AndroidX flags
├── gradlew, gradlew.bat, gradle/ Gradle wrapper (downloads the right Gradle for you)
└── app/
    ├── build.gradle.kts          SDK levels, release build, dependencies, reads vpn.profile from local.properties
    ├── proguard-rules.pro        R8 rules for the release build
    └── src/main/
        ├── AndroidManifest.xml   HOME activity, music service, permissions (see Privacy)
        ├── assets/defaults.tsv   first-run aliases / favorites / gestures (example content)
        ├── res/values/styles.xml black theme, no preview window, no animations
        └── java/app/pocket/
            ├── MainActivity.kt   the whole UI: clock block, status row, favorites, search, gestures,
            │                     long-press menu, VPN switch, companion task count, helpers
            ├── Apps.kt           AppStore: installed apps, aliases, favorites, hidden, gestures, launch counts
            ├── Search.kt         ranking, typed commands (calculator, >settings, music, web), Calc parser
            ├── Quick.kt          alarm / timer / notf / task commands: time and duration parsing, preview rows
            ├── Icons.kt          battery / task / switch icons drawn in code
            ├── Music.kt          music control, playlist loading + cache, resume, NewPipe HTTP downloader
            ├── MusicService.kt   background player (Media3 ExoPlayer + MediaSession)
            └── MusicCategories.kt  YOUR music categories (placeholders shipped)
```

---

## Troubleshooting

**Home button still opens my old launcher.**
Set Pocket as the default home app (see [Make Pocket your home screen](#make-pocket-your-home-screen)), or type `>home app`.

**Swipe down doesn't open notifications.**
A few phone makers block apps from opening the shade. Swipe down from the very top edge instead, which always works.

**The keyboard doesn't appear when I swipe up.**
Swipe a bit longer and faster, starting from the middle of the screen. Some keyboards need *"show keyboard automatically"*-type settings enabled.

**An app is missing from search.**
You may have hidden it: type `>hidden` and tap it to unhide. Also remember that search matches the name you *see*, so if you renamed it, search for the new name.

**Typing two letters opened an app I didn't want.**
That's auto-open: only one app matched. Rename apps so the ones you care about have distinct short names, or type more slowly and read the list.

**Music: "no songs" / "Can't load …".**
Check that you added real playlist ids (not the `YOUR_…` placeholders) and that the playlist is public or unlisted, not private. "YouTube rate limit" means wait a while. If it suddenly stops working for every playlist, YouTube probably changed something: update NewPipeExtractor in `app/build.gradle.kts`.

**Music stops when the screen is off.**
Your phone's battery saver is killing it. Allow Pocket to run in the background: *Settings → Apps → Pocket → Battery → Unrestricted* (the name varies by maker).

**The VPN switch is missing.**
strongSwan isn't installed. The switch only appears when it is.

**Tapping the VPN switch only opens strongSwan.**
You haven't set `vpn.profile` in `local.properties` (see [above](#pointing-the-vpn-switch-at-your-profile)), or the id is wrong.

**I changed `defaults.tsv` but nothing happened.**
It's only read on the first start. Use a long-press on the phone, or reset with `adb shell pm clear app.pocket`.

**Build fails with "SDK location not found".**
Create `local.properties` with `sdk.dir=/path/to/Android/Sdk`.

**Build fails with a Java version error.**
Use JDK 17 or newer: `JAVA_HOME=/path/to/jdk ./gradlew assembleRelease`.

---

## FAQ

**Why no icons?** Icons are designed to grab attention. Text is calmer and faster to scan once you know your own short names. That's the whole point of Pocket.

**Why no widgets, wallpaper or app drawer?** Same reason. The search box *is* the app drawer: swipe up and type.

**Why is the screen pure black?** It's restful, and on OLED screens black pixels are off, which saves battery.

**Does it collect any data?** No. See [Privacy](#privacy-and-permissions).

**Can I use it in landscape / on a tablet?** It's locked to portrait and designed for phones. It will run on tablets, but it isn't tuned for them.

**Can I change the font, colours or sizes?** Yes, by editing a few constants (see [Changing colours and sizes](#changing-colours-and-sizes)) and rebuilding.

**Is the music feature legal?** It plays public YouTube content without downloading it. Whether that's allowed depends on YouTube's terms and your country. It's optional: if you don't add categories, Pocket never touches the network.

**What's `app.taskpocket`?** An optional companion tasks app that this launcher can show counts from. It isn't part of this repository, and Pocket works perfectly without it.

---

## Contributing

Issues and pull requests are welcome. Please keep the spirit of the project: small, fast, text-only, no tracking, no new heavy dependencies. Run `./gradlew assembleRelease` before sending a change.

---

## License

[MIT](LICENSE) © 2026 Pocket contributors
