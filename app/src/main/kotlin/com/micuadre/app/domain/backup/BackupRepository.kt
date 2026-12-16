package com.micuadre.app.domain.backup

import com.micuadre.app.domain.model.ThemeMode

/** What a backup holds, shown to the user before replacing their data. */
data class BackupSummary(
    val createdAt: Long,
    val shifts: Int,
    val trips: Int,
    val platforms: Int,
    val deductions: Int
)

/** A backup already read, decrypted and validated. */
interface OpenedBackup {
    val summary: BackupSummary

    /** The only setting a backup carries: the bubble and FlowTa depend on permissions of each phone. */
    val theme: ThemeMode
}

sealed class BackupError : Exception() {
    /** Not a MiCuadre backup, or damaged. */
    class InvalidFile : BackupError()

    /** Written by a later version of MiCuadre. */
    class NewerVersion : BackupError()

    class PasswordRequired : BackupError()

    /** Wrong password, or an encrypted file that was altered: they cannot be told apart. */
    class WrongPassword : BackupError()
}

/** There is an open shift, connected or paused: its data is still changing. */
class ActiveShiftException : Exception()

/** Something was recorded after copying the data. */
class DataChangedException : Exception()

interface BackupRepository {
    /** Whether a shift is open; a paused one counts. */
    suspend fun hasActiveShift(): Boolean

    /**
     * Serializes all data; encrypted when [password] is not null. Fails unless the result reads back
     * identical, and with [ActiveShiftException] while a shift is open.
     */
    suspend fun export(password: String?): Result<ByteArray>

    /** Reads a backup without touching current data. Fails with a [BackupError]. */
    suspend fun open(bytes: ByteArray, password: String?): Result<OpenedBackup>

    /** Serializes an opened backup again, without a password. */
    suspend fun encode(backup: OpenedBackup): Result<ByteArray>

    /**
     * Atomically replaces every row with the ones in [backup], and checks that they were all stored
     * before making it permanent. All or nothing. Fails with [DataChangedException], changing nothing,
     * when current data is no longer the one in [previous]: replacing it would lose the difference.
     *
     * The incomes waiting for FlowTa are left alone, and restored trips are never queued for it.
     */
    suspend fun replaceData(backup: OpenedBackup, previous: OpenedBackup): Result<Unit>

    /** Whether the stored data is exactly the one in [backup]. */
    suspend fun currentDataMatches(backup: OpenedBackup): Boolean
}
