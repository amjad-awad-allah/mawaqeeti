package com.amjad.mawaqeeti.notification

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The adhan recording the user picked. It is copied, so it still plays without the USB stick. */
object CustomAdhan {
    private const val MAX_BYTES = 30L * 1024 * 1024

    fun file(context: Context) = File(context.filesDir, "custom_adhan")

    /** @return the name to show, or null if the file cannot be used. The old one then stays. */
    suspend fun import(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val copy = File(context.filesDir, "custom_adhan.tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                copy.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= MAX_BYTES) { "file too big" }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return@withContext null
            check(isPlayable(copy)) { "not a sound" }
            check(copy.renameTo(file(context))) { "could not save" }
            nameOf(context, uri)
        } catch (e: Exception) {
            Log.w("Mawaqeeti", "Cannot use this adhan file: ${e.message}")
            null
        } finally {
            copy.delete()
        }
    }

    private fun isPlayable(file: File): Boolean {
        val player = MediaPlayer()
        return try {
            player.setDataSource(file.path)
            player.prepare()
            player.duration > 0
        } catch (e: Exception) {
            false
        } finally {
            player.release()
        }
    }

    private fun nameOf(context: Context, uri: Uri): String {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()
        return (name ?: uri.lastPathSegment ?: "Adhan").substringAfterLast('/').substringBeforeLast('.')
    }
}
