package com.clandestiny

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.clandestiny.core.Disguise
import com.clandestiny.ui.theme.ClandestinyTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep app content out of screenshots and the recent-apps preview.
        // Left off in debug builds so the app can be screenshotted during development.
        if (!BuildConfig.DEBUG) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            ClandestinyTheme { AppRoot(vm, onQuickExit = ::quickExit) }
        }
    }

    override fun onStop() {
        super.onStop()
        vm.lock()
    }

    private fun quickExit() {
        vm.lock()
        // With no decoy, leave the app entirely.
        if (vm.disguise == Disguise.CLANDESTINY) moveTaskToBack(true)
    }
}
