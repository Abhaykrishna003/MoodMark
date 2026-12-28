package com.abhaykrishna.moodmark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.abhaykrishna.moodmark.ui.navigation.MoodMarkNavigation
import com.abhaykrishna.moodmark.ui.theme.MoodMarkTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MoodMarkTheme {
                MoodMarkNavigation()
            }
        }
    }
}
