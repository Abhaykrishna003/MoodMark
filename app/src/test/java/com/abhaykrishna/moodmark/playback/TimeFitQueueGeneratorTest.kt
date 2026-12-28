package com.abhaykrishna.moodmark.playback

import org.junit.Assert.*
import org.junit.Test

class TimeFitQueueGeneratorTest {

    private fun dummyItem(id: Long, durationMillis: Long): TimeFitSong {
        return TimeFitSong(
            id = id,
            durationMillis = durationMillis
        )
    }

    @Test
    fun testEmptyLibrary() {
        val result = TimeFitQueueGenerator.generateForItems(emptyList(), 30)
        assertNull(result)
    }

    @Test
    fun testInvalidSongDurations() {
        val items = listOf(
            dummyItem(1, 0L),
            dummyItem(2, -5000L)
        )
        val result = TimeFitQueueGenerator.generateForItems(items, 30)
        assertNull(result)
    }

    @Test
    fun testDuplicateSongIds() {
        val items = listOf(
            dummyItem(1, 5 * 60 * 1000L),
            dummyItem(1, 5 * 60 * 1000L),
            dummyItem(2, 5 * 60 * 1000L)
        )
        // After distinctBy { it.id }, items 1 and 2 remain (5m + 5m = 10m). Target 10m.
        val result = TimeFitQueueGenerator.generateForItems(items, 10)
        assertNotNull(result)
        val ids = result?.items?.map { it.id }
        assertEquals(ids?.distinct()?.size, ids?.size)
    }

    @Test
    fun testSongsExceedingMaxDuration() {
        val items = listOf(
            dummyItem(1, 12 * 60 * 1000L)
        )
        val result = TimeFitQueueGenerator.generateForItems(items, 30)
        assertNull(result)
    }

    @Test
    fun testExactMatchAndMillisecondPrecision() {
        val items = listOf(
            dummyItem(1, 3 * 60 * 1000L + 123L),
            dummyItem(2, 3 * 60 * 1000L + 456L),
            dummyItem(3, 3 * 60 * 1000L + 421L)
        )
        // Sum = 9 minutes + 1,000 ms = 541,000 ms. Target 9m.
        val result = TimeFitQueueGenerator.generateForItems(items, 9)
        assertNotNull(result)
        assertEquals(9 * 60 * 1000L + 1000L, result?.totalDurationMillis)
    }

    @Test
    fun testClosestValidMatchWithinTolerance() {
        val items = listOf(
            dummyItem(1, 4 * 60 * 1000L),
            dummyItem(2, 4 * 60 * 1000L),
            dummyItem(3, 2 * 60 * 1000L)
        )
        // Target 10 mins (8-12 mins). Sum = 10 mins.
        val result = TimeFitQueueGenerator.generateForItems(items, 10)
        assertNotNull(result)
        assertTrue(result?.totalDurationMillis in (8 * 60 * 1000L)..(12 * 60 * 1000L))
    }

    @Test
    fun testNoPossibleValidCombination() {
        val items = listOf(
            dummyItem(1, 2 * 60 * 1000L)
        )
        val result = TimeFitQueueGenerator.generateForItems(items, 15)
        assertNull(result)
    }

    @Test
    fun testMinAndMaxRequestedDurations() {
        val itemsMin = (1..10).map { dummyItem(it.toLong(), 30 * 1000L) }
        val resMin = TimeFitQueueGenerator.generateForItems(itemsMin, 5)
        assertNotNull(resMin)

        val itemsMax = (1..30).map { dummyItem(it.toLong(), 5 * 60 * 1000L) }
        val resMax = TimeFitQueueGenerator.generateForItems(itemsMax, 150)
        assertNotNull(resMax)
    }

    @Test
    fun testGreedyFailureAlternativeValidMatch() {
        // Greedy descending sorting picks 6m, leaving 4m remaining (fails tolerance [8, 12]).
        // DP / subset-sum correctly picks [5m, 5m] = 10m exact match.
        val items = listOf(
            dummyItem(1, 6 * 60 * 1000L),
            dummyItem(2, 5 * 60 * 1000L),
            dummyItem(3, 5 * 60 * 1000L)
        )
        val result = TimeFitQueueGenerator.generateForItems(items, 10)
        assertNotNull(result)
        assertEquals(10 * 60 * 1000L, result?.totalDurationMillis)
        assertEquals(2, result?.items?.size)
    }

    @Test
    fun testExactlyThirtySecondsAccepted() {
        // 5 minutes target = 300,000 ms. Ten 30-second tracks = 300,000 ms.
        val items = (1..10).map { dummyItem(it.toLong(), 30 * 1000L) }
        val result = TimeFitQueueGenerator.generateForItems(items, 5)
        assertNotNull(result)
        assertEquals(5 * 60 * 1000L, result?.totalDurationMillis)
        assertTrue(result?.items?.all { it.durationMillis == 30 * 1000L } == true)
    }

    @Test
    fun testBelowThirtySecondsRejected() {
        val items = listOf(
            dummyItem(1, 29999L),
            dummyItem(2, 1000L)
        )
        val result = TimeFitQueueGenerator.generateForItems(items, 5)
        assertNull(result)
    }

    @Test
    fun testExactlyTenMinutesAccepted() {
        val items = listOf(
            dummyItem(1, 10 * 60 * 1000L)
        )
        val result = TimeFitQueueGenerator.generateForItems(items, 10)
        assertNotNull(result)
        assertEquals(10 * 60 * 1000L, result?.totalDurationMillis)
        assertEquals(1, result?.items?.size)
    }

    @Test
    fun testAboveTenMinutesRejected() {
        val items = listOf(
            dummyItem(1, 10 * 60 * 1000L + 1L)
        )
        val result = TimeFitQueueGenerator.generateForItems(items, 10)
        assertNull(result)
    }

    @Test
    fun testNoValidCombinationAfterFiltering() {
        // Songs are either under 30s or over 10m, so filtering leaves validSongs empty
        val items = listOf(
            dummyItem(1, 15 * 1000L),
            dummyItem(2, 11 * 60 * 1000L)
        )
        val result = TimeFitQueueGenerator.generateForItems(items, 5)
        assertNull(result)
    }
}
