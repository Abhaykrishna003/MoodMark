package com.abhaykrishna.moodmark.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.ui.theme.LocalMoodMarkColors

@Composable
fun TimeFitDialog(
    onGenerate: (Int) -> Boolean,
    onDismiss: () -> Unit
) {
    var selectedMinutes by remember { mutableIntStateOf(30) }
    val presets = listOf(15, 30, 45, 60)
    val primaryColor = LocalMoodMarkColors.current.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171020),
        title = {
            Text("Time-Fit Queue", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Select your target listening duration:",
                    color = Color(0xFFB9B1C9),
                    fontSize = 13.sp
                )

                // Presets (display all four options horizontally without vertical wrapping)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { minutes ->
                        val isSelected = selectedMinutes == minutes
                        Button(
                            onClick = { selectedMinutes = minutes },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) primaryColor else Color(0xFF211B2D)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "${minutes}m",
                                color = if (isSelected) Color.White else Color(0xFFB9B1C9),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Slider for custom duration (5 to 180 minutes)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Duration: $selectedMinutes minutes",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Slider(
                        value = selectedMinutes.toFloat(),
                        onValueChange = { selectedMinutes = it.toInt() },
                        valueRange = 5f..180f,
                        steps = 34,
                        colors = SliderDefaults.colors(
                            thumbColor = primaryColor,
                            activeTrackColor = primaryColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.15f)
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val success = onGenerate(selectedMinutes)
                    if (success) {
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(42.dp)
            ) {
                Text("Generate Queue", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(42.dp)
            ) {
                Text("Cancel", color = Color(0xFFB9B1C9), fontSize = 13.sp)
            }
        }
    )
}
