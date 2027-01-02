package com.abhaykrishna.moodmark.data.analytics

import com.abhaykrishna.moodmark.data.local.ListeningHistoryEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.*

class ListeningInsightsCalculatorTest {

    private val utcTimeZone = TimeZone.getTimeZone("UTC")

    // Fixed reference time: 2026-06-15 12:00:00 UTC = 1781524800000L
    private val referenceNowMs = 1781524800000L

    private val calculator = ListeningInsightsCalculator(
        timeProvider = { referenceNowMs },
        timeZone = utcTimeZone
    )

    @Test
    fun testEmptyDataset(): Unit = runBlocking {
        val insights = calculator.calculateInsights(emptyList(), emptyList(), ListeningPeriod.ALL_TIME)
        assertEquals(0L, insights.totalListeningTimeMs)
        assertEquals(0, insights.recordedSessions)
        assertEquals(0, insights.uniqueSongs)
        assertTrue(insights.topSongs.isEmpty())
        assertTrue(insights.mostListenedSongs.isEmpty())
        assertTrue(insights.topArtists.isEmpty())
        assertTrue(insights.dailyActivity.isEmpty())
        assertEquals(2, insights.moodInsights.size)
    }

    @Test
    fun testTotalListeningTimeAndSessionsAndUniqueSongs(): Unit = runBlocking {
        val history = listOf(
            ListeningHistoryEntity(id = 1, songId = 101, songTitle = "Song A", artist = "Artist X", albumId = 1, songUri = "uri:1", duration = 200000, playedAt = referenceNowMs, actualPlayTimeMs = 180000, completedPlay = true),
            ListeningHistoryEntity(id = 2, songId = 101, songTitle = "Song A", artist = "Artist X", albumId = 1, songUri = "uri:1", duration = 200000, playedAt = referenceNowMs - 1000, actualPlayTimeMs = 150000, completedPlay = true),
            ListeningHistoryEntity(id = 3, songId = 102, songTitle = "Song B", artist = "Artist Y", albumId = 2, songUri = "uri:2", duration = 200000, playedAt = referenceNowMs - 2000, actualPlayTimeMs = 200000, completedPlay = true)
        )

        val insights = calculator.calculateInsights(history, emptyList(), ListeningPeriod.ALL_TIME)
        assertEquals(530000L, insights.totalListeningTimeMs)
        assertEquals(3, insights.recordedSessions)
        assertEquals(2, insights.uniqueSongs)
    }

    @Test
    fun testTopSongsVsMostListenedSongsRanking(): Unit = runBlocking {
        val history = listOf(
            ListeningHistoryEntity(id = 1, songId = 101, songTitle = "Song A", artist = "Artist X", albumId = 1, songUri = "u", duration = 15000, playedAt = referenceNowMs, actualPlayTimeMs = 10000, completedPlay = true),
            ListeningHistoryEntity(id = 2, songId = 101, songTitle = "Song A", artist = "Artist X", albumId = 1, songUri = "u", duration = 15000, playedAt = referenceNowMs, actualPlayTimeMs = 10000, completedPlay = true),
            ListeningHistoryEntity(id = 3, songId = 101, songTitle = "Song A", artist = "Artist X", albumId = 1, songUri = "u", duration = 15000, playedAt = referenceNowMs, actualPlayTimeMs = 10000, completedPlay = true),
            ListeningHistoryEntity(id = 4, songId = 102, songTitle = "Song B", artist = "Artist X", albumId = 1, songUri = "u", duration = 120000, playedAt = referenceNowMs, actualPlayTimeMs = 100000, completedPlay = true)
        )

        val insights = calculator.calculateInsights(history, emptyList(), ListeningPeriod.ALL_TIME)
        assertEquals(101L, insights.topSongs[0].songId)
        assertEquals(3, insights.topSongs[0].playCount)

        assertEquals(102L, insights.mostListenedSongs[0].songId)
        assertEquals(100000L, insights.mostListenedSongs[0].totalListeningTimeMs)
    }

    @Test
    fun testSixMonthBoundariesExplicit(): Unit = runBlocking {
        val tz = TimeZone.getTimeZone("UTC")
        val fixedNow = Calendar.getInstance(tz).apply {
            set(2024, Calendar.MARCH, 1, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val calc = ListeningInsightsCalculator(timeProvider = { fixedNow }, timeZone = tz)

        val sixMonthStart = Calendar.getInstance(tz).apply {
            set(2023, Calendar.SEPTEMBER, 1, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val history = listOf(
            ListeningHistoryEntity(id = 1, songId = 1, songTitle = "Before Start", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = sixMonthStart - 1L, actualPlayTimeMs = 1000L, completedPlay = true),
            ListeningHistoryEntity(id = 2, songId = 2, songTitle = "Exact Start", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = sixMonthStart, actualPlayTimeMs = 2000L, completedPlay = true),
            ListeningHistoryEntity(id = 3, songId = 3, songTitle = "Exact End", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = fixedNow, actualPlayTimeMs = 3000L, completedPlay = true)
        )

        val insights = calc.calculateInsights(history, emptyList(), ListeningPeriod.LAST_6_MONTHS)
        assertEquals(1, insights.recordedSessions)
        assertEquals("Exact Start", insights.topSongs[0].title)
    }

    @Test
    fun testOneYearBoundariesExplicit(): Unit = runBlocking {
        val tz = TimeZone.getTimeZone("UTC")
        val fixedNow = Calendar.getInstance(tz).apply {
            set(2024, Calendar.MARCH, 1, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val calc = ListeningInsightsCalculator(timeProvider = { fixedNow }, timeZone = tz)

        val oneYearStart = Calendar.getInstance(tz).apply {
            set(2023, Calendar.MARCH, 1, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val history = listOf(
            ListeningHistoryEntity(id = 1, songId = 1, songTitle = "Before Start", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = oneYearStart - 1L, actualPlayTimeMs = 1000L, completedPlay = true),
            ListeningHistoryEntity(id = 2, songId = 2, songTitle = "Exact Start", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = oneYearStart, actualPlayTimeMs = 2000L, completedPlay = true),
            ListeningHistoryEntity(id = 3, songId = 3, songTitle = "Exact End", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = fixedNow, actualPlayTimeMs = 3000L, completedPlay = true)
        )

        val insights = calc.calculateInsights(history, emptyList(), ListeningPeriod.LAST_1_YEAR)
        assertEquals(1, insights.recordedSessions)
        assertEquals("Exact Start", insights.topSongs[0].title)
    }

    @Test
    fun testFutureRecordExclusion(): Unit = runBlocking {
        val history = listOf(
            ListeningHistoryEntity(id = 1, songId = 1, songTitle = "Future", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = referenceNowMs + 86400000L, actualPlayTimeMs = 5000L, completedPlay = true)
        )
        val insights = calculator.calculateInsights(history, emptyList(), ListeningPeriod.ALL_TIME)
        assertEquals(0, insights.recordedSessions)
    }

    @Test
    fun testAugust31MinusSixMonthsAndFebruary28(): Unit = runBlocking {
        val tz = TimeZone.getTimeZone("UTC")
        val aug31 = Calendar.getInstance(tz).apply {
            set(2023, Calendar.AUGUST, 31, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val augCalc = ListeningInsightsCalculator(timeProvider = { aug31 }, timeZone = tz)

        val feb28Start = Calendar.getInstance(tz).apply {
            set(2023, Calendar.FEBRUARY, 28, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val history = listOf(
            ListeningHistoryEntity(id = 1, songId = 1, songTitle = "Feb 28", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = feb28Start, actualPlayTimeMs = 6000L, completedPlay = true),
            ListeningHistoryEntity(id = 2, songId = 2, songTitle = "Before Feb 28", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = feb28Start - 1L, actualPlayTimeMs = 7000L, completedPlay = true)
        )

        val insights = augCalc.calculateInsights(history, emptyList(), ListeningPeriod.LAST_6_MONTHS)
        assertEquals(1, insights.recordedSessions)
        assertEquals("Feb 28", insights.topSongs[0].title)
    }

    @Test
    fun testLeapYearBehavior(): Unit = runBlocking {
        val tz = TimeZone.getTimeZone("UTC")
        // Reference time: February 29, 2024, 12:00:00.000 UTC
        val leapNow = Calendar.getInstance(tz).apply {
            set(2024, Calendar.FEBRUARY, 29, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Expected one-year start: February 28, 2023, 12:00:00.000 UTC using Calendar.add(Calendar.YEAR, -1)
        val expectedStart = Calendar.getInstance(tz).apply {
            timeInMillis = leapNow
            add(Calendar.YEAR, -1)
        }.timeInMillis

        // Independent explicit timestamp assertions as required by Phase 4.14
        assertEquals(1709208000000L, leapNow)
        assertEquals(1677585600000L, expectedStart)

        val leapCalc = ListeningInsightsCalculator(timeProvider = { leapNow }, timeZone = tz)

        val history = listOf(
            // 1. start - 1ms: excluded
            ListeningHistoryEntity(id = 1, songId = 1, songTitle = "Before Start", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = expectedStart - 1L, actualPlayTimeMs = 1000L, completedPlay = true),
            // 2. start: included
            ListeningHistoryEntity(id = 2, songId = 2, songTitle = "Exact Start", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = expectedStart, actualPlayTimeMs = 2000L, completedPlay = true),
            // 3. now - 1ms: included
            ListeningHistoryEntity(id = 3, songId = 3, songTitle = "Before Now", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = leapNow - 1L, actualPlayTimeMs = 3000L, completedPlay = true),
            // 4. now: excluded
            ListeningHistoryEntity(id = 4, songId = 4, songTitle = "Exact Now", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = leapNow, actualPlayTimeMs = 4000L, completedPlay = true)
        )

        val insights = leapCalc.calculateInsights(history, emptyList(), ListeningPeriod.LAST_1_YEAR)

        assertEquals(2, insights.recordedSessions)
        assertEquals(5000L, insights.totalListeningTimeMs)
    }

    @Test
    fun testExplicitTimezoneComparisonDifference(): Unit = runBlocking {
        val ts = 1781485200000L // 2026-06-15 01:00:00 UTC
        val history = listOf(
            ListeningHistoryEntity(id = 1, songId = 1, songTitle = "S", artist = "A", albumId = 1, songUri = "u", duration = 100, playedAt = ts, actualPlayTimeMs = 1000, completedPlay = true)
        )

        val utcCalc = ListeningInsightsCalculator(timeProvider = { ts + 3600_000L }, timeZone = TimeZone.getTimeZone("UTC"))
        val laCalc = ListeningInsightsCalculator(timeProvider = { ts + 3600_000L }, timeZone = TimeZone.getTimeZone("America/Los_Angeles"))

        val utcInsights = utcCalc.calculateInsights(history, emptyList(), ListeningPeriod.LAST_7_DAYS)
        val laInsights = laCalc.calculateInsights(history, emptyList(), ListeningPeriod.LAST_7_DAYS)

        assertEquals("2026-06-15", utcInsights.dailyActivity[0].date)
        assertEquals("2026-06-14", laInsights.dailyActivity[0].date)
    }
}
