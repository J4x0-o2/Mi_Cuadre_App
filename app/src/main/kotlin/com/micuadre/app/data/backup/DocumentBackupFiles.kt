package com.micuadre.app.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.micuadre.app.domain.backup.BackupError
import com.micuadre.app.domain.backup.BackupFiles
import com.micuadre.app.domain.backup.WriteResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject

class DocumentBackupFiles @Inject constructor(
    @ApplicationContext private val context: Context
) : BackupFiles {

    override suspend fun read(uri: String): Result<ByteArray> = inBackground {
        openInput(uri).use { it.readAtMost(MAX_BYTES) }
    }

    override suspend fun write(uri: String, bytes: ByteArray): WriteResult {
        val empty = retrying { isEmpty(uri) }.getOrElse {
            Log.w(TAG, "Could not tell whether the document is empty", it)
            return WriteResult.Failed
        }
        if (!empty) return WriteResult.TargetNotEmpty

        val written = inBackground {
            val output = context.contentResolver.openOutputStream(Uri.parse(uri), "w")
                ?: throw IOException("The provider returned no output stream")
            output.use { it.write(bytes) }
        }
        val result = if (written.isSuccess) verify(uri, bytes) else WriteResult.Failed
        if (result == WriteResult.Failed) {
            Log.w(TAG, "The backup was not written completely", written.exceptionOrNull())
            inBackground { delete(uri) }.onFailure { Log.w(TAG, "Could not delete the incomplete backup", it) }
        }
        return result
    }

    private suspend fun verify(uri: String, expected: ByteArray): WriteResult {
        var result = WriteResult.SavedUnverified
        repeat(ATTEMPTS) { attempt ->
            if (attempt > 0) delay(RETRY_MILLIS)
            read(uri)
                .onSuccess { if (it.contentEquals(expected)) return WriteResult.Saved else result = WriteResult.Failed }
                .onFailure { Log.w(TAG, "Could not read the backup back", it) }
        }
        return result
    }

    override suspend fun discardIfEmpty(uri: String) {
        inBackground {
            if (isEmpty(uri)) delete(uri)
        }.onFailure { Log.w(TAG, "Could not discard the empty document", it) }
    }

    private fun isEmpty(uri: String): Boolean = openInput(uri).use { it.read() == -1 }

    private fun delete(uri: String) {
        DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(uri))
    }

    private fun openInput(uri: String): InputStream =
        context.contentResolver.openInputStream(Uri.parse(uri))
            ?: throw IOException("The provider returned no input stream")

    private fun InputStream.readAtMost(limit: Int): ByteArray {
        // Every backup is a JSON object: anything else is dropped before loading it.
        val first = read()
        if (first != '{'.code) throw BackupError.InvalidFile()
        val output = ByteArrayOutputStream()
        output.write(first)
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count == -1) return output.toByteArray()
            output.write(buffer, 0, count)
            if (output.size() > limit) throw BackupError.InvalidFile()
        }
    }

    private suspend fun <T> retrying(block: () -> T): Result<T> {
        var result = inBackground(block)
        repeat(ATTEMPTS - 1) {
            if (result.isSuccess) return result
            delay(RETRY_MILLIS)
            result = inBackground(block)
        }
        return result
    }

    private suspend fun <T> inBackground(block: () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "BackupFiles"

        /** Cloud providers may need a moment before they serve a document just created or written. */
        const val ATTEMPTS = 3
        const val RETRY_MILLIS = 1_000L

        /** Far above any real backup; picking a video by mistake must not exhaust the memory. */
        const val MAX_BYTES = 50 * 1024 * 1024
    }
}
