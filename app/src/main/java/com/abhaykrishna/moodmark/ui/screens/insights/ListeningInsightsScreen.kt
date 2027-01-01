package com.abhaykrishna.moodmark.ui.screens.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abhaykrishna.moodmark.data.analytics.DailyListeningActivity
import com.abhaykrishna.moodmark.data.analytics.ListeningInsightsViewModel
import com.abhaykrishna.moodmark.data.analytics.ListeningPeriod
import com.abhaykrishna.moodmark.ui.components.GlassCard
import com.abhaykrishna.moodmark.ui.components.GlassContainer
import com.abhaykrishna.moodmark.ui.components.MoodMarkChip
import com.abhaykrishna.moodmark.ui.components.SectionHeader
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import com.abhaykrishna.moodmark.ui.theme.MoodMarkTypography
import java.time.LocalDate
import java.time.temporal.IsoFields
import java.util.*

private val MONTH_NAMES = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun formatListeningTime(ms: Long): String {
    val totalSecs = ms / 1000
    val hours = totalSecs / 3600
    val mins = (totalSecs % 3600) / 60
    return when {
        hours > 0 -> "$hours hr ${mins}m"
        mins > 0 -> "$mins mins"
        else -> "${totalSecs}s"
    }
}

private fun formatChartDate(dateStr: String): String {
    return try {
        val parts = dateStr.split("-")
        if (parts.size == 3) {
            val month = parts[1].toIntOrNull()
            val day = parts[2].toIntOrNull()
            if (month != null && day != null && month in 1..12) {
                return "${MONTH_NAMES[month - 1]} $day"
            }
        }
        val localDate = LocalDate.parse(dateStr)
        "${MONTH_NAMES[localDate.monthValue - 1]} ${localDate.dayOfMonth}"
    } catch (_: Exception) {
        dateStr
    }
}

private fun formatChartMonth(dateStr: String): String {
    return try {
        val parts = dateStr.split("-")
        if (parts.size >= 2) {
            val year = parts[0]
            val month = parts[1].toIntOrNull()
            if (month != null && month in 1..12) {
                return "${MONTH_NAMES[month - 1]} $year"
            }
        }
        dateStr
    } catch (_: Exception) {
        dateStr
    }
}

private fun formatArtistName(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.isBlank() || trimmed.lowercase() == "<unknown>") "Unknown Artist" else trimmed
}

private data class AggregatedChartBar(
    val label: String,
    val timestamp: Long,
    val listeningTimeMs: Long,
    val sessionCount: Int
)

private fun aggregateActivity(
    activity: List<DailyListeningActivity>,
    period: ListeningPeriod
): List<AggregatedChartBar> {
    if (activity.isEmpty()) return emptyList()

    val sortedActivity = activity.sortedBy { it.timestamp }

    return when (period) {
        ListeningPeriod.LAST_7_DAYS, ListeningPeriod.LAST_30_DAYS -> {
            sortedActivity.map {
                AggregatedChartBar(
                    label = formatChartDate(it.date),
                    timestamp = it.timestamp,
                    listeningTimeMs = it.listeningTimeMs,
                    sessionCount = it.sessionCount
                )
            }
        }
        ListeningPeriod.LAST_6_MONTHS -> {
            sortedActivity.groupBy {
                try {
                    val date = LocalDate.parse(it.date)
                    val year = date.get(IsoFields.WEEK_BASED_YEAR)
                    val week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                    "$year-W$week"
                } catch (_: Exception) {
                    it.date
                }
            }.map { (_, group) ->
                val first = group.first()
                val totalTime = group.sumOf { it.listeningTimeMs }
                val totalSessions = group.sumOf { it.sessionCount }
                AggregatedChartBar(
                    label = formatChartDate(first.date),
                    timestamp = first.timestamp,
                    listeningTimeMs = totalTime,
                    sessionCount = totalSessions
                )
            }.sortedBy { it.timestamp }
        }
        ListeningPeriod.LAST_1_YEAR -> {
            sortedActivity.groupBy {
                try {
                    val date = LocalDate.parse(it.date)
                    "${date.year}-${date.monthValue}"
                } catch (_: Exception) {
                    it.date
                }
            }.map { (_, group) ->
                val first = group.first()
                val totalTime = group.sumOf { it.listeningTimeMs }
                val totalSessions = group.sumOf { it.sessionCount }
                val label = try {
                    formatChartMonth("${first.date.take(7)}-01")
                } catch (_: Exception) {
                    first.date
                }
                AggregatedChartBar(
                    label = label,
                    timestamp = first.timestamp,
                    listeningTimeMs = totalTime,
                    sessionCount = totalSessions
                )
            }.sortedBy { it.timestamp }
        }
        ListeningPeriod.ALL_TIME -> {
            val parsedMonths = sortedActivity.groupBy {
                try {
                    val date = LocalDate.parse(it.date)
                    "${date.year}-${date.monthValue}"
                } catch (_: Exception) {
                    it.date
                }
            }

            if (parsedMonths.size > 24) {
                sortedActivity.groupBy {
                    try {
                        val date = LocalDate.parse(it.date)
                        date.year.toString()
                    } catch (_: Exception) {
                        it.date.take(4)
                    }
                }.map { (_, group) ->
                    val first = group.first()
                    val totalTime = group.sumOf { it.listeningTimeMs }
                    val totalSessions = group.sumOf { it.sessionCount }
                    val label = try {
                        val date = LocalDate.parse(first.date)
                        date.year.toString()
                    } catch (_: Exception) {
                        first.date.take(4)
                    }
                    AggregatedChartBar(
                        label = label,
                        timestamp = first.timestamp,
                        listeningTimeMs = totalTime,
                        sessionCount = totalSessions
                    )
                }.sortedBy { it.timestamp }
            } else {
                parsedMonths.map { (_, group) ->
                    val first = group.first()
                    val totalTime = group.sumOf { it.listeningTimeMs }
                    val totalSessions = group.sumOf { it.sessionCount }
                    val label = try {
                        formatChartMonth("${first.date.take(7)}-01")
                    } catch (_: Exception) {
                        first.date
                    }
                    AggregatedChartBar(
                        label = label,
                        timestamp = first.timestamp,
                        listeningTimeMs = totalTime,
                        sessionCount = totalSessions
                    )
                }.sortedBy { it.timestamp }
            }
        }
    }
}

@Composable
fun ListeningInsightsScreen(
    viewModel: ListeningInsightsViewModel,
    onBack: () -> Unit
) {
    val colors = LocalMoodMarkColors.current
    val selectedPeriod by viewModel.selectedPeriod.collectAsState()
    val insights by viewModel.insights.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        // SECTION A – HEADER
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.glassSurface)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.primaryText
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Listening Insights",
                        style = MoodMarkTypography.screenTitle,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Your music, your moments.",
                        style = MoodMarkTypography.artistName,
                        color = colors.secondaryText
                    )
                }
            }
        }

        // SECTION B – PERIOD SELECTOR
        item {
            val periods = listOf(
                ListeningPeriod.LAST_7_DAYS to "7 Days",
                ListeningPeriod.LAST_30_DAYS to "30 Days",
                ListeningPeriod.LAST_6_MONTHS to "6 Months",
                ListeningPeriod.LAST_1_YEAR to "1 Year",
                ListeningPeriod.ALL_TIME to "All Time"
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(periods) { (period, label) ->
                    val isSelected = selectedPeriod == period
                    MoodMarkChip(
                        text = label,
                        selected = isSelected,
                        onClick = { viewModel.setPeriod(period) }
                    )
                }
            }
        }

        // LOADING, ERROR OR CONTENT STATES
        if (isLoading && insights == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }
        } else if (errorMessage != null) {
            item {
                GlassContainer {
                    Text(
                        text = "Unable to load insights: $errorMessage",
                        style = MoodMarkTypography.songTitle,
                        color = Color(0xFFFF6B6B),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (insights == null || (insights!!.recordedSessions == 0 && insights!!.moodInsights.sumOf { it.momentCount } == 0)) {
            // EMPTY STATE
            item {
                GlassContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = colors.glassSurface,
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Headphones,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = "No Listening Data Yet",
                            style = MoodMarkTypography.sectionHeading,
                            color = colors.primaryText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Listening statistics and charts will appear here as you play music and record moments over time.",
                            style = MoodMarkTypography.artistName,
                            color = colors.secondaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        } else {
            val data = insights!!

            // SECTION C – OVERVIEW STATISTICS
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        title = "Listening Time",
                        value = formatListeningTime(data.totalListeningTimeMs),
                        icon = Icons.Rounded.Timer,
                        tint = colors.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Sessions",
                        value = data.recordedSessions.toString(),
                        icon = Icons.Rounded.Headphones,
                        tint = colors.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Unique Songs",
                        value = data.uniqueSongs.toString(),
                        icon = Icons.Rounded.LibraryMusic,
                        tint = colors.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // SECTION F – LISTENING ACTIVITY CHART
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Listening Activity")
                    GlassCard {
                        val chartBars = remember(data.dailyActivity, selectedPeriod) {
                            aggregateActivity(data.dailyActivity, selectedPeriod)
                        }

                        if (chartBars.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No activity recorded for this period.",
                                    style = MoodMarkTypography.artistName,
                                    color = colors.mutedText
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val maxListeningTime = chartBars.maxOfOrNull { it.listeningTimeMs } ?: 1L
                                val chartHeight = 150.dp

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(chartHeight)
                                ) {
                                    val width = size.width
                                    val height = size.height
                                    val barCount = chartBars.size
                                    if (barCount == 0) return@Canvas

                                    val maxBarWidth = 24.dp.toPx()
                                    val desiredBarWidth = (width / (barCount * 1.5f + 0.75f)).coerceAtMost(maxBarWidth)
                                    val totalBarWidth = desiredBarWidth * barCount
                                    val totalSpacing = (width - totalBarWidth).coerceAtLeast(0f)
                                    val spacing = totalSpacing / (barCount + 1)
                                    val barWidth = desiredBarWidth

                                    chartBars.forEachIndexed { index, bar ->
                                        val left = spacing + index * (barWidth + spacing)
                                        val ratio = (bar.listeningTimeMs.toFloat() / maxListeningTime.coerceAtLeast(1L)).coerceIn(0.03f, 1f)
                                        val barHeight = height * ratio
                                        val top = height - barHeight

                                        drawRoundRect(
                                            color = colors.primary,
                                            topLeft = Offset(left, top),
                                            size = Size(barWidth, barHeight),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val first = chartBars.firstOrNull()
                                    val last = chartBars.lastOrNull()
                                    if (first != null) {
                                        Text(
                                            text = first.label,
                                            style = MoodMarkTypography.secondaryInfo,
                                            color = colors.mutedText
                                        )
                                    }
                                    if (last != null && chartBars.size > 1) {
                                        Text(
                                            text = last.label,
                                            style = MoodMarkTypography.secondaryInfo,
                                            color = colors.mutedText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // SECTION D – TOP 5 SONGS
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Top 5 Songs")
                    if (data.topSongs.isEmpty()) {
                        GlassCard {
                            Text(
                                text = "No top songs for this period.",
                                style = MoodMarkTypography.artistName,
                                color = colors.secondaryText
                            )
                        }
                    } else {
                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                data.topSongs.take(5).forEachIndexed { index, song ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MoodMarkTypography.sectionHeading,
                                            color = colors.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.width(20.dp),
                                            textAlign = TextAlign.Center
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                style = MoodMarkTypography.songTitle,
                                                color = colors.primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(1.dp))
                                            Text(
                                                text = formatArtistName(song.artist),
                                                style = MoodMarkTypography.artistName,
                                                color = colors.secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "${song.playCount} plays",
                                            style = MoodMarkTypography.label,
                                            color = colors.tertiary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // SECTION E – TOP 5 ARTISTS
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Top 5 Artists")
                    if (data.topArtists.isEmpty()) {
                        GlassCard {
                            Text(
                                text = "No top artists for this period.",
                                style = MoodMarkTypography.artistName,
                                color = colors.secondaryText
                            )
                        }
                    } else {
                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                data.topArtists.take(5).forEachIndexed { index, artist ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MoodMarkTypography.sectionHeading,
                                            color = colors.secondary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.width(20.dp),
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = formatArtistName(artist.artist),
                                            style = MoodMarkTypography.songTitle,
                                            color = colors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${artist.playCount} plays",
                                            style = MoodMarkTypography.label,
                                            color = colors.secondaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // SECTION G – MOOD DISTRIBUTION
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Mood Distribution")
                    GlassCard {
                        val liftsMeCount = data.moodInsights.find { it.moodTag == "Lifts Me" }?.momentCount ?: 0
                        val calmsMeCount = data.moodInsights.find { it.moodTag == "Calms Me" }?.momentCount ?: 0
                        val totalMoments = liftsMeCount + calmsMeCount
                        val liftsPercent = if (totalMoments > 0) (liftsMeCount * 100) / totalMoments else 0
                        val calmsPercent = if (totalMoments > 0) (calmsMeCount * 100) / totalMoments else 0

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "😊 Lifts Me: $liftsMeCount ($liftsPercent%)",
                                    style = MoodMarkTypography.label,
                                    color = colors.tertiary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "😌 Calms Me: $calmsMeCount ($calmsPercent%)",
                                    style = MoodMarkTypography.label,
                                    color = colors.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Progress bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.glassSurface)
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (liftsMeCount > 0 || calmsMeCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(liftsMeCount.toFloat().coerceAtLeast(0.01f))
                                                .fillMaxHeight()
                                                .background(colors.tertiary)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(calmsMeCount.toFloat().coerceAtLeast(0.01f))
                                                .fillMaxHeight()
                                                .background(colors.secondary)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight()
                                                .background(colors.mutedText.copy(alpha = 0.2f))
                                        )
                                    }
                                }
                            }

                            if (totalMoments == 0) {
                                Text(
                                    text = "No mood tags recorded for this period. Tap 'Lifts Me' or 'Calms Me' on your Moments to track your emotional connection to music.",
                                    style = MoodMarkTypography.secondaryInfo,
                                    color = colors.mutedText,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoodMarkColors.current
    GlassCard(modifier = modifier) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = tint.copy(alpha = 0.2f),
                shape = CircleShape,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MoodMarkTypography.secondaryInfo,
                    color = colors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Clip
                )
                Text(
                    text = value,
                    style = MoodMarkTypography.songTitle,
                    color = colors.primaryText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
