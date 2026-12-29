package app.orubus.talisman.ui

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Installed-app catalog loaded strictly off the main thread.
 * This replaces the old synchronous queryIntentActivities + loadIcon scan that
 * blocked composition and made the app list show "not responding".
 * Icons are decoded to 48px bitmaps once and cached in memory.
 */
object AppCatalog {

    data class AppEntry(
        val pkg: String,
        val label: String,
        val icon: ImageBitmap?
    )

    @Volatile
    private var cache: List<AppEntry> = emptyList()

    val cached: List<AppEntry> get() = cache

    suspend fun load(context: Context, force: Boolean = false): List<AppEntry> {
        if (!force && cache.isNotEmpty()) return cache
        return withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val entries: List<AppEntry> = try {
                pm.queryIntentActivities(intent, 0)
                    .asSequence()
                    .mapNotNull { ari ->
                        val pkg = ari.activityInfo?.packageName ?: return@mapNotNull null
                        if (pkg == context.packageName) return@mapNotNull null
                        pkg to ari
                    }
                    .distinctBy { it.first }
                    .map { (pkg, ari) ->
                        // A malformed icon or label must not remove the package from search.
                        val label = runCatching { ari.loadLabel(pm)?.toString() }
                            .getOrNull()?.takeIf { it.isNotBlank() } ?: pkg
                        val bmp = runCatching { ari.loadIcon(pm).toBitmap(48, 48).asImageBitmap() }
                            .getOrNull()
                        AppEntry(pkg, label, bmp)
                    }
                    .sortedBy { it.label.lowercase() }
                    .toList()
            } catch (_: Exception) {
                return@withContext cache
            }
            cache = entries
            entries
        }
    }

    /** App icon + label for the lock screen header, off-thread. */
    suspend fun entry(context: Context, pkg: String): AppEntry? {
        val known = cache.firstOrNull { it.pkg == pkg }
        if (known != null) return known
        return withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                val bmp = runCatching {
                    pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
                }.getOrNull()
                AppEntry(pkg, label, bmp)
            }.getOrNull()
        }
    }
}
