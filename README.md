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

## 🚀 Build

Needs a recent Android Studio that supports Android Gradle Plugin 9.5.

```bash
git clone https://github.com/Abhaykrishna003/MoodMark.git
cd MoodMark
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

## 🗺 Roadmap

- [ ] Keep the queue intact across rotation and app restarts
- [ ] Show the correct song while a Moment plays
- [ ] Audio focus and headphone-disconnect handling
- [ ] Moments with a start and end time
- [ ] Saved mood tags (*Lifts Me*, *Calms Me*)
- [ ] Reliable restore on a different phone

## 👤 Author

Built by [Abhaykrishna](https://github.com/Abhaykrishna003).
