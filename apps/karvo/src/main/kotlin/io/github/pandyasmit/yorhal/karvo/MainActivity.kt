package io.github.pandyasmit.yorhal.karvo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.pandyasmit.yorhal.karvo.state.KarvoViewModel
import io.github.pandyasmit.yorhal.karvo.ui.KarvoApp

class MainActivity : ComponentActivity() {
    private val viewModel: KarvoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KarvoApp(viewModel)
        }
    }
}
