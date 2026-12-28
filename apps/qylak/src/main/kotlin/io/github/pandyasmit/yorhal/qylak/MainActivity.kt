package io.github.pandyasmit.yorhal.qylak

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pandyasmit.yorhal.qylak.state.VaultViewModel

class MainActivity : FragmentActivity() {
    private val viewModel: VaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Default to FLAG_SECURE immediately before first frame renders.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(state.prefs.blockScreenshots) {
                if (state.prefs.blockScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            QylakApp(viewModel = viewModel, activity = this)
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onAppPaused()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppStopped()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}
