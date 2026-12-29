package com.abhaykrishna.moodmark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.abhaykrishna.moodmark.ui.navigation.MoodMarkNavigation
import com.abhaykrishna.moodmark.ui.theme.MoodMarkTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            MoodMarkTheme {
                MoodMarkNavigation()
            }
        }
    }
}
