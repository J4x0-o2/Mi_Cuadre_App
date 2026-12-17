package com.micuadre.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.micuadre.app.data.local.entity.ConnectedIntervalEntity
import com.micuadre.app.data.local.entity.DeductionEntity
import com.micuadre.app.data.local.entity.PlatformEntity
import com.micuadre.app.data.local.entity.SessionDeductionEntity
import com.micuadre.app.data.local.entity.SessionEntity
import com.micuadre.app.data.local.entity.TripEntity

/** Whole-table access for backups. `pending_flowta_income` is left out on purpose. */
@Dao
interface BackupDao {

    @Query("SELECT COUNT(*) FROM sessions WHERE endedAt IS NULL")
    suspend fun openSessions(): Int

    @Query("SELECT * FROM platforms")
    suspend fun platforms(): List<PlatformEntity>

    @Query("SELECT * FROM deductions")
    suspend fun deductions(): List<DeductionEntity>

    @Query("SELECT * FROM sessions")
    suspend fun sessions(): List<SessionEntity>

    @Query("SELECT * FROM trips")
    suspend fun trips(): List<TripEntity>

    @Query("SELECT * FROM connected_intervals")
    suspend fun intervals(): List<ConnectedIntervalEntity>

    @Query("SELECT * FROM session_deductions")
    suspend fun sessionDeductions(): List<SessionDeductionEntity>

    @Insert
    suspend fun insertPlatforms(rows: List<PlatformEntity>)

    @Insert
    suspend fun insertDeductions(rows: List<DeductionEntity>)

    @Insert
    suspend fun insertSessions(rows: List<SessionEntity>)

    @Insert
    suspend fun insertTrips(rows: List<TripEntity>)

    @Insert
    suspend fun insertIntervals(rows: List<ConnectedIntervalEntity>)

    @Insert
    suspend fun insertSessionDeductions(rows: List<SessionDeductionEntity>)

    /** Trips, intervals and shift expenses go with their session. */
    @Query("DELETE FROM sessions")
    suspend fun deleteSessions()

    @Query("DELETE FROM deductions")
    suspend fun deleteDeductions()

    @Query("DELETE FROM platforms")
    suspend fun deletePlatforms()
}
