# MoodMark

> *"Music that stays with your life."*

MoodMark is a premium, futuristic offline music player and personal musical memory journal built for Android. Combining dark glassmorphism UI/UX design with robust audio architecture, MoodMark offers an immersive listening experience while empowering you to capture personal memories attached to your favourite tracks.

---

## 📸 App Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center" width="33%">
        <b>Home Dashboard</b><br/><br/>
        <img src="docs/screenshots/moodmark-home.jpg" width="220" alt="Home Dashboard"/>
      </td>
      <td align="center" width="33%">
        <b>Music Library</b><br/><br/>
        <img src="docs/screenshots/moodmark-library.jpg" width="220" alt="Music Library"/>
      </td>
      <td align="center" width="33%">
        <b>Now Playing</b><br/><br/>
        <img src="docs/screenshots/moodmark-now-playing.jpg" width="220" alt="Now Playing"/>
      </td>
    </tr>
    <tr>
      <td align="center" width="33%">
        <b>Playlist Management</b><br/><br/>
        <img src="docs/screenshots/moodmark-playlist.jpg" width="220" alt="Playlist Management"/>
      </td>
      <td align="center" width="33%">
        <b>Moments Journal</b><br/><br/>
        <img src="docs/screenshots/moodmark-moments.jpg" width="220" alt="Moments Journal"/>
      </td>
      <td align="center" width="33%">
        <b>Dynamic Themes</b><br/><br/>
        <img src="docs/screenshots/moodmark-themes.jpg" width="220" alt="Dynamic Themes"/>
      </td>
    </tr>
  </table>
</div>

---

## ✨ Core Features

### 🎧 Immersive Playback
- **Android Jetpack Media3 & ExoPlayer**: High-performance audio playback with seamless background service lifecycle management and system notification controls.
- **Advanced Queue Control**: Shuffle, repeat modes (Off, All, One), **Play Next**, and **Time-Fit** intelligent queue generation.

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

### 📊 Listening History
- **Listening Statistics**: Session counts, total listening duration, and unique song tracking.
- **Chronological Grouping**: Clean history logs grouped by date (*Today, Yesterday*) with completion status indicators and direct history playback.

### 🚫 Intelligent Song Blocking
- **Not Now**: Temporarily exclude unwanted tracks from automatic queues for 24 hours.
- **Never**: Permanently block specific tracks from automatic playback.
- **Blocked Songs Manager**: View and unblock restricted tracks anytime from the More settings screen.

### 🎶 Music Only Filtering
- **Smart Classification**: Automatically distinguishes genuine music tracks from WhatsApp voice notes, recordings, and non-music audio using MediaStore metadata and multi-signal heuristics.
- **Manual Overrides**: Easily mark any track as *Music* or *Not Music* directly from the Library song options menu.

### 🎨 Dynamic Theme System
- Five gorgeous user-selectable color palettes with dark glassmorphism and ambient lighting:
  - **Aura Violet** (Default)
  - **Ocean Blue**
  - **Forest Green**
  - **Rose**
  - **Sunset**

---

## 🔒 Privacy & Offline-First Approach
- **100% Local Storage**: All music playback, history, moments, and playlists remain securely on your device using Android Room Database.
- **No Telemetry or Tracking**: MoodMark contains no analytics tracking, cloud data harvesting, or ad networks. Your musical memories are strictly private.

---

## 🛠️ Technology Stack
- **Language**: Kotlin
- **UI Toolkit**: Jetpack Compose & Material 3
- **Audio Engine**: Android Jetpack Media3 (ExoPlayer) & MediaSession
- **Local Persistence**: Android Room Database & SharedPreferences (Theme/Blocking/Override Preferences)
- **Concurrency**: Kotlin Coroutines & Flow

---

## 🚀 Building & Running
1. Clone the repository:
   ```bash
   git clone https://github.com/Abhaykrishna003/MoodMark.git
   ```
2. Open the project in **Android Studio** (Hedgehog or newer).
3. Sync project with Gradle files.
4. Run debug build or unit tests via Gradle Wrapper:
   ```bash
   ./gradlew assembleDebug
   ./gradlew testDebugUnitTest
   ```

---

## 📦 Project Structure
- `com.abhaykrishna.moodmark.playback`: Audio playback engine, `MusicPlayerManager`, `QueueManager`, and Media3 `PlaybackService`.
- `com.abhaykrishna.moodmark.data`: Room database entities, DAOs, repositories (`MusicRepository`, `PlaylistRepository`, `MomentsRepository`, `HistoryRepository`, `BackupRepository`, `ListeningInsightsRepository`).
- `com.abhaykrishna.moodmark.ui`: Jetpack Compose screens (`HomeScreen`, `LibraryScreen`, `MomentsScreen`, `MoreScreen`, `ListeningInsightsScreen`, `NowPlayingScreen`, `QueueScreen`), navigation, and design system components (`GlassComponents`, `Theme`).

---

## 🚀 Future Roadmap
See [ROADMAP.md](ROADMAP.md) for upcoming milestones and planned version expansions.

---

## 👤 Author
Developed by **Abhay Krishna** ([Abhaykrishna003](https://github.com/Abhaykrishna003)).

---

## 📄 License
This project is prepared for public release and personal use.
