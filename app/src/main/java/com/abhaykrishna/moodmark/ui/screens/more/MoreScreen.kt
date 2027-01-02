package com.abhaykrishna.moodmark.ui.screens.more

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abhaykrishna.moodmark.data.local.MoodMarkDatabase
import com.abhaykrishna.moodmark.data.model.Song
import com.abhaykrishna.moodmark.data.repository.BackupRepository
import com.abhaykrishna.moodmark.ui.components.BlockedSongsDialog
import com.abhaykrishna.moodmark.ui.components.GlassCard
import com.abhaykrishna.moodmark.ui.components.MoodMarkButton
import com.abhaykrishna.moodmark.ui.components.ThemeSelectionDialog
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors
import com.abhaykrishna.moodmark.ui.theme.LocalThemeController
import com.abhaykrishna.moodmark.ui.theme.MoodMarkTypography
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(
    songs: List<Song> = emptyList(),
    onNavigateToHistory: () -> Unit = {},
    onNavigateToInsights: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val themeController = LocalThemeController.current
    val colors = LocalMoodMarkColors.current

    val database = remember { MoodMarkDatabase.getDatabase(context) }
    val backupRepo = remember {
        BackupRepository(
            database = database,
            momentDao = database.momentDao(),
            favoriteDao = database.favoriteDao(),
            playlistDao = database.playlistDao(),
            historyDao = database.historyDao()
        )
    }

    var isLoading by remember { mutableStateOf(false) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showBlockedSongsDialog by remember { mutableStateOf(false) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isLoading = true
                val result = backupRepo.exportBackup(context, uri)
                isLoading = false
                if (result.isSuccess) {
                    Toast.makeText(context, "Backup exported successfully", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Export failed: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showRestoreConfirmDialog = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "More",
                style = MoodMarkTypography.screenTitle,
                color = colors.primaryText
            )

            // APPEARANCE & THEME PREFERENCE ROW (Compact Settings Preference Style)
            GlassCard(
                onClick = { showThemeDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = colors.primary.copy(alpha = 0.15f),
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "Theme & Colours",
                                style = MoodMarkTypography.songTitle,
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = themeController.currentPalette.title,
                                style = MoodMarkTypography.artistName,
                                color = colors.secondaryText
                            )
                        }
                    }

                    Surface(
                        color = colors.primary.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Change",
                            style = MoodMarkTypography.label,
                            color = colors.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // BLOCKED SONGS ROW
            GlassCard(
                onClick = { showBlockedSongsDialog = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = Color(0xFFFF6B6B).copy(alpha = 0.15f),
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = Color(0xFFFF6B6B),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "Blocked Songs",
                                style = MoodMarkTypography.songTitle,
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = "Manage 'Not Now' and 'Never' blocked tracks.",
                                style = MoodMarkTypography.artistName,
                                color = colors.secondaryText
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open Blocked Songs",
                        tint = colors.primary
                    )
                }
            }

            // LISTENING INSIGHTS ROW
            GlassCard(
                onClick = onNavigateToInsights
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = colors.tertiary.copy(alpha = 0.15f),
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Insights,
                                    contentDescription = null,
                                    tint = colors.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "Listening Insights",
                                style = MoodMarkTypography.songTitle,
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = "Visualize listening habits, top tracks, and mood trends.",
                                style = MoodMarkTypography.artistName,
                                color = colors.secondaryText
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open Insights",
                        tint = colors.primary
                    )
                }
            }

            GlassCard(
                onClick = onNavigateToHistory
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Listening History",
                            style = MoodMarkTypography.sectionHeading,
                            color = colors.secondaryText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "View your recent listening history and playback duration.",
                            style = MoodMarkTypography.artistName,
                            color = colors.primaryText
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open History",
                        tint = colors.primary
                    )
                }
            }

            GlassCard {
                Text(
                    text = "Backup & Restore",
                    style = MoodMarkTypography.sectionHeading,
                    color = colors.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Safely back up or restore your MoodMark data (Moments, History, Favourites, and Playlists).",
                    style = MoodMarkTypography.artistName,
                    color = colors.primaryText
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MoodMarkButton(
                        text = "Export Backup",
                        onClick = {
                            val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.getDefault()).format(java.util.Date())
                            createDocumentLauncher.launch("moodmark_backup_$timestamp.json")
                        },
                        modifier = Modifier.weight(1f),
                        isPrimary = true
                    )

                    MoodMarkButton(
                        text = "Restore Backup",
                        onClick = {
                            openDocumentLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        modifier = Modifier.weight(1f),
                        isPrimary = false
                    )
                }
            }

            GlassCard {
                Text(
                    text = "MoodMark Player",
                    style = MoodMarkTypography.sectionHeading,
                    color = colors.primary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Version 1.0\nPremium futuristic glassmorphism offline music player inspired by Echo Music.",
                    style = MoodMarkTypography.artistName,
                    color = colors.primaryText
                )
            }

            GlassCard {
                Text(
                    text = "Tagline",
                    style = MoodMarkTypography.sectionHeading,
                    color = colors.secondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "\"Music that stays with your life.\"",
                    style = MoodMarkTypography.artistName,
                    color = colors.primaryText
                )
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = colors.primary)
            }
        }
    }

    if (showThemeDialog) {
        ThemeSelectionDialog(
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showBlockedSongsDialog) {
        BlockedSongsDialog(
            allSongs = songs,
            onDismiss = { showBlockedSongsDialog = false }
        )
    }

    if (showRestoreConfirmDialog && pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = {
                showRestoreConfirmDialog = false
                pendingRestoreUri = null
            },
            containerColor = colors.glassSurface,
            title = {
                Text("Restore Backup", style = MoodMarkTypography.sectionHeading, color = colors.primaryText)
            },
            text = {
                Text(
                    text = "Restoring a backup will replace all existing MoodMark application data (moments, favorites, playlists, and listening history). Your music files will remain untouched. Do you wish to proceed?",
                    style = MoodMarkTypography.artistName,
                    color = colors.secondaryText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = pendingRestoreUri
                        showRestoreConfirmDialog = false
                        pendingRestoreUri = null
                        if (uri != null) {
                            coroutineScope.launch {
                                isLoading = true
                                val result = backupRepo.importBackup(context, uri)
                                isLoading = false
                                if (result.isSuccess) {
                                    Toast.makeText(context, "Backup restored successfully", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Restore failed: ${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Restore", style = MoodMarkTypography.label, color = colors.onPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreConfirmDialog = false
                    pendingRestoreUri = null
                }) {
                    Text("Cancel", style = MoodMarkTypography.label, color = colors.secondaryText)
                }
            }
        )
    }
}
