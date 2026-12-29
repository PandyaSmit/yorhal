package io.github.pandyasmit.yorhal.siqor

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.pandyasmit.yorhal.siqor.state.SiqorViewModel
import io.github.pandyasmit.yorhal.siqor.ui.SiqorApp

class MainActivity : ComponentActivity() {

    private val viewModel: SiqorViewModel by viewModels()

    companion object {
        const val EXTRA_OPEN_TAB = "open_tab"
        const val EXTRA_OPEN_NET_TOOL = "open_net_tool"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntentTab(intent)
        setContent {
            SiqorApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntentTab(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshWifiAndAnalysis()
    }

    private fun handleIntentTab(intent: Intent?) {
        intent?.getStringExtra(EXTRA_OPEN_TAB)?.let { tabName ->
            viewModel.selectTabByName(tabName)
        }
        intent?.getStringExtra(EXTRA_OPEN_NET_TOOL)?.let { toolName ->
            viewModel.selectNetToolByName(toolName)
        }
    }
}
