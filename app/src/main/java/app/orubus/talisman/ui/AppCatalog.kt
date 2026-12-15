package app.orubus.talisman.ui

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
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
                    .filter { it.activityInfo.packageName != context.packageName }
                    .distinctBy { it.activityInfo.packageName }
                    .mapNotNull { ari ->
                        runCatching {
                            val label: String = ari.loadLabel(pm).toString()
                            val icon: Drawable = ari.loadIcon(pm)
                            val bmp = runCatching { icon.toBitmap(48, 48).asImageBitmap() }
                                .getOrNull()
                            AppEntry(ari.activityInfo.packageName, label, bmp)
                        }.getOrNull()
                    }
                    .sortedBy { it.label.lowercase() }
                    .toList()
            } catch (_: Exception) {
                emptyList()
            }
            if (entries.isNotEmpty()) cache = entries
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
