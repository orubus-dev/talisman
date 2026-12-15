package dev.orubus.talisman.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Secrets live as PBKDF2-SHA256 hashes (210k iterations, per-secret salt)
 * inside Keystore-backed EncryptedSharedPreferences. Plaintext never touches
 * disk, and the hashing parameters are deliberately expensive so leaked
 * hashes are impractical to brute-force.
 */
object SecretStore {

    enum class Type(val id: String) { PIN("pin"), PASSWORD("password"), PATTERN("pattern") }

    private const val FILE = "talisman_secure"
    private const val K_TYPE = "secret_type"
    private const val K_SALT = "secret_salt"
    private const val K_HASH = "secret_hash"
    private const val K_ATTEMPTS = "failed_attempts"
    private const val K_INTRUDER_PREFIX = "intruder_"

    private fun prefs(ctx: Context): SharedPreferences {
        val master = MasterKey.Builder(ctx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            ctx, FILE, master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun hasSecret(ctx: Context): Boolean = prefs(ctx).getString(K_TYPE, null) != null

    fun secretType(ctx: Context): Type? =
        prefs(ctx).getString(K_TYPE, null)?.let { id -> Type.entries.firstOrNull { it.id == id } }

    fun saveSecret(ctx: Context, type: Type, raw: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(normalize(type, raw), salt)
        prefs(ctx).edit()
            .putString(K_TYPE, type.id)
            .putString(K_SALT, android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP))
            .putString(K_HASH, android.util.Base64.encodeToString(hash, android.util.Base64.NO_WRAP))
            .putInt(K_ATTEMPTS, 0)
            .apply()
    }

    fun verify(ctx: Context, type: Type, raw: String): Boolean {
        val p = prefs(ctx)
        val saltB64 = p.getString(K_SALT, null) ?: return false
        val hashB64 = p.getString(K_HASH, null) ?: return false
        val salt = android.util.Base64.decode(saltB64, android.util.Base64.NO_WRAP)
        val expected = android.util.Base64.decode(hashB64, android.util.Base64.NO_WRAP)
        val actual = pbkdf2(normalize(type, raw), salt)
        return MessageDigest.isEqual(expected, actual)
    }

    fun failedAttempts(ctx: Context): Int = prefs(ctx).getInt(K_ATTEMPTS, 0)

    /** Returns the new attempt count. */
    fun registerFailure(ctx: Context): Int {
        val p = prefs(ctx)
        val n = p.getInt(K_ATTEMPTS, 0) + 1
        p.edit().putInt(K_ATTEMPTS, n).apply()
        return n
    }

    fun resetAttempts(ctx: Context) = prefs(ctx).edit().putInt(K_ATTEMPTS, 0).apply()

    // ---- intruder photo records: "file|timestamp|package" ----

    fun addIntruderRecord(ctx: Context, file: String, pkg: String) {
        val p = prefs(ctx)
        val set = p.getStringSet(K_INTRUDER_PREFIX + "records", emptySet()) ?: emptySet()
        p.edit().putStringSet(
            K_INTRUDER_PREFIX + "records",
            set + "$file|${System.currentTimeMillis()}|$pkg"
        ).apply()
    }

    fun intruderRecords(ctx: Context): List<IntruderRecord> =
        (prefs(ctx).getStringSet(K_INTRUDER_PREFIX + "records", emptySet()) ?: emptySet())
            .mapNotNull { s ->
                val parts = s.split("|")
                if (parts.size == 3) IntruderRecord(parts[0], parts[1].toLongOrNull() ?: 0L, parts[2]) else null
            }
            .sortedByDescending { it.timestamp }

    fun removeIntruderRecord(ctx: Context, file: String) {
        val p = prefs(ctx)
        val set = p.getStringSet(K_INTRUDER_PREFIX + "records", emptySet()) ?: emptySet()
        p.edit().putStringSet(
            K_INTRUDER_PREFIX + "records",
            set.filterNot { it.startsWith("$file|") }.toSet()
        ).apply()
        java.io.File(ctx.filesDir, "intruders/$file").delete()
    }

    data class IntruderRecord(val file: String, val timestamp: Long, val pkg: String)

    // ---- crypto ----

    private fun normalize(type: Type, raw: String): String = when (type) {
        Type.PATTERN -> raw.trim('.').split('.').filter { it.isNotBlank() }.joinToString("-")
        else -> raw
    }

    private fun pbkdf2(raw: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(raw.toCharArray(), salt, 210_000, 256))
            .encoded
}
