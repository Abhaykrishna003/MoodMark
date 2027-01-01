package com.abhaykrishna.moodmark.playback

import android.net.Uri
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.abhaykrishna.moodmark.data.model.Song
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SongResolutionTest {

    private lateinit var queueManager: QueueManager<QueueItem<Song>>
    private lateinit var playerManager: MusicPlayerManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        queueManager = QueueManager()
        playerManager = MusicPlayerManager(context, queueManager)
    }

    @Test
    fun testResolveCurrentSongFromMediaItemNormalQueue() {
        // Production method invoked: MusicPlayerManager.resolveCurrentSongFromMediaItem()
        // Behavior verified: Resolves normal queue items matching entryId, returning accurate song metadata and albumArtUri.
        val song = Song(
            id = 42L,
            title = "Test Song",
            artist = "Test Artist",
            album = "Test Album",
            albumId = 100L,
            duration = 200_000L,
            uri = Uri.parse("content://media/external/audio/media/42"),
            isMusic = true
        )
        val queueItem = QueueItem(entryId = "entry_42", item = song)
        queueManager.setQueue(listOf(queueItem), 0)

        val mediaItem = MediaItem.Builder()
            .setMediaId("entry_42")
            .build()

        val resolved = playerManager.resolveCurrentSongFromMediaItem(mediaItem)
        assertNotNull(resolved)
        assertEquals(42L, resolved?.id)
        assertEquals("Test Song", resolved?.title)
        assertEquals("Test Artist", resolved?.artist)
        assertEquals("Test Album", resolved?.album)
        assertEquals(100L, resolved?.albumId)
        assertEquals(200_000L, resolved?.duration)
        assertTrue(resolved?.isMusic == true)
        assertEquals("content://media/external/audio/albumart/100", resolved?.albumArtUri.toString())
    }

    @Test
    fun testResolveCurrentSongFromMediaItemAdHocMoment() {
        // Production method invoked: MusicPlayerManager.resolveCurrentSongFromMediaItem()
        // Behavior verified: Successfully resolves ad-hoc Moment MediaItems using exact metadata extras without silent defaults.
        val extras = Bundle().apply {
            putLong("song_id", 99L)
            putString("song_title", "Hope")
            putString("song_artist", "XXXTentacion")
            putString("song_album", "? (Deluxe)")
            putLong("song_album_id", 555L)
            putString("song_uri", "content://media/external/audio/media/99")
            putLong("song_duration", 120_000L)
            putBoolean("song_is_music", true)
            putBoolean("is_ad_hoc_moment", true)
        }

        val mediaItem = MediaItem.Builder()
            .setMediaId("ad_hoc_123")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Hope")
                    .setArtist("XXXTentacion")
                    .setExtras(extras)
                    .build()
            )
            .build()

        val resolved = playerManager.resolveCurrentSongFromMediaItem(mediaItem)
        assertNotNull(resolved)
        assertEquals(99L, resolved?.id)
        assertEquals("Hope", resolved?.title)
        assertEquals("XXXTentacion", resolved?.artist)
        assertEquals("? (Deluxe)", resolved?.album)
        assertEquals(555L, resolved?.albumId)
        assertEquals(120_000L, resolved?.duration)
        assertTrue(resolved?.isMusic == true)
        assertEquals("content://media/external/audio/albumart/555", resolved?.albumArtUri.toString())
    }

    @Test
    fun testArtworkUriPreservationCustomArtwork() {
        // Production method invoked: MusicPlayerManager.resolveCurrentSongFromMediaItem()
        // Behavior verified: Preserves actual custom artwork URI when it differs from the URI derived from albumId.
        val customArtUri = Uri.parse("content://custom/artwork/path/999")
        val extras = Bundle().apply {
            putLong("song_id", 99L)
            putString("song_title", "Hope")
            putString("song_artist", "XXXTentacion")
            putLong("song_album_id", 555L)
            putString("song_uri", "content://media/external/audio/media/99")
            putBoolean("song_is_music", true)
            putBoolean("is_ad_hoc_moment", true)
        }

        val mediaItem = MediaItem.Builder()
            .setMediaId("ad_hoc_custom_art")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Hope")
                    .setArtist("XXXTentacion")
                    .setArtworkUri(customArtUri)
                    .setExtras(extras)
                    .build()
            )
            .build()

        val resolved = playerManager.resolveCurrentSongFromMediaItem(mediaItem)
        assertNotNull(resolved)
        assertEquals(customArtUri, resolved?.albumArtUri)
    }

    @Test
    fun testExplicitTrueFalseAndMissingClassificationMetadata() {
        // Production method invoked: MusicPlayerManager.resolveCurrentSongFromMediaItem()
        // Behavior verified: Explicit true resolves to isMusic=true, explicit false resolves to isMusic=false, and missing classification returns null safely.

        // 1. Explicit True
        val extrasTrue = Bundle().apply {
            putLong("song_id", 1L)
            putString("song_title", "Song 1")
            putString("song_artist", "Artist")
            putString("song_uri", "content://1")
            putBoolean("song_is_music", true)
            putBoolean("is_ad_hoc_moment", true)
        }
        val resolvedTrue = playerManager.resolveCurrentSongFromMediaItem(
            MediaItem.Builder().setMediaId("a").setMediaMetadata(MediaMetadata.Builder().setExtras(extrasTrue).build()).build()
        )
        assertNotNull(resolvedTrue)
        assertEquals(true, resolvedTrue?.isMusic)

        // 2. Explicit False
        val extrasFalse = Bundle().apply {
            putLong("song_id", 2L)
            putString("song_title", "Song 2")
            putString("song_artist", "Artist")
            putString("song_uri", "content://2")
            putBoolean("song_is_music", false)
            putBoolean("is_ad_hoc_moment", true)
        }
        val resolvedFalse = playerManager.resolveCurrentSongFromMediaItem(
            MediaItem.Builder().setMediaId("b").setMediaMetadata(MediaMetadata.Builder().setExtras(extrasFalse).build()).build()
        )
        assertNotNull(resolvedFalse)
        assertEquals(false, resolvedFalse?.isMusic)

        // 3. Missing classification metadata returns null safely
        val extrasMissing = Bundle().apply {
            putLong("song_id", 3L)
            putString("song_title", "Unknown Track")
            putString("song_artist", "Unknown")
            putString("song_uri", "content://3")
            // song_is_music extra omitted
            putBoolean("is_ad_hoc_moment", true)
        }
        val resolvedMissing = playerManager.resolveCurrentSongFromMediaItem(
            MediaItem.Builder().setMediaId("c").setMediaMetadata(MediaMetadata.Builder().setExtras(extrasMissing).build()).build()
        )
        assertNull("Missing classification metadata must return null safely without inventing classification", resolvedMissing)
    }

    @Test
    fun testQueuePreservationTwoEntriesCurrentIndexUnchanged() {
        // Production method invoked: MusicPlayerManager.resolveCurrentSongFromMediaItem()
        // Behavior verified: Resolving an ad-hoc Moment with two queue entries preserves both entry IDs in order, queue size 2, current index, and current song.
        val song1 = Song(
            id = 1L, title = "Song One", artist = "A", duration = 150_000L, uri = Uri.parse("content://1"), isMusic = true
        )
        val song2 = Song(
            id = 2L, title = "Song Two", artist = "B", duration = 180_000L, uri = Uri.parse("content://2"), isMusic = true
        )
        val item1 = QueueItem(entryId = "e1", item = song1)
        val item2 = QueueItem(entryId = "e2", item = song2)

        queueManager.setQueue(listOf(item1, item2), 1)
        assertEquals(2, queueManager.size())
        assertEquals(1, queueManager.getCurrentIndex())
        assertEquals("Song Two", queueManager.getCurrentItem()?.item?.title)

        val extras = Bundle().apply {
            putLong("song_id", 99L)
            putString("song_title", "Moment")
            putString("song_artist", "Artist")
            putString("song_uri", "content://99")
            putBoolean("song_is_music", true)
            putBoolean("is_ad_hoc_moment", true)
        }
        val mediaItem = MediaItem.Builder()
            .setMediaId("ad_hoc")
            .setMediaMetadata(MediaMetadata.Builder().setExtras(extras).build())
            .build()

        val resolved = playerManager.resolveCurrentSongFromMediaItem(mediaItem)
        assertNotNull(resolved)

        assertEquals(2, queueManager.size())
        assertEquals("e1", queueManager.getQueue()[0].entryId)
        assertEquals("e2", queueManager.getQueue()[1].entryId)
        assertEquals(1, queueManager.getCurrentIndex())
        assertEquals("Song Two", queueManager.getCurrentItem()?.item?.title)
    }
}
