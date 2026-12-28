package com.abhaykrishna.moodmark.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors

@Composable
fun SleepTimerDialog(
    isTimerRunning: Boolean,
    onSelectDuration: (Long) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        "5 minutes" to 5 * 60 * 1000L,
        "10 minutes" to 10 * 60 * 1000L,
        "15 minutes" to 15 * 60 * 1000L,
        "30 minutes" to 30 * 60 * 1000L,
        "45 minutes" to 45 * 60 * 1000L,
        "60 minutes" to 60 * 60 * 1000L
    )
    val primaryColor = LocalMoodMarkColors.current.primary
    val tertiaryColor = LocalMoodMarkColors.current.tertiary

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171020),
        title = {
            Text("Sleep Timer", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isTimerRunning) {
                    OutlinedButton(
                        onClick = {
                            onCancelTimer()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tertiaryColor)
                    ) {
                        Text("Cancel Active Sleep Timer")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text("Stop playback after:", color = Color(0xFFB9B1C9))
                Spacer(modifier = Modifier.height(4.dp))

                options.forEach { (label, duration) ->
                    Text(
                        text = label,
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectDuration(duration)
                                onDismiss()
                            }
                            .padding(vertical = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = primaryColor)
            }
        }
    )
}
