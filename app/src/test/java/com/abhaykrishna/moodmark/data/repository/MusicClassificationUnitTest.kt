package com.abhaykrishna.moodmark.data.repository

import org.junit.Assert.*
import org.junit.Test

class MusicClassificationUnitTest {

    @Test
    fun testWhatsAppVoiceRecordingsWithAndWithoutExtensionClassifiedAsNonMusic() {
        val filenames = listOf(
            "AUD-20261219-WA0027.opus",
            "AUD-20261219-WA0027",
            "AUD-20261216-WA0048.mp3",
            "AUD-20261210-WA0034",
            "PTT-20261210-WA0034.ogg",
            "PTT-20261208-WA0020"
        )

        for (filename in filenames) {
            val result = MusicClassifier.isGenuineMusic(
                title = filename.substringBefore("."),
                artist = "Unknown Artist",
                album = "Unknown Album",
                displayName = filename,
                mimeType = "audio/ogg",
                relativePath = "WhatsApp/Media/WhatsApp Audio/",
                dataUriPath = "/storage/emulated/0/WhatsApp/Media/WhatsApp Audio/$filename",
                isMusicFlag = true,
                duration = 8000L,
                manualOverride = null
            )
            assertFalse("Filename $filename should be classified as non-music", result)
        }
    }

    @Test
    fun testNormalMusicFilesClassifiedAsMusic() {
        val result = MusicClassifier.isGenuineMusic(
            title = "Bohemian Rhapsody",
            artist = "Queen",
            album = "A Night at the Opera",
            displayName = "bohemian_rhapsody.mp3",
            mimeType = "audio/mpeg",
            relativePath = "Music/Queen/",
            dataUriPath = "/storage/emulated/0/Music/Queen/bohemian_rhapsody.mp3",
            isMusicFlag = true,
            duration = 354000L,
            manualOverride = null
        )
        assertTrue(result)
    }

    @Test
    fun testMusicWithMissingArtistClassifiedAsMusic() {
        val result = MusicClassifier.isGenuineMusic(
            title = "Indie Track 1",
            artist = "Unknown Artist",
            album = "Unknown Album",
            displayName = "indie_track_1.mp3",
            mimeType = "audio/mpeg",
            relativePath = "Music/",
            dataUriPath = "/storage/emulated/0/Music/indie_track_1.mp3",
            isMusicFlag = true,
            duration = 210000L,
            manualOverride = null
        )
        assertTrue(result)
    }

    @Test
    fun testShortLegitimateMusicClassifiedAsMusic() {
        val result = MusicClassifier.isGenuineMusic(
            title = "Short Interlude",
            artist = "Artist",
            album = "Album",
            displayName = "short_interlude.mp3",
            mimeType = "audio/mpeg",
            relativePath = "Music/",
            dataUriPath = "/storage/emulated/0/Music/short_interlude.mp3",
            isMusicFlag = true,
            duration = 45000L, // 45 seconds, valid music track
            manualOverride = null
        )
        assertTrue(result)
    }

    @Test
    fun testManualOverridesAndReset() {
        // Manual Music override (true)
        val forcedMusic = MusicClassifier.isGenuineMusic(
            title = "AUD-20261219-WA0027",
            artist = "Unknown",
            album = "Unknown",
            displayName = "AUD-20261219-WA0027.opus",
            mimeType = "audio/ogg",
            relativePath = "WhatsApp/",
            dataUriPath = "",
            isMusicFlag = true,
            duration = 5000L,
            manualOverride = true
        )
        assertTrue(forcedMusic)

        // Manual Not Music override (false)
        val forcedNonMusic = MusicClassifier.isGenuineMusic(
            title = "Bohemian Rhapsody",
            artist = "Queen",
            album = "Opera",
            displayName = "song.mp3",
            mimeType = "audio/mpeg",
            relativePath = "Music/",
            dataUriPath = "",
            isMusicFlag = true,
            duration = 300000L,
            manualOverride = false
        )
        assertFalse(forcedNonMusic)

        // Reset to automatic (null override -> evaluates regular rules)
        val resetToAuto = MusicClassifier.isGenuineMusic(
            title = "Bohemian Rhapsody",
            artist = "Queen",
            album = "Opera",
            displayName = "song.mp3",
            mimeType = "audio/mpeg",
            relativePath = "Music/",
            dataUriPath = "",
            isMusicFlag = true,
            duration = 300000L,
            manualOverride = null
        )
        assertTrue(resetToAuto)
    }
}
