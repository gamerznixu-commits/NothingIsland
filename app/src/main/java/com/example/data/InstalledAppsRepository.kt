package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.util.ColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InstalledAppsRepository(private val context: Context) {

    private var cachedApps: List<InstalledAppInfo> = emptyList()

    suspend fun loadLaunchableApps(forceRefresh: Boolean = false): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            if (cachedApps.isNotEmpty() && !forceRefresh) return@withContext cachedApps
            val pm = context.packageManager
            val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(
                queryIntent,
                PackageManager.ResolveInfoFlags.of(0)
            )
            val apps = resolved
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                    val drawable = runCatching { info.loadIcon(pm) }.getOrNull()
                    val bmp = ColorExtractor.drawableToBitmap(drawable, targetSize = 72)
                    val dominant = ColorExtractor.extractDominantColor(bmp, fallbackArgb = knownAppColor(pkg))
                    InstalledAppInfo(
                        packageName = pkg,
                        label = label,
                        icon = bmp,
                        dominantColorArgb = dominant
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
            cachedApps = apps
            apps
        }

    fun getAppByPackage(packageName: String): InstalledAppInfo? =
        cachedApps.firstOrNull { it.packageName == packageName }

    companion object {
        fun knownAppColor(packageName: String): Long = when {
            packageName.contains("whatsapp", ignoreCase = true) -> 0xFF25D366
            packageName.contains("youtube", ignoreCase = true) -> 0xFFFF0033
            packageName.contains("spotify", ignoreCase = true) -> 0xFF1DB954
            packageName.contains("telegram", ignoreCase = true) -> 0xFF26A5E4
            packageName.contains("instagram", ignoreCase = true) -> 0xFFE1306C
            packageName.contains("maps", ignoreCase = true) -> 0xFF34A853
            else -> 0xFFD71921
        }
    }
}
