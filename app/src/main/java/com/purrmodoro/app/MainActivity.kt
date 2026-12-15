package com.purrmodoro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.purrmodoro.app.core.navigation.PurrmodoroNavShell
import com.purrmodoro.app.core.theme.PurrmodoroTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PurrmodoroTheme {
                PurrmodoroNavShell()
            }
        }
    }
}
