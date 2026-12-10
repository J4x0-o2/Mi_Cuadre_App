package com.micuadre.app.presentation

import com.micuadre.app.domain.model.ConnectedInterval
import com.micuadre.app.domain.model.ShiftState
import com.micuadre.app.domain.model.Trip
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/** Shift state plus the trips/total that belong to the current session. */
data class HomeSnapshot(
    val shiftState: ShiftState,
    val trips: List<Trip>,
    val totalMinor: Long,
    /** True while a session is open, including a paused (Disconnected) one. */
    val hasOpenShift: Boolean = false,
    /** Connected intervals of the session (pauses are the gaps between them). */
    val connectedIntervals: List<ConnectedInterval> = emptyList()
)

/**
 * Composes the shift-state stream with the live trips of the active session.
 *
 * Each new state or open-session id cancels the previous trips subscription (`flatMapLatest`),
 * so a never-completing trips flow can never stall later updates. The session id is observed
 * on its own because ending a paused shift republishes an equal [ShiftState.Disconnected],
 * which a [kotlinx.coroutines.flow.StateFlow] does not re-emit. The two sources update apart, so a
 * Connected or OnTrip state without an open session (Room behind the service, or ahead of it when a
 * connected shift ends) is skipped instead of shown as a shift with no trips.
 * A paused shift ([ShiftState.Disconnected] with an open session) keeps showing that
 * session's trips and total. With no open session, trips are empty and the total is zero.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun homeSnapshots(
    shiftState: Flow<ShiftState>,
    activeSessionId: Flow<Long?>,
    observeTrips: (Long) -> Flow<List<Trip>>,
    observeIntervals: (Long) -> Flow<List<ConnectedInterval>> = { flowOf(emptyList()) }
): Flow<HomeSnapshot> = combine(shiftState, activeSessionId, ::Pair)
    .filter { (state, sessionId) -> state is ShiftState.Disconnected || sessionId != null }
    .flatMapLatest { (state, sessionId) ->
        flow {
            if (sessionId == null) {
                emit(HomeSnapshot(state, emptyList(), 0L, hasOpenShift = false))
            } else {
                emitAll(
                    combine(observeTrips(sessionId), observeIntervals(sessionId)) { trips, intervals ->
                        HomeSnapshot(
                            shiftState = state,
                            trips = trips,
                            totalMinor = trips.sumOf { it.amountMinor ?: 0L },
                            hasOpenShift = true,
                            connectedIntervals = intervals
                        )
                    }
                )
            }
        }
    }
