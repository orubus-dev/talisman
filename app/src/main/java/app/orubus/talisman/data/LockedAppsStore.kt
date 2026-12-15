package app.orubus.talisman.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "talisman_settings")

data class LockSettings(
    val biometricsEnabled: Boolean = true,
    val intruderSelfie: Boolean = false,
    val intruderThreshold: Int = 3,
    val relockDelayMs: Long = 0L,
    val shufflePad: Boolean = false
)

/** Lock screen appearance, editable via long-press on the lock screen. */
data class LockLook(
    val style: String = "frost",   // frost | clear | ink
    val showAppIcon: Boolean = true,
    val blur: Int = 30             // live blur radius for the native glass engine
)

/**
 * Non-secret preferences (DataStore). Secrets themselves never live here -
 * they are PBKDF2-hashed inside SecretStore's encrypted prefs.
 */
object LockedAppsStore {

    private val KEY_APPS = stringSetPreferencesKey("locked_apps")
    private val KEY_BIO = booleanPreferencesKey("biometrics_enabled")
    private val KEY_INTRUDER = booleanPreferencesKey("intruder_selfie")
    private val KEY_THRESHOLD = intPreferencesKey("intruder_threshold")
    private val KEY_RELOCK = longPreferencesKey("relock_delay_ms")
    private val KEY_SHUFFLE = booleanPreferencesKey("shuffle_pad")
    private val KEY_ACCENT = stringPreferencesKey("accent")
    private val KEY_LOOK_STYLE = stringPreferencesKey("look_style")
    private val KEY_LOOK_ICON = booleanPreferencesKey("look_show_icon")
    private val KEY_LOOK_BLUR = intPreferencesKey("look_blur")

    fun lockedAppsFlow(ctx: Context): Flow<Set<String>> =
        ctx.dataStore.data.map { it[KEY_APPS] ?: emptySet() }

    suspend fun setLockedApps(ctx: Context, apps: Set<String>) {
        ctx.dataStore.edit { it[KEY_APPS] = apps }
    }

    suspend fun addLockedApp(ctx: Context, pkg: String) {
        ctx.dataStore.edit { it[KEY_APPS] = (it[KEY_APPS] ?: emptySet()) + pkg }
    }

    suspend fun removeLockedApp(ctx: Context, pkg: String) {
        ctx.dataStore.edit { it[KEY_APPS] = (it[KEY_APPS] ?: emptySet()) - pkg }
    }

    fun settingsFlow(ctx: Context): Flow<LockSettings> =
        ctx.dataStore.data.map { p ->
            LockSettings(
                biometricsEnabled = p[KEY_BIO] ?: true,
                intruderSelfie = p[KEY_INTRUDER] ?: false,
                intruderThreshold = p[KEY_THRESHOLD] ?: 3,
                relockDelayMs = p[KEY_RELOCK] ?: 0L,
                shufflePad = p[KEY_SHUFFLE] ?: false
            )
        }

    fun accentFlow(ctx: Context): Flow<String> =
        ctx.dataStore.data.map { it[KEY_ACCENT] ?: "crimson" }

    suspend fun setAccent(ctx: Context, id: String) {
        ctx.dataStore.edit { it[KEY_ACCENT] = id }
    }

    fun lookFlow(ctx: Context): Flow<LockLook> =
        ctx.dataStore.data.map { p ->
            LockLook(
                style = p[KEY_LOOK_STYLE] ?: "frost",
                showAppIcon = p[KEY_LOOK_ICON] ?: true,
                blur = p[KEY_LOOK_BLUR] ?: 30
            )
        }

    suspend fun setLook(ctx: Context, look: LockLook) {
        ctx.dataStore.edit {
            it[KEY_LOOK_STYLE] = look.style
            it[KEY_LOOK_ICON] = look.showAppIcon
            it[KEY_LOOK_BLUR] = look.blur
        }
    }

    suspend fun setBiometrics(ctx: Context, on: Boolean) = ctx.dataStore.edit { it[KEY_BIO] = on }
    suspend fun setIntruderSelfie(ctx: Context, on: Boolean) = ctx.dataStore.edit { it[KEY_INTRUDER] = on }
    suspend fun setIntruderThreshold(ctx: Context, n: Int) = ctx.dataStore.edit { it[KEY_THRESHOLD] = n }
    suspend fun setRelockDelay(ctx: Context, ms: Long) = ctx.dataStore.edit { it[KEY_RELOCK] = ms }
    suspend fun setShufflePad(ctx: Context, on: Boolean) = ctx.dataStore.edit { it[KEY_SHUFFLE] = on }
}
