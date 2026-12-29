<div align="center">

<img src="assets/AmriGO_AUMS_Portal_Banner.png" alt="AmriGO: AUMS portal, natively" width="100%">

# AmriGO

**A fast, native Android app for the Amrita AUMS portal, built for students.**

Attendance, marks, grades and course work, without the WebView.

[![Release](https://img.shields.io/github/v/release/Sehil2006/AmriGO)](https://github.com/Sehil2006/AmriGO/releases)
[![Downloads](https://img.shields.io/github/downloads/Sehil2006/AmriGO/total)](https://github.com/Sehil2006/AmriGO/releases)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)

### [Download the latest APK](https://github.com/Sehil2006/AmriGO/releases/latest)

</div>

> [!IMPORTANT]
> **Unofficial app.** AmriGO is not affiliated with or endorsed by Amrita Vishwa
> Vidyapeetham. It uses no official Amrita branding or logo.

> [!WARNING]
> **Testing phase, Amritapuri only.** AmriGO is currently in testing. It only
> supports the AUMS portal for Amritapuri campus students for now.

## Features

- **Secure auto-login**, encrypted with Android Keystore (AES-256-GCM)
- **Home dashboard**: student header, attendance overview, pending assignments, latest updates, and pull-to-refresh
- **Attendance** for published semesters, with a per-course breakdown and low-attendance warnings
- **Marks and Grades** by semester, including the portal's View Grades report, SGPA/CGPA tiles, and a course-credits editor
- **Sites** grouped by academic term and course site
- **Resources**: browse folders, preview and download files to `Download/AUMS/<course code>/` or a folder you choose
- **Assignments**: view details and attachments, tap links in instructions, submit text or files
- **Pending attachments**: rename, convert DOCX/PPTX to PDF on-device, preview, or remove before submitting
- **Sites extras**: an accent dot for incomplete assignments, with dotted courses sorted first
- **Tab dots**: pill notification dots for Sites, Attendance, and Marks from cached data
- **Animated launch splash**: black background with a white logo reveal, followed by a smooth fade into the app
- **Smooth pill switching** and tap-to-top scrolling across Home, Attendance, Marks/Grades, and Sites
- **Instant loading** from the local cache, refreshed in the background
- **Offline startup**: stay signed in and see cached attendance, marks, grades, Sites, and Home data without a network

## Screens

| Screen | What you see |
|---|---|
| **Home** | Overview, attendance ring, pending assignments, latest updates |
| **Attendance** | Semester pills, severity ring, course cards |
| **Marks & Grades** | Marks / Grades toggle, compare, credits editor |
| **Sites** | Terms, course sites, resources, assignments |

<p align="center">
  <img src="assets/screenshots/home.jpg" width="19%" alt="Home">
  <img src="assets/screenshots/home_1.jpg" width="19%" alt="Home offline">
  <img src="assets/screenshots/attendance.jpg" width="19%" alt="Attendance">
  <img src="assets/screenshots/marks.png" width="19%" alt="Marks and Grades">
  <img src="assets/screenshots/sites.png" width="19%" alt="Sites">
</p>

## Get Started

1. Download the APK from [Releases](https://github.com/Sehil2006/AmriGO/releases/latest).
2. Install it on a phone running Android 8.0 or newer.
3. Sign in with your AUMS student account.

Current version: `0.7.2`. If your installed version has no in-app updater,
install the latest APK manually once. Later releases appear in the app.

## Privacy and Security

- HTTPS-only portal links; cleartext traffic is disabled
- `FLAG_SECURE` on the Marks section (Marks, Grades and Course credits)
- Credentials and cookies encrypted using the Android Keystore (AES-256-GCM)
- App backups and device-to-device transfer disabled for app data
- Logout clears the cache, saved credentials, cookies, tab-dot state, and preview files
- In-app update APKs are checked against the GitHub release asset SHA-256 digest before installation, and GitHub asset URLs are restricted to HTTPS GitHub hosts
- DOCX/PPTX conversion rejects XML DOCTYPE/ENTITY declarations and oversized archive entries
- No WebView, no backend server, and no secrets in the repository
- No sensitive data is written to logs

## How It Works

```mermaid
flowchart LR
    UI[Compose UI] <--> R[Repository]
    R <--> C[(Room cache)]
    R <--> API[OkHttp API layer]
    API <--> P[AUMS portal]
    K[Android Keystore] -. credentials + cookies .-> API
```

Cached data appears first, then refreshes. All portal URLs and HTML parsing stay
in `data/`, so portal changes are easy to fix.

**Built with:** Kotlin, Jetpack Compose (Material 3), OkHttp, Coroutines + Flow,
Room (v10), Jsoup.

**Not in scope:** notifications, iOS, timetable, fee details.

## For Developers

<details>
<summary><b>Build from source</b></summary>

Toolchain: JDK 17+, Android SDK (platform `android-37.1`, build-tools `36.0.0`),
Gradle 9.9.4, AGP 9.5.3, Kotlin/Compose plugin 2.4.21, KSP 2.3.15.

```bash
export JAVA_HOME=/path/to/jdk
export ANDROID_HOME="$HOME/Android/Sdk"

./gradlew testDebugUnitTest assembleDebug lintDebug
./gradlew assembleRelease
```

`local.properties` holds `sdk.dir`. Release signing uses `keystore.properties`
and `keystore/aums-blink-release.jks`. All are gitignored and must never be
committed. Without the signing files, the release APK is unsigned.

In-app updates are configured in `local.properties`:

```properties
updateRepo=Sehil2006/AmriGO
updateToken=<read-only token>
```

`app/build.gradle.kts` adds these to `BuildConfig`. The updater only sees GitHub
releases that include an `.apk` asset. Keep `updateToken` blank when the repo is
public.

</details>

<details>
<summary><b>Project layout</b></summary>

```text
app/
├── schemas/                      Room schemas (v1–v10)
└── src/main/
    ├── java/dev/aums/blink/
    │   ├── MainActivity.kt       Entry point, Compose root, splash host
    │   ├── BlinkApplication.kt   App-wide DB, auth, caches, factories
    │   ├── ui/                   Theme, auth gate, shell, tabs, settings, splash
    │   └── data/
    │       ├── auth/             Login
    │       ├── secure/           Encryption, saved logins, cookies
    │       ├── attendance/       Attendance
    │       ├── marks/            Marks
    │       ├── grades/           Grade report and calculator
    │       ├── sites/            Sites, resources, assignments
    │       ├── home/             Home feed
    │       ├── profile/          Student profile and photo
    │       ├── settings/         Settings
    │       ├── update/           In-app updates
    │       └── cache/            Room database
    └── res/                      Resources, fonts, theme
gradle/libs.versions.toml         Dependency versions
```

</details>

## Docs

- [`agent.md`](agent.md): architecture, portal flow notes, coding rules
- [`logbook.md`](logbook.md): development log
- [`FONT_LICENSES.md`](FONT_LICENSES.md): bundled font licences

## Licence

Bundled fonts use the SIL Open Font License 1.1. See
[`FONT_LICENSES.md`](FONT_LICENSES.md). Material Symbols glyph paths are
Apache-2.0.
