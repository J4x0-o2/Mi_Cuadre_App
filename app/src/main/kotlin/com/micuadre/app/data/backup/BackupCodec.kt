package com.micuadre.app.data.backup

import com.micuadre.app.domain.backup.BackupError
import com.micuadre.app.domain.backup.BackupSummary
import com.micuadre.app.domain.backup.OpenedBackup
import com.micuadre.app.domain.model.ThemeMode
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.Base64
import org.json.JSONException
import org.json.JSONObject

data class BackupContent(
    val createdAt: Long,
    override val theme: ThemeMode,
    val tables: BackupTables
) : OpenedBackup {
    /** Counts what the user manages: deleted platforms and deductions only keep old shifts readable. */
    override val summary
        get() = BackupSummary(
            createdAt = createdAt,
            shifts = tables.sessions.size,
            trips = tables.trips.count { it.endedAt != null },
            platforms = tables.platforms.count { it.deletedAt == null },
            deductions = tables.deductions.count { it.deletedAt == null }
        )
}

/**
 * The backup file: a JSON document with the format name, its version and the content. With a
 * password the whole content travels encrypted and only the encryption parameters stay readable.
 * Without one the content is text with its checksum, so a damaged or hand-edited copy is rejected.
 * The checksum is not proof of origin: anyone who reads this code can compute it.
 *
 * Raise [VERSION] when older app versions could not read the file, and keep reading previous ones.
 */
object BackupCodec {
    const val VERSION = 1
    private const val FORMAT = "micuadre-backup"

    fun encode(content: BackupContent, password: String?): ByteArray {
        val body = JSONObject()
            .put("createdAt", content.createdAt)
            .put("theme", content.theme.name)
            .put("tables", content.tables.toJson())
        val file = JSONObject().put("format", FORMAT).put("version", VERSION)
        if (password == null) {
            val text = body.toString()
            file.put("sha256", sha256(text)).put("content", text)
        } else {
            file.put("encrypted", BackupCrypto.encrypt(body.toString().toByteArray(), password).toJson())
        }
        return file.toString().toByteArray()
    }

    /** Throws a [BackupError] when the file cannot be used. */
    fun decode(bytes: ByteArray, password: String?): BackupContent =
        try {
            val file = JSONObject(String(bytes, Charsets.UTF_8))
            if (file.optString("format") != FORMAT) throw BackupError.InvalidFile()
            if (file.getInt("version") > VERSION) throw BackupError.NewerVersion()
            val body = file.optJSONObject("encrypted")?.let { decrypt(it, password) } ?: intactContent(file)
            BackupContent(
                createdAt = body.getLong("createdAt"),
                theme = theme(body.getString("theme")),
                tables = BackupTables.fromJson(body.getJSONObject("tables"))
            )
        } catch (e: JSONException) {
            throw BackupError.InvalidFile().apply { initCause(e) }
        }

    private fun intactContent(file: JSONObject): JSONObject {
        val text = file.getString("content")
        if (file.getString("sha256") != sha256(text)) throw BackupError.InvalidFile()
        return JSONObject(text)
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun decrypt(json: JSONObject, password: String?): JSONObject {
        val encrypted = try {
            EncryptedBytes(
                iterations = json.getInt("iterations"),
                salt = json.bytes("salt"),
                iv = json.bytes("iv"),
                data = json.bytes("data")
            )
        } catch (e: IllegalArgumentException) { // not Base64
            throw BackupError.InvalidFile().apply { initCause(e) }
        }
        if (encrypted.iterations !in BackupCrypto.ACCEPTED_ITERATIONS || encrypted.salt.isEmpty() || encrypted.iv.isEmpty()) {
            throw BackupError.InvalidFile()
        }
        if (password.isNullOrEmpty()) throw BackupError.PasswordRequired()
        val plain = try {
            BackupCrypto.decrypt(encrypted, password)
        } catch (e: GeneralSecurityException) {
            throw BackupError.WrongPassword().apply { initCause(e) }
        }
        return JSONObject(String(plain, Charsets.UTF_8))
    }

    private fun EncryptedBytes.toJson() = JSONObject()
        .put("iterations", iterations)
        .put("salt", Base64.getEncoder().encodeToString(salt))
        .put("iv", Base64.getEncoder().encodeToString(iv))
        .put("data", Base64.getEncoder().encodeToString(data))

    private fun JSONObject.bytes(name: String): ByteArray = Base64.getDecoder().decode(getString(name))

    private fun theme(name: String): ThemeMode =
        ThemeMode.entries.find { it.name == name } ?: throw JSONException("Unknown theme: $name")
}
