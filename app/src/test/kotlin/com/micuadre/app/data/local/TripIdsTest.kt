package com.micuadre.app.data.local

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.micuadre.app.data.local.entity.SessionEntity
import com.micuadre.app.data.local.entity.TripEntity
import com.micuadre.app.di.DatabaseModule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** FlowTa drops an income whose trip id it already has, so a reinstall must not start again at 1. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TripIdsTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val nowSeconds = System.currentTimeMillis() / 1_000

    private fun <T> withDatabase(block: suspend (MiCuadreDatabase) -> T): T {
        val db = DatabaseModule.provideDatabase(context)
        return try {
            runBlocking { block(db) }
        } finally {
            db.close()
        }
    }

    private suspend fun MiCuadreDatabase.addTrip(): Long {
        val session = sessionDao().insert(SessionEntity(startedAt = 1, endedAt = 2))
        return tripDao().insert(
            TripEntity(
                sessionId = session, platformId = 1, startedAt = 1, endedAt = 2,
                amountMinor = 100, paymentMethod = "CASH"
            )
        )
    }

    @Test
    fun `a clean install does not reuse the ids of an earlier one`() {
        assertTrue(withDatabase { it.addTrip() } > nowSeconds)
    }

    @Test
    fun `data brought back by the system with an old counter keeps its trips and moves the ids forward`() {
        // A database from before this rule: one trip with id 1 and the counter at 1.
        val old = withDatabase { db ->
            db.addTrip()
            db.openHelper.writableDatabase.execSQL("UPDATE trips SET id = 1")
            db.openHelper.writableDatabase.execSQL("UPDATE sqlite_sequence SET seq = 1 WHERE name = 'trips'")
            db.backupDao().trips()
        }

        withDatabase { db ->
            assertEquals(old, db.backupDao().trips())
            assertTrue(db.addTrip() > nowSeconds)
        }
    }

    @Test
    fun `opening again never moves the ids back`() {
        val first = withDatabase { it.addTrip() }
        assertTrue(withDatabase { it.addTrip() } > first)
    }
}
