package com.phoneclear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.phoneclear.ui.screens.AppsScreen
import com.phoneclear.ui.screens.BoostScreen
import com.phoneclear.ui.screens.CleanerScreen
import com.phoneclear.ui.screens.HomeScreen
import com.phoneclear.ui.screens.LargeFilesScreen
import com.phoneclear.ui.screens.TipsScreen
import com.phoneclear.ui.theme.PhoneClearTheme

enum class Screen { HOME, CLEANER, BOOST, APPS, LARGE_FILES, TIPS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PhoneClearTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
                val back = { screen = Screen.HOME }
                BackHandler(enabled = screen != Screen.HOME, onBack = back)
                when (screen) {
                    Screen.HOME -> HomeScreen(onOpen = { screen = it })
                    Screen.CLEANER -> CleanerScreen(onBack = back)
                    Screen.BOOST -> BoostScreen(onBack = back)
                    Screen.APPS -> AppsScreen(onBack = back)
                    Screen.LARGE_FILES -> LargeFilesScreen(onBack = back)
                    Screen.TIPS -> TipsScreen(onBack = back)
                }
            }
        }
    }
}
