package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.worker.scheduleNewsSync
import com.example.ui.ArchiefHubApp
import com.example.ui.theme.ArchiefHubTheme
import com.example.ui.viewmodel.ArchiefViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        scheduleNewsSync(this)
        setContent {
            val viewModel: ArchiefViewModel = viewModel()
            val preferences by viewModel.userPreferences.collectAsState()

            val isDark = when (preferences.isDarkMode) {
                true -> true
                false -> false
                null -> isSystemInDarkTheme()
            }

            ArchiefHubTheme(darkTheme = isDark) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ArchiefHubApp(viewModel = viewModel)
                }
            }
        }
    }
}
