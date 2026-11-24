package com.paulinwiki

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.navigation.compose.rememberNavController
import com.paulinwiki.ui.navigation.WikiScaffold
import com.paulinwiki.ui.theme.PaulinWikiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PaulinWikiTheme {
                WikiScaffold(rememberNavController())
            }
        }
    }
}
