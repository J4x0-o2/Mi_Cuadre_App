package com.micuadre.app.domain.backup

enum class WriteResult {
    /** Written, read back and identical. */
    Saved,

    /** Written without errors, but the provider did not let the app read it back. */
    SavedUnverified,

    /** The target already had content. It was not touched. */
    TargetNotEmpty,
    Failed
}

/** The document the user picked, wherever it lives (phone, Drive or any other provider). */
interface BackupFiles {
    suspend fun read(uri: String): Result<ByteArray>

    /**
     * Writes only into an empty document: a failure halfway must never destroy an earlier copy.
     * A document that could not be written completely is deleted.
     */
    suspend fun write(uri: String, bytes: ByteArray): WriteResult

    /** Deletes the document only when it is empty: the picker creates it before anything is written. */
    suspend fun discardIfEmpty(uri: String)
}
