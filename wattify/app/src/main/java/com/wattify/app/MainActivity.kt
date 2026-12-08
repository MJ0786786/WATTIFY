package com.wattify.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.ComponentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wattify.app.data.WattifyViewModel
import com.wattify.app.ui.WattifyApp
import com.wattify.app.ui.WattifyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val monitor: WattifyViewModel = viewModel()
            val state = monitor.state.collectAsStateWithLifecycle().value
            WattifyTheme(state.preferences.theme) { WattifyApp(monitor) }
        }
    }
}
