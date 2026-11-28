package com.veila.core

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * The only folder other apps can read from, through FileProvider (see res/xml/file_paths.xml).
 * Holds temporary unencrypted exports; emptied on the next app start.
 */
object SharedFiles {
    private const val DIR = "shared"

    fun dir(context: Context): File = File(context.cacheDir, DIR)

    fun authority(context: Context): String = "${context.packageName}.fileprovider"

    /** Writes [text] to a new file in the shared folder and returns a content:// URI for it. */
    fun writeText(context: Context, name: String, text: String): Uri {
        val folder = dir(context).apply { mkdirs() }
        val file = File(folder, name)
        file.writeText(text)
        return FileProvider.getUriForFile(context, authority(context), file)
    }

    /** Deletes every temporary shared file. */
    fun clear(context: Context) {
        dir(context).deleteRecursively()
    }
}
