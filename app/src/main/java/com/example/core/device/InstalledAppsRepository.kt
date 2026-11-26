package com.example.core.device

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.core.model.GameInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Privacy-conscious PackageManager discovery using manifest <queries> for launcher apps.
 * Does NOT require QUERY_ALL_PACKAGES.
 */
class InstalledAppsRepository(private val context: Context) {

    suspend fun loadLaunchableApps(): List<GameInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        }.getOrElse { emptyList() }

        val seenPackages = HashSet<String>()
        resolveInfos.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName || !seenPackages.add(pkg)) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
            val appInfo = info.activityInfo?.applicationInfo
            val isGame = isGameApplication(appInfo)
            val version = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).versionName.orEmpty()
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0).versionName.orEmpty()
                }
            }.getOrDefault("")
            GameInfo(
                packageName = pkg,
                name = label,
                isGameCategory = isGame,
                versionName = version,
            )
        }.sortedWith(compareByDescending<GameInfo> { it.isGameCategory }.thenBy { it.name.lowercase() })
    }

    suspend fun lookupPackageIfInstalled(packageName: String): GameInfo? = withContext(Dispatchers.IO) {
        val trimmed = packageName.trim()
        if (trimmed.isEmpty()) return@withContext null
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(trimmed) ?: return@withContext null
        if (launchIntent.component == null) return@withContext null
        val appInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(trimmed, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(trimmed, 0)
            }
        }.getOrNull() ?: return@withContext null
        val label = pm.getApplicationLabel(appInfo).toString().ifBlank { trimmed }
        GameInfo(
            packageName = trimmed,
            name = label,
            isGameCategory = isGameApplication(appInfo),
        )
    }

    fun launchApp(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun isGameApplication(appInfo: ApplicationInfo?): Boolean {
        if (appInfo == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            appInfo.category == ApplicationInfo.CATEGORY_GAME
        ) {
            return true
        }
        @Suppress("DEPRECATION")
        return (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
    }
}
