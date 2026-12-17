package com.micuadre.app.data.backup

import com.micuadre.app.data.local.entity.ConnectedIntervalEntity
import com.micuadre.app.data.local.entity.DeductionEntity
import com.micuadre.app.data.local.entity.PlatformEntity
import com.micuadre.app.data.local.entity.SessionDeductionEntity
import com.micuadre.app.data.local.entity.SessionEntity
import com.micuadre.app.data.local.entity.TripEntity
import com.micuadre.app.domain.model.PaymentMethod
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Every row a backup carries. Parents come before the rows that reference them. */
data class BackupTables(
    val platforms: List<PlatformEntity>,
    val deductions: List<DeductionEntity>,
    val sessions: List<SessionEntity>,
    val trips: List<TripEntity>,
    val intervals: List<ConnectedIntervalEntity>,
    val sessionDeductions: List<SessionDeductionEntity>
) {
    fun toJson(): JSONObject = JSONObject()
        .put("platforms", rows(platforms) { it.toJson() })
        .put("deductions", rows(deductions) { it.toJson() })
        .put("sessions", rows(sessions) { it.toJson() })
        .put("trips", rows(trips) { it.toJson() })
        .put("connected_intervals", rows(intervals) { it.toJson() })
        .put("session_deductions", rows(sessionDeductions) { it.toJson() })

    /** Ignores the order, which the database does not guarantee. */
    fun hasSameRowsAs(other: BackupTables): Boolean = allRows().zip(other.allRows()).all { (mine, theirs) ->
        mine.size == theirs.size && mine.toSet() == theirs.toSet()
    }

    private fun allRows(): List<List<Any>> =
        listOf(platforms, deductions, sessions, trips, intervals, sessionDeductions)

    companion object {
        /** Throws [JSONException] when a table or a column is missing or has an unusable value. */
        fun fromJson(tables: JSONObject) = BackupTables(
            platforms = tables.rows("platforms") { it.toPlatform() },
            deductions = tables.rows("deductions") { it.toDeduction() },
            sessions = tables.rows("sessions") { it.toSession() },
            trips = tables.rows("trips") { it.toTrip() },
            intervals = tables.rows("connected_intervals") { it.toInterval() },
            sessionDeductions = tables.rows("session_deductions") { it.toSessionDeduction() }
        )
    }
}

private fun <T> rows(rows: List<T>, toJson: (T) -> JSONObject): JSONArray =
    JSONArray().apply { rows.forEach { put(toJson(it)) } }

private fun <T> JSONObject.rows(table: String, read: (JSONObject) -> T): List<T> =
    getJSONArray(table).let { array -> List(array.length()) { read(array.getJSONObject(it)) } }

private fun JSONObject.optionalLong(column: String): Long? = if (isNull(column)) null else getLong(column)

/** The app reads this column as a [PaymentMethod]: an unknown name must not reach the database. */
private fun JSONObject.optionalPaymentMethod(column: String): String? {
    if (isNull(column)) return null
    val name = getString(column)
    if (PaymentMethod.entries.none { it.name == name }) throw JSONException("Unknown $column: $name")
    return name
}

private fun PlatformEntity.toJson() = JSONObject()
    .put("id", id)
    .put("name", name)
    .put("visible", visible)
    .put("createdAt", createdAt)
    .put("deletedAt", deletedAt ?: JSONObject.NULL)

private fun DeductionEntity.toJson() = JSONObject()
    .put("id", id)
    .put("name", name)
    .put("visible", visible)
    .put("usualAmountMinor", usualAmountMinor ?: JSONObject.NULL)
    .put("createdAt", createdAt)
    .put("deletedAt", deletedAt ?: JSONObject.NULL)

private fun SessionEntity.toJson() = JSONObject()
    .put("id", id)
    .put("startedAt", startedAt)
    .put("endedAt", endedAt ?: JSONObject.NULL)

private fun TripEntity.toJson() = JSONObject()
    .put("id", id)
    .put("sessionId", sessionId)
    .put("platformId", platformId ?: JSONObject.NULL)
    .put("startedAt", startedAt)
    .put("endedAt", endedAt ?: JSONObject.NULL)
    .put("amountMinor", amountMinor ?: JSONObject.NULL)
    .put("paymentMethod", paymentMethod ?: JSONObject.NULL)

private fun ConnectedIntervalEntity.toJson() = JSONObject()
    .put("id", id)
    .put("sessionId", sessionId)
    .put("startedAt", startedAt)
    .put("endedAt", endedAt ?: JSONObject.NULL)

private fun SessionDeductionEntity.toJson() = JSONObject()
    .put("id", id)
    .put("sessionId", sessionId)
    .put("deductionId", deductionId)
    .put("amountMinor", amountMinor)

private fun JSONObject.toPlatform() = PlatformEntity(
    id = getLong("id"),
    name = getString("name"),
    visible = getBoolean("visible"),
    createdAt = getLong("createdAt"),
    deletedAt = optionalLong("deletedAt")
)

private fun JSONObject.toDeduction() = DeductionEntity(
    id = getLong("id"),
    name = getString("name"),
    visible = getBoolean("visible"),
    usualAmountMinor = optionalLong("usualAmountMinor"),
    createdAt = getLong("createdAt"),
    deletedAt = optionalLong("deletedAt")
)

/** A backup is only made without an open shift, so every session in it has an end. */
private fun JSONObject.toSession() = SessionEntity(
    id = getLong("id"),
    startedAt = getLong("startedAt"),
    endedAt = getLong("endedAt")
)

private fun JSONObject.toTrip() = TripEntity(
    id = getLong("id"),
    sessionId = getLong("sessionId"),
    platformId = optionalLong("platformId"),
    startedAt = getLong("startedAt"),
    endedAt = optionalLong("endedAt"),
    amountMinor = optionalLong("amountMinor"),
    paymentMethod = optionalPaymentMethod("paymentMethod")
)

private fun JSONObject.toInterval() = ConnectedIntervalEntity(
    id = getLong("id"),
    sessionId = getLong("sessionId"),
    startedAt = getLong("startedAt"),
    endedAt = optionalLong("endedAt")
)

private fun JSONObject.toSessionDeduction() = SessionDeductionEntity(
    id = getLong("id"),
    sessionId = getLong("sessionId"),
    deductionId = getLong("deductionId"),
    amountMinor = getLong("amountMinor")
)
