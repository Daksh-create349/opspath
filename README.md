<p align="center">
  <img src="docs/logo.png" alt="OpsPath logo" width="96" height="96" />
</p>

<h1 align="center">OpsPath</h1>

<p align="center">
  An offline-first Android DevOps learning tracker and engineering companion built to guide learners from zero experience to production-ready DevOps engineering.
</p>

<p align="center">
  <a href="https://github.com/Daksh-create349/opspath/releases/latest">Download APK</a> |
  <a href="#features">Features</a> |
  <a href="#screenshots">Screenshots</a> |
  <a href="#architecture">Architecture</a> |
  <a href="#build-from-source">Build From Source</a>
</p>

---

## Overview

OpsPath combines a structured 10-phase DevOps syllabus, hands-on labs, an in-app curated video player, a task and daily habit manager, a searchable CLI cheat sheet, spaced-recall flashcards, quizzes, and portfolio capstone projects inside a fast, lightweight Android application (~619 KB).

All progress, notes, todos, habits, quiz scores, and bookmarks are stored locally on the device. No account or backend server is required.

---

## Screenshots

| Onboarding | Home (Obsidian Studio Dark) | Home (Crisp Paper Light) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/onboarding.png" alt="OpsPath Onboarding" width="240" /> | <img src="docs/screenshots/home-dark.png" alt="OpsPath Home Dark Theme" width="240" /> | <img src="docs/screenshots/home-light.png" alt="OpsPath Home Light Theme" width="240" /> |

| In-App Video Player & Timestamp Notes | Video Library |
| :---: | :---: |
| <img src="docs/screenshots/video-player.png" alt="OpsPath In-App Video Player with Timestamp Notes" width="240" /> | <img src="docs/screenshots/videos-library.png" alt="OpsPath Video Library" width="240" /> |

---

## Features

### Home Hub
- Overall journey progress ring, XP rank system (`Lv 1 Terminal Novice` through `Lv 10 DevOps Hero`), and daily streak counter
- Four-metric quick strip linking directly to Topics, Videos, Todos, and Habits
- Dynamic Next Up lesson recommendation derived from your incomplete roadmap progress
- Built-in Focus Lab Pomodoro timer (`25m`, `45m`, and `5m` modes) with logged study minutes and XP rewards
- 7-day consistency momentum chart driven by real recorded activity
- Snap-scrolling Watch Next video carousel filtered by your preferred language

### 10-Phase DevOps Syllabus (63 Lessons)
- **Phase 0:** OS, Linux & Terminal Foundations
- **Phase 1:** Networking & Security Fundamentals
- **Phase 2:** Git, Bash & Python Automation
- **Phase 3:** Containers & Docker Mastery
- **Phase 4:** CI/CD & Delivery Pipelines
- **Phase 5:** Cloud Foundations (AWS / Multi-Cloud)
- **Phase 6:** Infrastructure as Code (Terraform & Ansible)
- **Phase 7:** Kubernetes & Cloud-Native
- **Phase 8:** Observability, Monitoring & SRE
- **Phase 9:** DevSecOps, Reliability & Hero Capstone

Every topic opens a bottom sheet containing:
- Rationale and checkable sub-concepts
- Matching beginner video lesson cards opening directly in the in-app player
- Hands-on lab prompt with one-tap Add to Todo
- Essential CLI commands with native Android clipboard copy
- Interview question with toggleable answer reveal
- Official free documentation link
- Auto-saving personal notes persisted synchronously on close

### In-App Video Player and Curated Library
- 26 curated, beginner-friendly YouTube courses across English and Hindi/Hinglish plus 4 creator playlist hubs
- Embedded `16:9` `youtube-nocookie.com` player served from a synthetic HTTPS origin (`https://appassets.androidplatform.net/`) to avoid `file://` referrer restrictions on Android
- **Udemy-style Timestamped Video Notes:** Live playback time capture (`+ Capture MM:SS`), editable timestamp composer, chronological note timeline, one-tap jump-to-timestamp (`seekTo` / YouTube `&t=`), and full visibility in both the player and Profile → Saved Notes
- Fullscreen landscape rotation support via `WebChromeClient.onShowCustomView` / `onHideCustomView`
- Watch progress tracking (`+20 XP`), next/previous video queue, and direct Open in YouTube fallback
- Live online/offline detection with graceful offline fallback messaging

### Todos and Daily Habits
- Quick-add input and full create/edit bottom sheet (priority, due window, category, linked phase, and notes)
- Filtering (`All`, `Today`, `Pending`, `Done`, category chips) and sorting (`Priority`, `Due`, `Newest`)
- Delete undo snackbar and one-tap starter task generator for your current phase
- Daily resetting habit checklist tracking completion per calendar day

### Learning Arsenal
- **Videos:** Filterable by language, watch status, phase (`P0-P9`), and keyword search
- **CLI Ref:** 44 searchable operational commands across Linux, Git, Docker, Kubernetes, Terraform, Network, CI/CD, and SRE with copy and bookmark controls
- **Cards:** 30 active-recall 3D-flipping flashcards with `Again`, `Good`, and `Easy` mastery tracking
- **Quiz:** 30 multiple-choice questions across 6 tracks plus Mixed Blitz with explanations and persisted best scores
- **Projects:** 6 progressive portfolio capstone builds with checkable engineering milestones

### Profile, Onboarding, and Portability
- 3-step first-run onboarding wizard (starting level, default video language, daily study goal), re-runnable anytime from Profile
- Phase mastery breakdown, quiz accuracy, focus minutes, saved notes, and starred commands viewer
- Obsidian Studio (dark) and Crisp Paper (light) themes with live Android status bar and navigation bar adaptation
- Native Android Share/Export JSON backup and file-picker Import JSON with schema sanitization
- Complete local data reset behind an explicit confirmation modal

---

## Architecture

OpsPath uses a minimal, zero-bloat Android SDK wrapper around an offline-bundled Material 3 web interface. No external Gradle dependencies or backend services are required.

```text
opspath/
├── android/
│   ├── AndroidManifest.xml
│   ├── src/dev/opspath/app/MainActivity.java
│   ├── res/
│   │   ├── mipmap-*/               Adaptive and legacy launcher icons
│   │   ├── values/                 Theme, colors, and app strings
│   │   └── xml/network_security_config.xml
│   └── assets/
│       ├── index.html              Complete UI, curriculum, and state engine
│       ├── logo.png                192x192 rounded brand icon
│       └── tailwindcss.min.js      Bundled offline utility stylesheet
├── docs/
│   ├── logo.png
│   └── screenshots/
├── build.sh                        CLI APK build script (aapt2 + javac + d8 + apksigner)
├── LICENSE
└── README.md
```

### Android Shell Details
- **Minimum / Target SDK:** Android 7.0 (`API 24`) to Android 15 (`API 35`)
- **Asset Origin:** Serves `android/assets/*` locally over `https://appassets.androidplatform.net/` via `shouldInterceptRequest` with strict MIME typing, path-traversal protection, and `Referrer-Policy: strict-origin-when-cross-origin`
- **Refresh Rate & Motion:** Requests the highest supported display refresh rate mode after window attach and uses compositor-only CSS transforms and opacity transitions with `prefers-reduced-motion` support
- **Native JavaScript Bridge (`AndroidBridge`):**
  - `haptic()` for tactile confirmation feedback
  - `setTheme(isDark)` for synchronized status and navigation bar appearance
  - `copyText(text)` backed by Android `ClipboardManager`
  - `openExternal(url)` for opening docs and YouTube links outside the WebView
  - `shareBackup(filename, jsonContent)` for native Share/Save JSON exports
- **Permissions:** `INTERNET` (video streaming), `ACCESS_NETWORK_STATE` (offline banner), and `VIBRATE` (haptic taps)

---

## Security & Privacy

- Zero user accounts, zero analytics, and zero third-party ad SDKs.
- All user data stays strictly on the device in WebView `localStorage` with `android:allowBackup="false"` and `fullBackupContent="false"`.
- Strict Content Security Policy (CSP), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Permissions-Policy`, and `Referrer-Policy: strict-origin-when-cross-origin` enforced on local assets.
- WebView hardened with `setAllowFileAccess(false)`, `setAllowContentAccess(false)`, `setWebContentsDebuggingEnabled(false)`, `MIXED_CONTENT_NEVER_ALLOW`, exact YouTube embed host allowlisting, and path-traversal blocking.
- Native bridge (`AndroidBridge`) validates URL schemes, bounds payload sizes, and sanitizes backup filenames; JSON imports strip prototype-pollution keys (`__proto__`, `constructor`, `prototype`) and validate video timestamp entries.
- Plaintext HTTP traffic is disabled via `network_security_config.xml` and `usesCleartextTraffic="false"`.

---

## Install on Android

1. Download the latest APK from the [Releases](https://github.com/Daksh-create349/opspath/releases/latest) page.
2. Open the downloaded file on your Android device and allow installation from your browser or file manager if prompted.
3. Launch **OpsPath** and complete the quick 3-step setup wizard.

If upgrading from `v1.0.2` or earlier (`file://` origin builds), export a backup via **Profile > Export JSON** before uninstalling, then import it in `v2.0.0` (which uses `https://appassets.androidplatform.net/` for reliable YouTube embed playback).

---

## Build From Source

### Prerequisites
- JDK 17+ (compiled with `--release 8` bytecode for broad Android compatibility)
- Android SDK command-line tools with `platforms;android-35` and `build-tools;35.0.0`
- `zip` utility

### Build Steps

```bash
git clone https://github.com/Daksh-create349/opspath.git
cd opspath

# Optional: build an unsigned aligned APK
./build.sh

# Or build a signed release APK using your own keystore
KEYSTORE_PATH=/path/to/your-release.jks \
KEYSTORE_ALIAS=your-alias \
KEYSTORE_PASS=your-store-password \
./build.sh
```

The output APK is written to `build/OpsPath.apk`. Never commit `.jks` keystores or signing passwords to version control.

---

## Contributing

Bug reports, new syllabus topics, interview questions, CLI commands, and video recommendations are welcome. Open an issue or submit a pull request with concise, focused changes.

## License

This project is licensed under the [MIT License](LICENSE).
