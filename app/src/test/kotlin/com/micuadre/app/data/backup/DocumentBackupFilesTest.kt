package com.micuadre.app.data.backup

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.net.Uri
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import com.micuadre.app.domain.backup.BackupError
import com.micuadre.app.domain.backup.WriteResult
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DocumentBackupFilesTest {

    /** The document behind the uri; null once deleted. */
    private var stored: ByteArray? = ByteArray(0)
    private var failAfter = Int.MAX_VALUE
    private var lostBytes = 0
    private var readable = { true }

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val files = DocumentBackupFiles(context)
    private val backup = ByteArray(100) { if (it == 0) '{'.code.toByte() else it.toByte() }

    private fun input(): InputStream =
        if (readable()) ByteArrayInputStream(stored)
        else object : InputStream() {
            override fun read(): Int = throw IOException("offline")
        }

    private fun output() = object : OutputStream() {
        private val buffer = ByteArrayOutputStream()
        override fun write(b: Int) {
            if (buffer.size() >= failAfter) throw IOException("disk full")
            buffer.write(b)
            stored = buffer.toByteArray()
        }
        override fun close() {
            stored = buffer.toByteArray().let { it.copyOf(it.size - lostBytes) }
        }
    }

    /** Only deletes: the streams are served by the shadow resolver. */
    private inner class Documents : ContentProvider() {
        override fun onCreate() = true
        override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
            if (method == "android:deleteDocument") stored = null
            return Bundle()
        }
        override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = null
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?) = 0
    }

    @Before
    fun setUp() {
        ShadowContentResolver.registerProviderInternal(
            "docs", Documents().apply { attachInfo(context, ProviderInfo().apply { authority = "docs" }) }
        )
        shadowOf(context.contentResolver).registerInputStreamSupplier(Uri.parse(URI)) { input() }
        shadowOf(context.contentResolver).registerOutputStreamSupplier(Uri.parse(URI)) { output() }
    }

    @Test
    fun `a complete copy is saved`() = runTest {
        assertEquals(WriteResult.Saved, files.write(URI, backup))
        assertArrayEquals(backup, stored)
    }

    @Test
    fun `an existing file is never touched`() = runTest {
        stored = byteArrayOf(1, 2, 3)
        assertEquals(WriteResult.TargetNotEmpty, files.write(URI, backup))
        files.discardIfEmpty(URI)
        assertArrayEquals(byteArrayOf(1, 2, 3), stored)
    }

    @Test
    fun `a write that fails halfway leaves no incomplete copy`() = runTest {
        failAfter = 50
        assertEquals(WriteResult.Failed, files.write(URI, backup))
        assertNull(stored)
    }

    @Test
    fun `a copy stored incomplete without any error is detected`() = runTest {
        lostBytes = 1
        assertEquals(WriteResult.Failed, files.write(URI, backup))
        assertNull(stored)
    }

    @Test
    fun `a copy that cannot be read back is kept but reported as unverified`() = runTest {
        var reads = 0
        readable = { reads++ == 0 } // only the check that the document is empty
        assertEquals(WriteResult.SavedUnverified, files.write(URI, backup))
        assertArrayEquals(backup, stored)
    }

    @Test
    fun `a new document served late is still written`() = runTest {
        var reads = 0
        readable = { reads++ >= 2 }
        assertEquals(WriteResult.Saved, files.write(URI, backup))
    }

    @Test
    fun `a file that is not JSON is rejected without reading it whole`() = runTest {
        var served = 0
        val video = object : InputStream() {
            override fun read(): Int = 0.also { served++ }
        }
        shadowOf(context.contentResolver).registerInputStreamSupplier(Uri.parse(URI)) { video }

        assertTrue(files.read(URI).exceptionOrNull() is BackupError.InvalidFile)
        assertEquals(1, served)
    }

    @Test
    fun `an unused empty document is deleted`() = runTest {
        files.discardIfEmpty(URI)
        assertNull(stored)
    }

    private companion object {
        const val URI = "content://docs/document/1"
    }
}
