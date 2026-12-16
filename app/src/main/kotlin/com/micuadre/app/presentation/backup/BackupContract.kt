package com.micuadre.app.presentation.backup

import androidx.annotation.StringRes
import com.micuadre.app.domain.backup.BackupSummary

/** The dialog on screen; null while idle or while the system file picker is open. */
sealed interface BackupStep {
    data object ChoosePassword : BackupStep
    data class Working(@StringRes val message: Int) : BackupStep
    data class EnterPassword(val wasWrong: Boolean) : BackupStep
    data class ConfirmRestore(val summary: BackupSummary) : BackupStep
    data class Finished(@StringRes val title: Int, @StringRes val message: Int) : BackupStep
}

data class BackupState(
    val step: BackupStep? = null,
    /** The data replaced by the last restore is still available. */
    val canUndoRestore: Boolean = false
)

sealed interface BackupEffect {
    data class PickExportTarget(val fileName: String) : BackupEffect
    data object PickRestoreSource : BackupEffect
}
