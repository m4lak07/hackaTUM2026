package com.veila

import android.os.Bundle
import com.veila.core.SharedFiles
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.veila.ui.theme.VeilaTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A fresh start: remove any unencrypted export left from an earlier share.
        if (savedInstanceState == null) SharedFiles.clear(this)
        // Keep app content out of screenshots and the recent-apps preview.
        // Left off in debug builds so the app can be screenshotted during development.
        if (!BuildConfig.DEBUG) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            VeilaTheme { AppRoot(vm, onQuickExit = ::quickExit) }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onForeground()
    }

    override fun onStop() {
        super.onStop()
        vm.onBackground()
    }

    /** Straight back to a cleared calculator. */
    private fun quickExit() = vm.lock()
}
