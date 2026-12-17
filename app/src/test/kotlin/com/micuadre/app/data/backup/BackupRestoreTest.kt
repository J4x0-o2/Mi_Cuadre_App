package com.micuadre.app.data.backup

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.micuadre.app.data.local.MiCuadreDatabase
import com.micuadre.app.data.local.entity.ConnectedIntervalEntity
import com.micuadre.app.data.local.entity.DeductionEntity
import com.micuadre.app.data.local.entity.PendingFlowTaIncomeEntity
import com.micuadre.app.data.local.entity.PlatformEntity
import com.micuadre.app.data.local.entity.SessionDeductionEntity
import com.micuadre.app.data.local.entity.SessionEntity
import com.micuadre.app.data.local.entity.TripEntity
import com.micuadre.app.domain.backup.ActiveShiftException
import com.micuadre.app.domain.backup.BackupError
import com.micuadre.app.domain.backup.BackupRepository
import com.micuadre.app.domain.backup.BackupSummary
import com.micuadre.app.domain.backup.DataChangedException
import com.micuadre.app.domain.backup.OpenedBackup
import com.micuadre.app.domain.backup.RestoreBackupUseCase
import com.micuadre.app.domain.model.ThemeMode
import com.micuadre.app.domain.repository.ThemePreferenceRepository
import com.micuadre.app.util.FakeClock
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The real backup engine over in-memory Room databases. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRestoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** One installation of the app. */
    private inner class Phone(name: String) {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Application>(), MiCuadreDatabase::class.java
        ).allowMainThreadQueries().build()
        val theme = MutableStateFlow(ThemeMode.SYSTEM)
        val themes = object : ThemePreferenceRepository {
            override val themeMode = theme
            override suspend fun setThemeMode(mode: ThemeMode) { theme.value = mode }
        }
        val backups = BackupRepositoryImpl(db, themes, clock)
        val journalFolder: File = folder.newFolder(name)
        val journal = FileRestoreJournal(journalFolder)
        val restore = RestoreBackupUseCase(backups, journal, themes)

        suspend fun addShift(trips: Int, endedAt: Long? = T0 + HOUR): Long {
            val platform = db.platformDao().insert(PlatformEntity(name = "InDriver", visible = true, createdAt = T0))
            val deduction = db.deductionDao().insert(DeductionEntity(name = "Gasolina", visible = true, createdAt = T0))
            val session = db.sessionDao().insert(SessionEntity(startedAt = T0, endedAt = endedAt))
            db.backupDao().insertIntervals(
                listOf(ConnectedIntervalEntity(sessionId = session, startedAt = T0, endedAt = endedAt))
            )
            repeat(trips) { addTrip(session, platform) }
            db.backupDao().insertSessionDeductions(
                listOf(SessionDeductionEntity(sessionId = session, deductionId = deduction, amountMinor = 5_000))
            )
            return session
        }

        suspend fun addTrip(session: Long, platform: Long): Long = db.tripDao().insert(
            TripEntity(
                sessionId = session, platformId = platform, startedAt = T0, endedAt = T0 + 60_000,
                amountMinor = 12_000, paymentMethod = "CASH"
            )
        )

        suspend fun export(password: String? = null): ByteArray = backups.export(password).getOrThrow()
        suspend fun open(bytes: ByteArray, password: String? = null): OpenedBackup =
            backups.open(bytes, password).getOrThrow()

        suspend fun tripIds(): List<Long> = db.backupDao().trips().map { it.id }
    }

    private val clock = FakeClock(T0 + 2 * HOUR)
    private lateinit var phone: Phone
    private lateinit var other: Phone

    @Before
    fun setUp() {
        phone = Phone("phone")
        other = Phone("other")
    }

    @After
    fun tearDown() {
        phone.db.close()
        other.db.close()
    }

    @Test
    fun `a backup restores every row and the theme on another phone`() = runBlocking {
        phone.addShift(trips = 2)
        phone.theme.value = ThemeMode.DARK
        other.addShift(trips = 5)

        val backup = other.open(phone.export())
        assertEquals(BackupSummary(T0 + 2 * HOUR, shifts = 1, trips = 2, platforms = 1, deductions = 1), backup.summary)
        assertTrue(other.restore(backup).isSuccess)

        assertEquals(phone.db.backupDao().sessions(), other.db.backupDao().sessions())
        assertEquals(phone.db.backupDao().trips(), other.db.backupDao().trips())
        assertEquals(phone.db.backupDao().intervals(), other.db.backupDao().intervals())
        assertEquals(phone.db.backupDao().sessionDeductions(), other.db.backupDao().sessionDeductions())
        assertEquals(phone.db.backupDao().platforms(), other.db.backupDao().platforms())
        assertEquals(phone.db.backupDao().deductions(), other.db.backupDao().deductions())
        assertEquals(ThemeMode.DARK, other.theme.value)
    }

    @Test
    fun `a protected backup needs its password and does not show the data`() = runBlocking {
        phone.addShift(trips = 1)
        val bytes = phone.export(password = "clave")

        assertFalse(String(bytes).contains("InDriver"))
        assertTrue(phone.backups.open(bytes, null).exceptionOrNull() is BackupError.PasswordRequired)
        assertTrue(phone.backups.open(bytes, "otra").exceptionOrNull() is BackupError.WrongPassword)
        assertEquals(1, phone.open(bytes, "clave").summary.trips)
    }

    @Test
    fun `an open shift blocks exporting and restoring, and nothing changes`() = runBlocking {
        other.addShift(trips = 1)
        val bytes = other.export()
        phone.addShift(trips = 3, endedAt = null)

        assertTrue(phone.backups.hasActiveShift())
        assertTrue(phone.backups.export(null).exceptionOrNull() is ActiveShiftException)
        assertTrue(phone.restore(phone.open(bytes)).exceptionOrNull() is ActiveShiftException)
        assertEquals(3, phone.tripIds().size)
        assertNull(phone.journal.pendingTarget())
        assertFalse(phone.journal.hasPrevious.value)
    }

    @Test
    fun `a paused shift is also active`() = runBlocking {
        val session = phone.addShift(trips = 1, endedAt = null)
        phone.db.connectedIntervalDao().closeOpen(session, T0 + HOUR)

        assertTrue(phone.backups.export(null).exceptionOrNull() is ActiveShiftException)
    }

    @Test
    fun `restored trips are never queued for FlowTa and the waiting incomes stay`() = runBlocking {
        phone.addShift(trips = 2)
        phone.db.pendingFlowTaIncomeDao().enqueue(pending(tripId = 1))
        val bytes = phone.export()
        assertFalse(String(bytes).contains("pending"))

        val waiting = pending(tripId = 77)
        other.db.pendingFlowTaIncomeDao().enqueue(waiting)
        assertTrue(other.restore(other.open(bytes)).isSuccess)

        assertEquals(listOf(waiting), other.db.pendingFlowTaIncomeDao().oldest(10))
    }

    @Test
    fun `trips recorded after a restore never repeat an id already sent to FlowTa`() = runBlocking {
        val session = phone.addShift(trips = 2)
        val bytes = phone.export()
        val platform = phone.db.backupDao().platforms().single().id
        val sentLater = List(3) { phone.addTrip(session, platform) }

        // MiCuadre is reinstalled and the old copy is restored; FlowTa still has every income.
        assertTrue(other.restore(other.open(bytes)).isSuccess)
        val first = other.addTrip(session, platform)
        assertFalse(first in sentLater)

        // The same again later: not even the ids used after the first restore are repeated.
        clock.now += HOUR
        val third = Phone("third")
        assertTrue(third.restore(third.open(bytes)).isSuccess)
        assertTrue(third.addTrip(session, platform) > first)
        third.db.close()
    }

    @Test
    fun `restoring an empty backup also moves the trip ids forward`() = runBlocking {
        val bytes = phone.export()
        assertTrue(other.restore(other.open(bytes)).isSuccess)
        val session = other.addShift(trips = 1)
        assertTrue(session > 0 && other.tripIds().single() > clock.now / 1_000)
    }

    @Test
    fun `the last restore can be undone`() = runBlocking {
        phone.addShift(trips = 2)
        other.addShift(trips = 5)
        val before = other.db.backupDao().trips()
        other.restore(other.open(phone.export())).getOrThrow()
        assertTrue(other.journal.hasPrevious.value)

        other.restore(other.open(other.journal.previous()!!)).getOrThrow()

        assertEquals(before, other.db.backupDao().trips())
    }

    @Test
    fun `data recorded after the copy is not replaced`() = runBlocking {
        val backup = phone.open(phone.export())
        phone.addShift(trips = 1)

        assertTrue(phone.backups.replaceData(backup, previous = backup).exceptionOrNull() is DataChangedException)
        assertEquals(1, phone.tripIds().size)
    }

    @Test
    fun `a backup that cannot be stored leaves the current data intact`() = runBlocking {
        phone.addShift(trips = 2)
        val valid = phone.open(phone.export()) as BackupContent
        // Trips of a shift that is not in the file.
        val broken = valid.copy(tables = valid.tables.copy(sessions = emptyList()))
        other.addShift(trips = 5)

        assertTrue(other.restore(broken).isFailure)
        assertEquals(5, other.tripIds().size)
        assertNull(other.journal.pendingTarget())
        assertFalse(other.journal.hasPrevious.value)
    }

    @Test
    fun `a restore interrupted after replacing the data is finished on the next launch`() = runBlocking {
        phone.addShift(trips = 2)
        phone.theme.value = ThemeMode.LIGHT
        other.addShift(trips = 5)
        val target = other.open(phone.export())
        val previous = other.export()
        other.journal.begin(target = phone.export(), previous = previous)
        other.backups.replaceData(target, other.open(previous)).getOrThrow()

        other.restore.resumeInterrupted()

        assertEquals(ThemeMode.LIGHT, other.theme.value)
        assertTrue(other.journal.hasPrevious.value)
        assertNull(other.journal.pendingTarget())
    }

    @Test
    fun `a restore interrupted before replacing the data is forgotten`() = runBlocking {
        phone.addShift(trips = 2)
        other.addShift(trips = 5)
        other.journal.begin(target = phone.export(), previous = other.export())

        other.restore.resumeInterrupted()

        assertEquals(5, other.tripIds().size)
        assertFalse(other.journal.hasPrevious.value)
        assertNull(other.journal.pendingTarget())
    }

    @Test
    fun `an interrupted restore of unknown outcome keeps the old copy`() = runBlocking {
        phone.addShift(trips = 2)
        val previous = other.export()
        other.journal.begin(target = phone.export(), previous = previous)
        other.addShift(trips = 1)

        other.restore.resumeInterrupted()

        assertEquals(1, other.tripIds().size)
        assertTrue(other.journal.previous()!!.contentEquals(previous))
    }

    @Test
    fun `files that are not usable backups are rejected`() = runBlocking {
        phone.addShift(trips = 1)
        val text = String(phone.export())
        fun errorOf(file: String) = runBlocking { phone.backups.open(file.toByteArray(), null).exceptionOrNull() }

        assertTrue(errorOf("not json") is BackupError.InvalidFile)
        assertTrue(errorOf(text.replace("micuadre-backup", "flowta-backup")) is BackupError.InvalidFile)
        assertTrue(errorOf(text.replace("\"version\":1", "\"version\":2")) is BackupError.NewerVersion)
        // Even with a right checksum the values are checked.
        assertTrue(errorOf(text.withContent { it.replace("\"CASH\"", "\"CARD\"") }) is BackupError.InvalidFile)
        val open = text.withContent { it.replace("\"endedAt\":${T0 + HOUR}", "\"endedAt\":null") }
        assertTrue("a file with an open shift", errorOf(open) is BackupError.InvalidFile)
    }

    @Test
    fun `a copy edited or damaged after the export is rejected`() = runBlocking {
        phone.addShift(trips = 1)
        val text = String(phone.export())
        val edited = text.replace("12000", "99000")
        assertFalse(edited == text)

        assertTrue(phone.backups.open(edited.toByteArray(), null).exceptionOrNull() is BackupError.InvalidFile)
        val unsigned = JSONObject(text).apply { remove("sha256") }.toString()
        assertTrue(phone.backups.open(unsigned.toByteArray(), null).exceptionOrNull() is BackupError.InvalidFile)
        assertEquals(1, phone.open(text.toByteArray()).summary.trips)
    }

    /** Changes the content and signs it again. */
    private fun String.withContent(change: (String) -> String): String {
        val file = JSONObject(this)
        val content = change(file.getString("content"))
        assertFalse(content == file.getString("content"))
        val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray())
        return file.put("content", content).put("sha256", digest.joinToString("") { "%02x".format(it) }).toString()
    }

    private fun pending(tripId: Long) = PendingFlowTaIncomeEntity(
        tripId = tripId, amountMinor = 9_000, paymentMethod = "CASH", endedAt = T0, platformName = "Didi", createdAt = T0
    )

    private companion object {
        const val T0 = 1_700_000_000_000L
        const val HOUR = 3_600_000L
    }
}
