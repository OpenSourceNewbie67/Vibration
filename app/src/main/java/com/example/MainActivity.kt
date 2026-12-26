package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.HapticLabRoot
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.HapticViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: HapticViewModel by viewModels {
        val app = application as HapticLabApp
        HapticViewModel.Factory(
            engine = app.container.hapticEngine,
            repository = app.container.repository,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            MyApplicationTheme {
                HapticLabRoot(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        viewModel.stopAllVibration()
        super.onPause()
    }
}
