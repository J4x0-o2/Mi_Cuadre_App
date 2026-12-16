package com.micuadre.app.data.backup

import androidx.room.withTransaction
import com.micuadre.app.data.local.MiCuadreDatabase
import com.micuadre.app.domain.backup.ActiveShiftException
import com.micuadre.app.domain.backup.BackupRepository
import com.micuadre.app.domain.backup.DataChangedException
import com.micuadre.app.domain.backup.OpenedBackup
import com.micuadre.app.domain.repository.ThemePreferenceRepository
import com.micuadre.app.util.Clock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class BackupRepositoryImpl @Inject constructor(
    private val db: MiCuadreDatabase,
    private val themes: ThemePreferenceRepository,
    private val clock: Clock
) : BackupRepository {

    private val dao = db.backupDao()

    override suspend fun hasActiveShift(): Boolean = dao.openSessions() > 0

    override suspend fun export(password: String?): Result<ByteArray> = inBackground {
        val tables = db.withTransaction {
            if (hasActiveShift()) throw ActiveShiftException()
            readTables()
        }
        val content = BackupContent(createdAt = clock.nowMs(), theme = themes.themeMode.first(), tables = tables)
        BackupCodec.encode(content, password).also { bytes ->
            check(BackupCodec.decode(bytes, password) == content) { "The backup does not read back identical" }
        }
    }

    override suspend fun encode(backup: OpenedBackup): Result<ByteArray> =
        inBackground { BackupCodec.encode(backup as BackupContent, password = null) }

    override suspend fun currentDataMatches(backup: OpenedBackup): Boolean =
        withContext(Dispatchers.IO) { readTables().hasSameRowsAs((backup as BackupContent).tables) }

    override suspend fun open(bytes: ByteArray, password: String?): Result<OpenedBackup> =
        inBackground { BackupCodec.decode(bytes, password) }

    override suspend fun replaceData(backup: OpenedBackup, previous: OpenedBackup): Result<Unit> = inBackground {
        val tables = (backup as BackupContent).tables
        db.withTransaction {
            // Inside the transaction nobody else can write, so nothing can slip in after this check.
            if (!readTables().hasSameRowsAs((previous as BackupContent).tables)) throw DataChangedException()
            dao.deleteSessions()
            dao.deleteDeductions()
            dao.deletePlatforms()
            dao.insertPlatforms(tables.platforms)
            dao.insertDeductions(tables.deductions)
            dao.insertSessions(tables.sessions)
            dao.insertTrips(tables.trips)
            dao.insertIntervals(tables.intervals)
            dao.insertSessionDeductions(tables.sessionDeductions)
            skipUsedTripIds()
            // Throwing here rolls everything back: the old data is only gone once the new one is proven.
            check(readTables().hasSameRowsAs(tables)) { "The restored data does not match the backup" }
        }
    }

    /**
     * FlowTa identifies each income by its trip id and drops repeated ones. Trips recorded after the
     * backup was made are not in it, so the next ids could repeat theirs and those incomes would be
     * lost. Counting on from the current time in seconds is always ahead: no one ends a trip per second.
     */
    private fun skipUsedTripIds() {
        val sqlite = db.openHelper.writableDatabase
        val floor = arrayOf<Any?>(clock.nowMs() / 1_000)
        // SQLite only has a row here once the table has had one.
        sqlite.execSQL(
            "INSERT INTO sqlite_sequence (name, seq) SELECT 'trips', 0 " +
                "WHERE NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = 'trips')"
        )
        sqlite.execSQL("UPDATE sqlite_sequence SET seq = MAX(seq, ?) WHERE name = 'trips'", floor)
    }

    private suspend fun readTables(): BackupTables = db.withTransaction {
        BackupTables(
            platforms = dao.platforms(),
            deductions = dao.deductions(),
            sessions = dao.sessions(),
            trips = dao.trips(),
            intervals = dao.intervals(),
            sessionDeductions = dao.sessionDeductions()
        )
    }

    private suspend fun <T> inBackground(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
