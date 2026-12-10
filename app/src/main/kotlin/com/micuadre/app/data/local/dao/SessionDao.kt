package com.micuadre.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.micuadre.app.data.local.entity.SessionEntity
import com.micuadre.app.data.local.entity.SessionWithActivityEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Insert
    suspend fun insert(entity: SessionEntity): Long

    @Query("UPDATE sessions SET endedAt = :endedAt WHERE id = :id")
    suspend fun endSession(id: Long, endedAt: Long)

    @Query("SELECT * FROM sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun activeSession(): SessionEntity?

    /** Id of the open session, re-emitted whenever the sessions table changes. */
    @Query("SELECT id FROM sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveSessionId(): Flow<Long?>

    @Query("SELECT * FROM sessions WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): SessionEntity?

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    /** Start of the oldest session, or null when there are none. */
    @Query("SELECT MIN(startedAt) FROM sessions")
    fun observeEarliestStart(): Flow<Long?>

    @Query("SELECT * FROM sessions WHERE startedAt >= :fromMs AND startedAt < :toMs ORDER BY startedAt ASC")
    fun observeStartedBetween(fromMs: Long, toMs: Long): Flow<List<SessionEntity>>

    /**
     * Sessions started in the range with their trips and intervals. One query observing all three
     * tables, so a collector never sees trips from one write and intervals from another.
     */
    @Transaction
    @Query("SELECT * FROM sessions WHERE startedAt >= :fromMs AND startedAt < :toMs ORDER BY startedAt ASC")
    fun observeActivityStartedBetween(fromMs: Long, toMs: Long): Flow<List<SessionWithActivityEntity>>
}
