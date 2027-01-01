<div align="center">

# 🎵 MoodMark

### Music that stays with your life.

An offline Android music player that remembers the moments inside your songs.

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Works offline](https://img.shields.io/badge/Works-offline-9B6CFF?style=for-the-badge)

[![Android CI](https://github.com/Abhaykrishna003/MoodMark/actions/workflows/android.yml/badge.svg)](https://github.com/Abhaykrishna003/MoodMark/actions/workflows/android.yml)

[Screenshots](#-screenshots) · [Features](#-features) · [Architecture](#-architecture) · [Build](#-build) · [Roadmap](#-roadmap)

</div>

---

## 💜 Why MoodMark?

Most players remember *which* song you played. MoodMark also lets you mark *the point in the song* that matters and write down why.

---

## 📸 Screenshots

<div align="center">
<table>
<tr>
<td align="center"><img src="docs/screenshots/moodmark-home.jpg" width="230" alt="Home screen"/><br/><b>Home</b></td>
<td align="center"><img src="docs/screenshots/moodmark-library.jpg" width="230" alt="Library screen"/><br/><b>Library</b></td>
<td align="center"><img src="docs/screenshots/moodmark-now-playing.jpg" width="230" alt="Now Playing screen"/><br/><b>Now Playing</b></td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/moodmark-playlist.jpg" width="230" alt="Playlists screen"/><br/><b>Playlists</b></td>
<td align="center"><img src="docs/screenshots/moodmark-moments.jpg" width="230" alt="Moments screen"/><br/><b>Moments</b></td>
<td align="center"><img src="docs/screenshots/moodmark-themes.jpg" width="230" alt="Themes screen"/><br/><b>Themes</b></td>
</tr>
</table>
</div>

---

## ✨ Features

| | Feature | What it does |
|---|---|---|
| 📖 | **Moments** | Bookmark a point in a song, add a note, and relink the file if it moves |
| 🎧 | **Playback** | Background playback, shuffle, repeat and Play Next |
| ⏱️ | **Time-Fit** | Build a queue around the time you have |
| 📑 | **Playlists and queue** | Create playlists and drag to reorder |
| 📊 | **Listening history** | Track actual listening time, grouped by date |
| 🚫 | **Not Now / Never** | Keep songs out of automatic queues |
| 🎶 | **Music Only** | Filter out voice notes and recordings, with manual overrides |
| 💾 | **Backup and restore** | Export Moments, favourites, playlists and history to a file |
| 🎨 | **Themes** | Aura Violet, Ocean Blue, Forest Green, Rose and Sunset |

### 📊 Listening Insights Dashboard
- **Rolling Period Filters**: Analyze listening habits across **7 Days**, **30 Days**, **6 Months**, **1 Year**, and **All Time**.
- **Overview Statistics**: Track total listening duration, recorded sessions count, and unique songs discovered.
- **Top Rankings & Charts**: View Top 5 Songs, Top Artists, and a dynamic 7-day/period listening activity bar chart.
- **Mood Distribution**: Monitor emotional connection to music through aggregated *Lifts Me* and *Calms Me* moment metrics.

### 📑 Playlists & Queue Management
- **Custom Playlists**: Create, rename, and delete playlists effortlessly.
- **Manual Drag-and-Drop Reordering**: Persistent manual song ordering within playlists and queues backed by Room database storage.

### 📖 MoodMark Moments (Musical Journal)
- **Memory Capture**: Bookmark meaningful portions of any track instantly while listening, backed by Room database storage.
- **Personal Notes & Mood Tags**: Attach persistent journal notes and session mood tags (*Lifts Me*, *Calms Me*) to timestamps.
- **SAF Audio Relinking**: Relink moved or external audio files securely using Android's Storage Access Framework.

### 🎧 Listening History & Intelligent Song Blocking
- **Listening Statistics**: Session counts, total listening duration, and unique song tracking.
- **Chronological Grouping**: Clean history logs grouped by date (*Today, Yesterday*) with completion status indicators and direct history playback.
- **Not Now / Never**: Temporarily exclude unwanted tracks from automatic queues for 24 hours, or permanently block specific tracks.

---

## 🏗 Architecture

```mermaid
flowchart TD
    UI[Jetpack Compose screens] --> PM[MusicPlayerManager]
    UI --> REPO[Repositories]
    PM --> QM[QueueManager]
    PM -->|MediaController| PS[PlaybackService]
    PS --> EXO[Media3 ExoPlayer]
    PS --> PT[PlaybackTracker]
    PT --> REPO
    REPO --> DB[(Room database)]
    REPO --> MS[MediaStore]
```

**Stack:** Kotlin, Jetpack Compose, Material 3, Media3, Room, Coroutines and Flow.

---

## 🔒 Privacy & Offline-First Approach
- **100% Local Storage**: All music playback, history, moments, and playlists remain securely on your device using Android Room Database.
- **No Telemetry or Tracking**: MoodMark contains no analytics tracking, cloud data harvesting, or ad networks. Your musical memories are strictly private.

---

## 🚀 Build

Needs a recent Android Studio that supports Android Gradle Plugin 9.5+.

```bash
git clone https://github.com/Abhaykrishna003/MoodMark.git
cd MoodMark
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

---

## 🗺 Roadmap

See [ROADMAP.md](ROADMAP.md) for upcoming milestones and planned version expansions.

---

## 👤 Author & License

Built by [Abhaykrishna](https://github.com/Abhaykrishna003). This project is prepared for public release and personal use.
