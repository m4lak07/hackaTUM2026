package com.veila.journal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaDataSource
import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veila.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

/** A photo from the encrypted vault, decrypted and scaled down in memory only. */
@Composable
fun VaultImage(
    ref: String,
    readContent: (String) -> ByteArray?,
    description: String?,
    modifier: Modifier = Modifier,
    /** Screenshots are shown whole (Fit, taller); photos fill the frame (Crop). */
    whole: Boolean = false,
) {
    val bitmap by produceState<Bitmap?>(null, ref) {
        value = withContext(Dispatchers.IO) { readContent(ref)?.let { decodeThumbnail(it, 1080) } }
    }
    val b = bitmap ?: return Box(modifier)
    Image(
        b.asImageBitmap(),
        contentDescription = description,
        contentScale = if (whole) ContentScale.Fit else ContentScale.Crop,
        modifier = modifier.fillMaxWidth().heightIn(max = if (whole) 480.dp else 260.dp).clip(RoundedCornerShape(12.dp)),
    )
}

/** Decodes at most about [maxPx] on the long side, upright per the photo's EXIF orientation. */
fun decodeThumbnail(bytes: ByteArray, maxPx: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val degrees = runCatching {
        when (ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)
    if (degrees == 0f) return bmp
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degrees) }, true)
}

/** Plays a recording from the vault straight from memory; no decrypted copy touches disk. */
@Composable
fun VaultAudioButton(ref: String, readContent: (String) -> ByteArray?) {
    var player by remember(ref) { mutableStateOf<MediaPlayer?>(null) }
    var failed by remember(ref) { mutableStateOf(false) }
    DisposableEffect(ref) { onDispose { player?.release(); player = null } }
    OutlinedButton(onClick = {
        player?.let { it.release(); player = null; return@OutlinedButton }
        val bytes = readContent(ref) ?: run { failed = true; return@OutlinedButton }
        val p = MediaPlayer()
        try {
            p.setDataSource(ByteArrayDataSource(bytes))
            p.setOnCompletionListener { it.release(); player = null }
            p.prepare()
            p.start()
            player = p
            failed = false
        } catch (_: Exception) {
            p.release()
            failed = true
        }
    }) {
        Icon(if (player != null) Icons.Filled.Close else Icons.Filled.PlayArrow, contentDescription = null)
        Text(stringResource(if (failed) R.string.audio_cannot_play else if (player != null) R.string.audio_stop_playback else R.string.audio_play))
    }
}

private class ByteArrayDataSource(private val data: ByteArray) : MediaDataSource() {
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position >= data.size) return -1
        val n = minOf(size.toLong(), data.size - position).toInt()
        System.arraycopy(data, position.toInt(), buffer, offset, n)
        return n
    }
    override fun getSize(): Long = data.size.toLong()
    override fun close() {}
}
