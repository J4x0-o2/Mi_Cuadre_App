package com.micuadre.app.presentation

import com.micuadre.app.domain.model.ConnectedInterval
import com.micuadre.app.domain.model.PaymentMethod
import com.micuadre.app.domain.model.ShiftState
import com.micuadre.app.domain.model.Trip
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeSnapshotFlowTest {

    private fun trip(id: Long, amount: Long) = Trip(
        id = id,
        sessionId = 7L,
        platformId = 2L, platformName = "Didi",
        startedAt = 1_000L,
        endedAt = 2_000L,
        amountMinor = amount,
        paymentMethod = PaymentMethod.CASH
    )

    @Test
    fun `later shift-state emissions are applied even though trips never complete`() = runTest {
        val states = MutableSharedFlow<ShiftState>()
        // Never-completing, like a Room Flow.
        val trips = MutableStateFlow(listOf(trip(1, 100L)))
        val seen = mutableListOf<HomeSnapshot>()

        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            homeSnapshots(states, activeSessionId = flowOf(7L), observeTrips = { trips }).toList(seen)
        }

        states.emit(ShiftState.Connected(connectedSinceMs = 10L))
        states.emit(ShiftState.OnTrip(connectedSinceMs = 10L, tripStartedAtMs = 20L))
        states.emit(ShiftState.Disconnected)

        assertEquals(ShiftState.Disconnected, seen.last().shiftState)
        assertTrue(seen.any { it.shiftState is ShiftState.OnTrip })
        job.cancel()
    }

    @Test
    fun `trips and total follow the live trips flow while connected`() = runTest {
        val states = MutableStateFlow<ShiftState>(ShiftState.Connected(connectedSinceMs = 10L))
        val trips = MutableStateFlow(listOf(trip(1, 100L)))
        val seen = mutableListOf<HomeSnapshot>()

        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            homeSnapshots(states, activeSessionId = flowOf(7L), observeTrips = { trips }).toList(seen)
        }
        assertEquals(100L, seen.last().totalMinor)

        trips.value = listOf(trip(1, 100L), trip(2, 250L))

        assertEquals(2, seen.last().trips.size)
        assertEquals(350L, seen.last().totalMinor)
        job.cancel()
    }

    @Test
    fun `a connected or on-trip state is never shown without its open session`() = runTest {
        val states = MutableStateFlow<ShiftState>(ShiftState.Disconnected)
        val openSession = MutableStateFlow<Long?>(null)
        val trips = MutableStateFlow(listOf(trip(1, 100L)))
        val seen = mutableListOf<HomeSnapshot>()

        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            homeSnapshots(states, activeSessionId = openSession, observeTrips = { trips }).toList(seen)
        }
        // Connecting: the service publishes Connected before Room reports the new session.
        states.value = ShiftState.Connected(connectedSinceMs = 10L)
        openSession.value = 7L
        // Ending while connected: Room reports the closed session before the service publishes Disconnected.
        openSession.value = null
        states.value = ShiftState.Disconnected

        assertTrue(seen.none { it.shiftState !is ShiftState.Disconnected && !it.hasOpenShift })
        assertEquals(ShiftState.Disconnected, seen.last().shiftState)
        assertFalse(seen.last().hasOpenShift)
        job.cancel()
    }

    @Test
    fun `paused shift keeps the open session trips and total`() = runTest {
        val states = MutableStateFlow<ShiftState>(ShiftState.Disconnected)
        val result = homeSnapshots(
            states,
            activeSessionId = flowOf(7L),
            observeTrips = { MutableStateFlow(listOf(trip(1, 100L), trip(2, 250L))) }
        ).firstSnapshot()

        assertEquals(2, result.trips.size)
        assertEquals(350L, result.totalMinor)
        assertTrue(result.hasOpenShift)
    }

    @Test
    fun `disconnected without an open session is empty`() = runTest {
        val states = MutableStateFlow<ShiftState>(ShiftState.Disconnected)
        val result = homeSnapshots(
            states,
            activeSessionId = flowOf(null),
            observeTrips = { error("must not be called") }
        ).firstSnapshot()

        assertTrue(result.trips.isEmpty())
        assertEquals(0L, result.totalMinor)
        assertFalse(result.hasOpenShift)
    }

    @Test
    fun `ending a paused shift clears the open shift although the state stays disconnected`() = runTest {
        val states = MutableStateFlow<ShiftState>(ShiftState.Disconnected)
        val openSession = MutableStateFlow<Long?>(7L)
        val seen = mutableListOf<HomeSnapshot>()

        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            homeSnapshots(states, activeSessionId = openSession, observeTrips = { MutableStateFlow(emptyList()) })
                .toList(seen)
        }
        assertTrue(seen.last().hasOpenShift)

        // The service ends the session and republishes Disconnected: an equal StateFlow value.
        openSession.value = null
        states.value = ShiftState.Disconnected

        assertFalse(seen.last().hasOpenShift)
        job.cancel()
    }

    private suspend fun Flow<HomeSnapshot>.firstSnapshot(): HomeSnapshot =
        first()

    @Test
    fun `snapshots carry the connected intervals of the session`() = runTest {
        val interval = ConnectedInterval(id = 1L, sessionId = 7L, startedAt = 1_000L, endedAt = null)
        val intervals = MutableStateFlow(listOf(interval))

        val snapshot = homeSnapshots(
            shiftState = MutableStateFlow<ShiftState>(ShiftState.Connected(connectedSinceMs = 10L)),
            activeSessionId = flowOf(7L),
            observeTrips = { MutableStateFlow(emptyList()) },
            observeIntervals = { intervals }
        ).first()

        assertEquals(listOf(interval), snapshot.connectedIntervals)
    }

    @Test
    fun `a new interval emission produces a new snapshot`() = runTest {
        val intervals = MutableStateFlow(emptyList<ConnectedInterval>())
        val seen = mutableListOf<HomeSnapshot>()

        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            homeSnapshots(
                shiftState = MutableStateFlow<ShiftState>(ShiftState.Connected(connectedSinceMs = 10L)),
                activeSessionId = flowOf(7L),
                observeTrips = { MutableStateFlow(emptyList()) },
                observeIntervals = { intervals }
            ).toList(seen)
        }
        intervals.value = listOf(ConnectedInterval(id = 1L, sessionId = 7L, startedAt = 1_000L, endedAt = 2_000L))

        assertEquals(1, seen.last().connectedIntervals.size)
        job.cancel()
    }

    @Test
    fun `without an open session there are no intervals`() = runTest {
        val snapshot = homeSnapshots(
            shiftState = MutableStateFlow<ShiftState>(ShiftState.Disconnected),
            activeSessionId = flowOf(null),
            observeTrips = { MutableStateFlow(emptyList()) }
        ).first()

        assertTrue(snapshot.connectedIntervals.isEmpty())
    }

    @Test
    fun `the total is the gross of the active session only and ignores unpriced trips`() = runTest {
        val asked = mutableListOf<Long>()
        val snapshot = homeSnapshots(
            shiftState = flowOf(ShiftState.Connected(connectedSinceMs = 1L)),
            activeSessionId = flowOf(7L),
            observeTrips = { id ->
                asked += id
                MutableStateFlow(listOf(trip(1, 100L), trip(2, 250L), trip(3, 0L).copy(amountMinor = null)))
            }
        ).first()

        assertEquals(listOf(7L), asked)
        assertEquals(350L, snapshot.totalMinor)
    }
}
