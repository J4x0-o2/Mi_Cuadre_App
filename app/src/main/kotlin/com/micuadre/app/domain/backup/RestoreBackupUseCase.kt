package com.micuadre.app.domain.backup

import android.util.Log
import com.micuadre.app.domain.repository.ThemePreferenceRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Replaces current data with a backup, then applies its theme. Nothing changes until a verified copy
 * of the current data is stored, and leaving the screen does not interrupt it. If the process dies,
 * [resumeInterrupted] settles it on the next launch.
 */
class RestoreBackupUseCase @Inject constructor(
    private val backups: BackupRepository,
    private val journal: RestoreJournal,
    private val themes: ThemePreferenceRepository
) {
    /** Fails with [ActiveShiftException] while a shift is open. */
    suspend operator fun invoke(backup: OpenedBackup): Result<Unit> = withContext(NonCancellable) {
        mutex.withLock { restore(backup) }
    }

    private suspend fun restore(backup: OpenedBackup): Result<Unit> {
        var replaced = copyAndReplace(backup)
        var retries = MAX_RETRIES
        while (replaced.exceptionOrNull() is DataChangedException && retries-- > 0) replaced = copyAndReplace(backup)

        if (replaced.isSuccess) {
            finish(backup)
        } else {
            Log.w(TAG, "Restore failed; current data was kept", replaced.exceptionOrNull())
            bestEffort("forget the failed restore") { journal.abort() }
        }
        return replaced
    }

    // Exporting refuses an open shift, and replacing refuses data that changed since: no shift can slip in.
    private suspend fun copyAndReplace(backup: OpenedBackup): Result<Unit> = runCatching {
        val previous = backups.export(password = null).getOrThrow()
        journal.begin(target = backups.encode(backup).getOrThrow(), previous = previous)
        backups.replaceData(backup, previous = backups.open(previous, password = null).getOrThrow()).getOrThrow()
    }

    /** Runs at startup. Never throws. */
    suspend fun resumeInterrupted() = mutex.withLock {
        bestEffort("resume an interrupted restore") {
            val target = journal.pendingTarget() ?: return@bestEffort
            val previous = journal.pendingPrevious()
            when {
                matchesCurrentData(target) -> finish(backups.open(target, password = null).getOrThrow())
                previous != null && matchesCurrentData(previous) -> journal.abort()
                // A shift started before this ran, so it is unknown whether the data was replaced.
                // Current data stays; the copy may be the only one of the old data, so it is kept too.
                else -> journal.complete()
            }
        }
    }

    private suspend fun matchesCurrentData(bytes: ByteArray): Boolean =
        backups.open(bytes, password = null).getOrNull()?.let { backups.currentDataMatches(it) } ?: false

    /** The data is committed: what follows is best effort and never reports a failed restore. */
    private suspend fun finish(backup: OpenedBackup) {
        bestEffort("apply the theme") { themes.setThemeMode(backup.theme) }
        bestEffort("keep the replaced data") { journal.complete() }
    }

    private inline fun bestEffort(step: String, block: () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to $step", e)
        }
    }

    private companion object {
        const val TAG = "RestoreBackup"
        const val MAX_RETRIES = 3

        /** Startup and the Settings screen use different instances of this class. */
        val mutex = Mutex()
    }
}
