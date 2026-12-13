package com.haoshield.data.reader

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The private offline copy: each page as the site sent it, in the app's no-backup folder.
 *
 * No-backup on purpose. The copy is for reading on this phone; it is never sent to a cloud
 * backup, never shared, and is gone when the app is uninstalled.
 */
@Singleton
class BookPageCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    data class Page(val bytes: ByteArray, val savedAtMillis: Long)

    private fun folder(editionId: String) = File(context.noBackupFilesDir, "reader/$editionId")

    private fun file(editionId: String, chapterId: String) =
        File(folder(editionId), "${safe(chapterId)}.html")

    suspend fun read(editionId: String, chapterId: String): Page? = withContext(Dispatchers.IO) {
        val file = file(editionId, chapterId)
        if (!file.isFile) null else Page(file.readBytes(), file.lastModified())
    }

    suspend fun has(editionId: String, chapterId: String): Boolean = withContext(Dispatchers.IO) {
        file(editionId, chapterId).isFile
    }

    /** Written beside the old copy and swapped in, so a cut-off download never leaves half a page. */
    suspend fun write(editionId: String, chapterId: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val target = file(editionId, chapterId)
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.part")
        temp.writeBytes(bytes)
        if (!temp.renameTo(target)) {
            target.delete()
            temp.renameTo(target)
        }
    }

    /** Marks a copy as checked against the site today, when the site's page was unchanged. */
    suspend fun touch(editionId: String, chapterId: String) = withContext(Dispatchers.IO) {
        file(editionId, chapterId).setLastModified(System.currentTimeMillis())
    }

    private fun safe(id: String) = id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
}
