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

    /** Same as [writeText] but for already-encrypted bytes (the verifiable export package). */
    fun writeBytes(context: Context, name: String, bytes: ByteArray): Uri {
        val folder = dir(context).apply { mkdirs() }
        val file = File(folder, name)
        file.writeBytes(bytes)
        return FileProvider.getUriForFile(context, authority(context), file)
    }

    /** A new, empty file in the shared folder, for exports that are written as a stream (the PDF). */
    fun newFile(context: Context, name: String): File = File(dir(context).apply { mkdirs() }, name)

    /** content:// URI for a file inside the shared folder. */
    fun uriFor(context: Context, file: File): Uri = FileProvider.getUriForFile(context, authority(context), file)

    /** Deletes every temporary shared file. */
    fun clear(context: Context) {
        dir(context).deleteRecursively()
    }
}
