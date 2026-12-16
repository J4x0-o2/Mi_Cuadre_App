package com.micuadre.app.domain.backup

import kotlinx.coroutines.flow.StateFlow

/**
 * Private storage that makes a restore recoverable. Before the data changes it keeps the target (to
 * finish an interrupted restore) and the replaced data (to undo it). Methods throw on I/O errors.
 */
interface RestoreJournal {
    /** Whether there is a finished restore to undo. */
    val hasPrevious: StateFlow<Boolean>

    /** Durably stores both copies. The copy of an earlier restore stays until [complete]. */
    suspend fun begin(target: ByteArray, previous: ByteArray)

    /** The target of a restore that neither completed nor aborted. */
    suspend fun pendingTarget(): ByteArray?

    /** The data that such a restore was replacing. */
    suspend fun pendingPrevious(): ByteArray?

    /** The restore is done: its replaced data becomes the copy to undo. Safe to repeat. */
    suspend fun complete()

    /** The restore did not happen: forgets it. */
    suspend fun abort()

    suspend fun previous(): ByteArray?
}
