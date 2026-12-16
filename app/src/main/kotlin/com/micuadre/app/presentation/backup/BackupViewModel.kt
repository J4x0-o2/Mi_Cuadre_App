package com.micuadre.app.presentation.backup

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micuadre.app.R
import com.micuadre.app.domain.backup.ActiveShiftException
import com.micuadre.app.domain.backup.BackupError
import com.micuadre.app.domain.backup.BackupFiles
import com.micuadre.app.domain.backup.BackupRepository
import com.micuadre.app.domain.backup.OpenedBackup
import com.micuadre.app.domain.backup.RestoreBackupUseCase
import com.micuadre.app.domain.backup.RestoreJournal
import com.micuadre.app.domain.backup.WriteResult
import com.micuadre.app.util.Clock
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Export, restore and undo. Each one is refused at the first tap while a shift is open; the engine
 * checks again, because a shift can start from the bubble while a file picker is on screen.
 */
@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backups: BackupRepository,
    private val files: BackupFiles,
    private val restoreBackup: RestoreBackupUseCase,
    private val journal: RestoreJournal,
    private val clock: Clock,
    private val zone: ZoneId
) : ViewModel() {

    private val _state = MutableStateFlow(BackupState())
    val state = _state.asStateFlow()

    private val _effects = Channel<BackupEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    /** Password of the export waiting for its target; null when there is none, empty means no encryption. */
    private var exportPassword: String? = null
    private var restoreBytes: ByteArray? = null
    private var opened: OpenedBackup? = null

    init {
        journal.hasPrevious
            .onEach { available -> _state.update { it.copy(canUndoRestore = available) } }
            .launchIn(viewModelScope)
    }

    fun onExportClicked() = withoutActiveShift { show(BackupStep.ChoosePassword) }

    fun onRestoreClicked() = withoutActiveShift { _effects.trySend(BackupEffect.PickRestoreSource) }

    fun onUndoRestoreClicked() = withoutActiveShift {
        load { runCatching { checkNotNull(journal.previous()) { "There is nothing to undo" } } }
    }

    /** An empty [password] exports without encryption. */
    fun onPasswordChosen(password: String) {
        exportPassword = password
        show(null)
        val today = Instant.ofEpochMilli(clock.nowMs()).atZone(zone).toLocalDate()
        _effects.trySend(BackupEffect.PickExportTarget("MiCuadre-copia-$today.json"))
    }

    /** [uri] is null when the user closed the picker. */
    fun onExportTargetPicked(uri: String?) {
        val password = exportPassword
        exportPassword = null
        if (uri == null) return
        show(BackupStep.Working(R.string.backup_saving))
        viewModelScope.launch {
            // Android killed the app behind the picker and the password is gone: writing now could
            // silently save an unencrypted copy of data the user wanted protected.
            if (password == null) {
                files.discardIfEmpty(uri)
                show(exportFinished(WriteResult.Failed))
                return@launch
            }
            show(
                backups.export(password.ifEmpty { null }).fold(
                    onSuccess = { exportFinished(files.write(uri, it)) },
                    onFailure = {
                        Log.w(TAG, "Could not create the backup", it)
                        files.discardIfEmpty(uri)
                        if (it is ActiveShiftException) SHIFT_OPEN else exportFinished(WriteResult.Failed)
                    }
                )
            )
        }
    }

    /** [uri] is null when the user closed the picker. */
    fun onRestoreSourcePicked(uri: String?) {
        if (uri != null) load { files.read(uri) }
    }

    fun onPasswordEntered(password: String) {
        val bytes = restoreBytes ?: return
        show(BackupStep.Working(R.string.backup_reading))
        viewModelScope.launch { openBytes(bytes, password) }
    }

    fun onRestoreConfirmed() {
        val backup = opened ?: return
        forgetRestore()
        show(BackupStep.Working(R.string.backup_restoring))
        viewModelScope.launch {
            show(
                restoreBackup(backup).fold(
                    onSuccess = {
                        BackupStep.Finished(R.string.backup_restored_title, R.string.backup_restored_message)
                    },
                    onFailure = {
                        if (it is ActiveShiftException) SHIFT_OPEN
                        else BackupStep.Finished(R.string.backup_restore_failed_title, R.string.backup_restore_failed_message)
                    }
                )
            )
        }
    }

    fun onDismiss() {
        if (_state.value.step is BackupStep.Working) return
        forgetRestore()
        show(null)
    }

    private fun withoutActiveShift(action: () -> Unit) {
        viewModelScope.launch {
            val active = try {
                backups.hasActiveShift()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not check for an open shift", e)
                false // The engine checks again before touching anything.
            }
            if (active) show(SHIFT_OPEN) else action()
        }
    }

    private fun exportFinished(result: WriteResult) = when (result) {
        WriteResult.Saved -> BackupStep.Finished(R.string.backup_saved_title, R.string.backup_saved_message)
        WriteResult.SavedUnverified ->
            BackupStep.Finished(R.string.backup_unverified_title, R.string.backup_unverified_message)
        WriteResult.TargetNotEmpty -> BackupStep.Finished(R.string.backup_exists_title, R.string.backup_exists_message)
        WriteResult.Failed -> BackupStep.Finished(R.string.backup_save_failed_title, R.string.backup_save_failed_message)
    }

    private fun load(source: suspend () -> Result<ByteArray>) {
        show(BackupStep.Working(R.string.backup_reading))
        viewModelScope.launch {
            source()
                .onSuccess { bytes ->
                    restoreBytes = bytes
                    openBytes(bytes, password = null)
                }
                .onFailure(::showReadError)
        }
    }

    private suspend fun openBytes(bytes: ByteArray, password: String?) {
        backups.open(bytes, password)
            .onSuccess {
                opened = it
                show(BackupStep.ConfirmRestore(it.summary))
            }
            .onFailure { error ->
                when (error) {
                    is BackupError.PasswordRequired -> show(BackupStep.EnterPassword(wasWrong = false))
                    is BackupError.WrongPassword -> show(BackupStep.EnterPassword(wasWrong = true))
                    else -> showReadError(error)
                }
            }
    }

    private fun showReadError(error: Throwable) {
        Log.w(TAG, "Could not open the backup", error)
        forgetRestore()
        show(
            BackupStep.Finished(
                R.string.backup_open_failed_title,
                when (error) {
                    is BackupError.InvalidFile -> R.string.backup_invalid_file
                    is BackupError.NewerVersion -> R.string.backup_newer_version
                    else -> R.string.backup_unreadable_file
                }
            )
        )
    }

    private fun forgetRestore() {
        restoreBytes = null
        opened = null
    }

    private fun show(step: BackupStep?) {
        _state.update { it.copy(step = step) }
    }

    private companion object {
        const val TAG = "Backup"
        val SHIFT_OPEN = BackupStep.Finished(R.string.backup_shift_open_title, R.string.backup_shift_open_message)
    }
}
