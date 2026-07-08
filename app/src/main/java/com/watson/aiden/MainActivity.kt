package com.watson.aiden

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import com.watson.aiden.ui.theme.AidenTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AidenTheme {
                var showChat by remember { mutableStateOf(false) }
                if (showChat) {
                    ChatScreen()
                } else {
                    StartScreen(onGetStarted = { showChat = true })
                }
            }
        }
    }
}

