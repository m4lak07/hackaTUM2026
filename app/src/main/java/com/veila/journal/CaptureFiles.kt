package com.veila.journal

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.veila.core.SharedFiles
import java.io.File
import java.util.UUID

/**
 * Unencrypted temporary files while a capture is in progress: the camera app writes its photo
 * here and the recorder its audio. Each is read into the encrypted vault and deleted straight
 * after; anything left over (app killed mid-capture) is removed on the next start.
 */
object CaptureFiles {
    private const val DIR = "capture"

    fun dir(context: Context): File = File(context.cacheDir, DIR).apply { mkdirs() }

    /** A content:// URI the camera app may write to (see res/xml/file_paths.xml). */
    fun newPhotoUri(context: Context): Uri {
        val file = File(dir(context), UUID.randomUUID().toString() + ".jpg")
        return FileProvider.getUriForFile(context, SharedFiles.authority(context), file)
    }

    fun newAudioFile(context: Context): File = File(dir(context), UUID.randomUUID().toString() + ".m4a")

    /** Deletes the temp file behind one of our own capture URIs. Other URIs are left alone. */
    fun delete(context: Context, uri: Uri) {
        val name = uri.lastPathSegment ?: return
        if (uri.authority == SharedFiles.authority(context)) File(dir(context), File(name).name).delete()
    }

    fun clear(context: Context) {
        File(context.cacheDir, DIR).deleteRecursively()
    }
}
