package com.clandestiny.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.clandestiny.R

/** Returns a function that opens another app, showing a short message if none can handle it. */
@Composable
fun rememberIntentLauncher(): (Intent) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { intent: Intent ->
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.no_app_found, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
