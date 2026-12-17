package com.micuadre.app.data.backup

import com.micuadre.app.domain.backup.RestoreJournal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class FileRestoreJournal(private val directory: File) : RestoreJournal {

    private val target = File(directory, "pending-target.json")
    private val pendingPrevious = File(directory, "pending-previous.json")
    private val previous = File(directory, "previous.json")

    private val _hasPrevious = MutableStateFlow(previous.exists())
    override val hasPrevious = _hasPrevious.asStateFlow()

    // The target goes last: its presence means that both copies are complete.
    override suspend fun begin(target: ByteArray, previous: ByteArray) = onDisk {
        writeAtomically(pendingPrevious, previous)
        writeAtomically(this.target, target)
    }

    override suspend fun pendingTarget(): ByteArray? = onDisk { target.readOrNull() }

    override suspend fun pendingPrevious(): ByteArray? = onDisk { pendingPrevious.readOrNull() }

    override suspend fun complete() = onDisk {
        if (pendingPrevious.exists()) pendingPrevious.moveTo(previous)
        target.deleteOrThrow()
        _hasPrevious.value = previous.exists()
    }

    override suspend fun abort() = onDisk {
        target.deleteOrThrow()
        pendingPrevious.deleteOrThrow()
    }

    override suspend fun previous(): ByteArray? = onDisk { previous.readOrNull() }

    /** Reaches the disk before taking its final name, so a crash never leaves a half-written copy. */
    private fun writeAtomically(file: File, bytes: ByteArray) {
        directory.mkdirs()
        val temporary = File(directory, "${file.name}.tmp")
        FileOutputStream(temporary).use {
            it.write(bytes)
            it.fd.sync()
        }
        if (!temporary.readBytes().contentEquals(bytes)) throw IOException("${file.name} was not stored correctly")
        temporary.moveTo(file)
    }

    private fun File.moveTo(destination: File) {
        if (!renameTo(destination)) throw IOException("Could not replace ${destination.name}")
    }

    private fun File.deleteOrThrow() {
        if (!delete() && exists()) throw IOException("Could not delete $name")
    }

    private fun File.readOrNull(): ByteArray? = if (exists()) readBytes() else null

    private suspend fun <T> onDisk(block: () -> T): T = withContext(Dispatchers.IO) { block() }
}
