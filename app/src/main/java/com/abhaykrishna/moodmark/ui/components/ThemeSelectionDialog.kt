package com.abhaykrishna.moodmark.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhaykrishna.moodmark.ui.theme.LocalThemeController
import com.abhaykrishna.moodmark.ui.theme.MoodMarkThemePalette
import com.abhaykrishna.moodmark.ui.theme.getMoodMarkColors

@Composable
fun ThemeSelectionDialog(
    onDismiss: () -> Unit
) {
    val themeController = LocalThemeController.current
    val currentPalette = themeController.currentPalette
    val primaryColor = MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171020),
        title = {
            Text("Theme & Colours", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Make MoodMark feel like yours.",
                    color = Color(0xFFB9B1C9),
                    fontSize = 13.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(MoodMarkThemePalette.entries) { palette ->
                        val isSelected = currentPalette == palette
                        val paletteColors = getMoodMarkColors(palette)

                        val description = when (palette) {
                            MoodMarkThemePalette.AURA_VIOLET -> "Original MoodMark identity."
                            MoodMarkThemePalette.OCEAN_BLUE -> "Calm blue atmosphere."
                            MoodMarkThemePalette.FOREST_GREEN -> "Natural green atmosphere."
                            MoodMarkThemePalette.ROSE -> "Warm rose/pink atmosphere."
                            MoodMarkThemePalette.SUNSET -> "Warm orange atmosphere."
                        }

                        GlassCard(
                            onClick = {
                                themeController.selectTheme(palette)
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = palette.title,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                        if (isSelected) {
                                            Surface(
                                                color = primaryColor.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "Active",
                                                    color = primaryColor,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = description,
                                        color = Color(0xFFB9B1C9),
                                        fontSize = 12.sp
                                    )

                                    // Color swatches preview (3-4 swatches)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(paletteColors.primary))
                                        Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(paletteColors.secondary))
                                        Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(paletteColors.tertiary))
                                        Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(paletteColors.navIndicator))
                                    }
                                }

                                if (isSelected) {
                                    Surface(
                                        color = primaryColor,
                                        shape = CircleShape,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}
