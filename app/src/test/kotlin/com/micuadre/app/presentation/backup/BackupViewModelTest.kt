package com.micuadre.app.presentation.backup

import com.micuadre.app.R
import com.micuadre.app.domain.backup.ActiveShiftException
import com.micuadre.app.domain.backup.BackupError
import com.micuadre.app.domain.backup.BackupFiles
import com.micuadre.app.domain.backup.BackupRepository
import com.micuadre.app.domain.backup.BackupSummary
import com.micuadre.app.domain.backup.OpenedBackup
import com.micuadre.app.domain.backup.RestoreBackupUseCase
import com.micuadre.app.domain.backup.RestoreJournal
import com.micuadre.app.domain.backup.WriteResult
import com.micuadre.app.domain.model.ThemeMode
import com.micuadre.app.domain.repository.ThemePreferenceRepository
import com.micuadre.app.util.FakeClock
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupViewModelTest {

    private val bytes = byteArrayOf(1, 2, 3)
    private val summary = BackupSummary(createdAt = 1, shifts = 2, trips = 3, platforms = 4, deductions = 5)
    private val backup = object : OpenedBackup {
        override val summary = this@BackupViewModelTest.summary
        override val theme = ThemeMode.DARK
    }

    private val backups = object : BackupRepository {
        var activeShift = false
        var exportError: Exception? = null
        var replaceError: Exception? = null
        var openResult: (String?) -> Result<OpenedBackup> = { Result.success(backup) }
        val exportedWith = mutableListOf<String?>()
        var replacements = 0

        override suspend fun hasActiveShift() = activeShift
        override suspend fun export(password: String?): Result<ByteArray> {
            if (activeShift) return Result.failure(ActiveShiftException())
            exportError?.let { return Result.failure(it) }
            exportedWith += password
            return Result.success(bytes)
        }
        override suspend fun open(bytes: ByteArray, password: String?) = openResult(password)
        override suspend fun encode(backup: OpenedBackup) = Result.success(bytes)
        override suspend fun replaceData(backup: OpenedBackup, previous: OpenedBackup): Result<Unit> {
            replaceError?.let { return Result.failure(it) }
            replacements++
            return Result.success(Unit)
        }
        override suspend fun currentDataMatches(backup: OpenedBackup) = true
    }

    private val files = object : BackupFiles {
        var result = WriteResult.Saved
        val written = mutableListOf<String>()
        val discarded = mutableListOf<String>()
        var reads = 0
        override suspend fun read(uri: String): Result<ByteArray> {
            reads++
            return Result.success(bytes)
        }
        override suspend fun write(uri: String, bytes: ByteArray) = result.also { written += uri }
        override suspend fun discardIfEmpty(uri: String) { discarded += uri }
    }

    private val journal = object : RestoreJournal {
        override val hasPrevious = MutableStateFlow(false)
        override suspend fun begin(target: ByteArray, previous: ByteArray) = Unit
        override suspend fun pendingTarget(): ByteArray? = null
        override suspend fun pendingPrevious(): ByteArray? = null
        override suspend fun complete() { hasPrevious.value = true }
        override suspend fun abort() = Unit
        override suspend fun previous(): ByteArray = bytes
    }

    private val themes = object : ThemePreferenceRepository {
        override val themeMode = MutableStateFlow(ThemeMode.SYSTEM)
        override suspend fun setThemeMode(mode: ThemeMode) { themeMode.value = mode }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = BackupViewModel(
        backups, files, RestoreBackupUseCase(backups, journal, themes), journal,
        FakeClock(1_797_415_200_000L), ZoneOffset.UTC // 2026-12-16T10:00Z
    )

    private val BackupViewModel.step get() = state.value.step
    private val BackupViewModel.finishedTitle get() = (step as BackupStep.Finished).title

    @Test
    fun `exporting asks for a password, then for the place, then writes`() = runTest {
        val vm = viewModel()
        vm.onExportClicked()
        assertEquals(BackupStep.ChoosePassword, vm.step)

        vm.onPasswordChosen("clave")
        assertNull(vm.step)
        assertEquals(BackupEffect.PickExportTarget("MiCuadre-copia-2026-12-16.json"), vm.effects.first())

        vm.onExportTargetPicked(URI)
        assertEquals(listOf<String?>("clave"), backups.exportedWith)
        assertEquals(listOf(URI), files.written)
        assertEquals(R.string.backup_saved_title, vm.finishedTitle)
    }

    @Test
    fun `an empty password exports without encryption`() {
        val vm = viewModel()
        vm.onPasswordChosen("")
        vm.onExportTargetPicked(URI)
        assertEquals(listOf<String?>(null), backups.exportedWith)
    }

    @Test
    fun `with an open shift no option goes further than the warning`() {
        backups.activeShift = true
        for (tap in listOf(BackupViewModel::onExportClicked, BackupViewModel::onRestoreClicked, BackupViewModel::onUndoRestoreClicked)) {
            val vm = viewModel()
            tap(vm)
            assertEquals(R.string.backup_shift_open_title, vm.finishedTitle)
        }
        assertEquals(0, files.reads)
    }

    @Test
    fun `a shift started behind the pickers stops the export and the restore`() {
        val exporting = viewModel()
        exporting.onPasswordChosen("")
        val restoring = viewModel()
        restoring.onRestoreSourcePicked(URI)
        backups.activeShift = true

        exporting.onExportTargetPicked(URI)
        assertEquals(R.string.backup_shift_open_title, exporting.finishedTitle)
        assertTrue(files.written.isEmpty())
        assertEquals(listOf(URI), files.discarded)

        restoring.onRestoreConfirmed()
        assertEquals(R.string.backup_shift_open_title, restoring.finishedTitle)
        assertEquals(0, backups.replacements)
    }

    @Test
    fun `closing the pickers writes and reads nothing`() {
        val vm = viewModel()
        vm.onPasswordChosen("clave")
        vm.onExportTargetPicked(null)
        vm.onRestoreSourcePicked(null)
        assertNull(vm.step)
        assertTrue(files.written.isEmpty())
        assertEquals(0, files.reads)
    }

    @Test
    fun `an export whose process died behind the picker never writes an unprotected copy`() {
        val recreated = viewModel()
        recreated.onExportTargetPicked(URI)
        assertTrue(files.written.isEmpty())
        assertEquals(listOf(URI), files.discarded)
        assertEquals(R.string.backup_save_failed_title, recreated.finishedTitle)
    }

    @Test
    fun `saved, unverified, existing and failed copies are told apart`() {
        val titles = mapOf(
            WriteResult.Saved to R.string.backup_saved_title,
            WriteResult.SavedUnverified to R.string.backup_unverified_title,
            WriteResult.TargetNotEmpty to R.string.backup_exists_title,
            WriteResult.Failed to R.string.backup_save_failed_title
        )
        for ((result, title) in titles) {
            files.result = result
            val vm = viewModel()
            vm.onPasswordChosen("")
            vm.onExportTargetPicked(URI)
            assertEquals(title, vm.finishedTitle)
        }
    }

    @Test
    fun `restoring asks for the password until it is right and confirms before replacing`() {
        backups.openResult = { password ->
            when (password) {
                null -> Result.failure(BackupError.PasswordRequired())
                "buena" -> Result.success(backup)
                else -> Result.failure(BackupError.WrongPassword())
            }
        }
        val vm = viewModel()
        vm.onRestoreSourcePicked(URI)
        assertEquals(BackupStep.EnterPassword(wasWrong = false), vm.step)
        vm.onPasswordEntered("mala")
        assertEquals(BackupStep.EnterPassword(wasWrong = true), vm.step)
        vm.onPasswordEntered("buena")
        assertEquals(BackupStep.ConfirmRestore(summary), vm.step)
        assertEquals(0, backups.replacements)

        // The engine opens its own unencrypted copy of the current data.
        backups.openResult = { Result.success(backup) }
        vm.onRestoreConfirmed()
        assertEquals(1, backups.replacements)
        assertEquals(R.string.backup_restored_title, vm.finishedTitle)
        assertEquals(ThemeMode.DARK, themes.themeMode.value)
    }

    @Test
    fun `undo appears after a restore without reopening the app and also asks for confirmation`() {
        val vm = viewModel()
        assertFalse(vm.state.value.canUndoRestore)
        vm.onRestoreSourcePicked(URI)
        vm.onRestoreConfirmed()
        assertTrue(vm.state.value.canUndoRestore)

        vm.onUndoRestoreClicked()
        assertEquals(BackupStep.ConfirmRestore(summary), vm.step)
        assertEquals(1, backups.replacements)
    }

    @Test
    fun `cancelling the confirmation forgets the backup`() {
        val vm = viewModel()
        vm.onRestoreSourcePicked(URI)
        vm.onDismiss()
        vm.onRestoreConfirmed()
        assertNull(vm.step)
        assertEquals(0, backups.replacements)
    }

    @Test
    fun `unusable files and failed restores explain what happened`() {
        for ((error, message) in mapOf(
            BackupError.InvalidFile() to R.string.backup_invalid_file,
            BackupError.NewerVersion() to R.string.backup_newer_version
        )) {
            backups.openResult = { Result.failure(error) }
            val vm = viewModel()
            vm.onRestoreSourcePicked(URI)
            assertEquals(BackupStep.Finished(R.string.backup_open_failed_title, message), vm.step)
        }

        backups.openResult = { Result.success(backup) }
        backups.replaceError = IllegalStateException("boom")
        val vm = viewModel()
        vm.onRestoreSourcePicked(URI)
        vm.onRestoreConfirmed()
        assertEquals(
            BackupStep.Finished(R.string.backup_restore_failed_title, R.string.backup_restore_failed_message), vm.step
        )
    }

    private companion object {
        const val URI = "content://docs/document/1"
    }
}
