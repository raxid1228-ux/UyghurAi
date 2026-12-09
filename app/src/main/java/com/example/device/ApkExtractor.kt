package com.example.device

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val versionName: String,
    val apkPath: String,
    val sizeBytes: Long,
    val iconBitmap: Bitmap? = null
)

object ApkExtractor {

    /**
     * Locates this app's own installed base APK and computes its SHA-256 digest
     * for zero-internet QR / localhost self-sharing.
     */
    suspend fun getOwnApkWithChecksum(context: Context): Pair<File, String>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourcePath = context.applicationInfo.sourceDir ?: return@runCatching null
                val apkFile = File(sourcePath)
                if (!apkFile.exists() || !apkFile.canRead()) return@runCatching null
                val sha = ChecksumUtil.sha256(apkFile)
                apkFile to sha
            }.getOrNull()
        }

    /**
     * Lists all launchable & user-installed apps on the phone with their real crisp launcher icons
     * so users can visually pick and send one or multiple APKs cleanly.
     */
    suspend fun listShareableApps(context: Context): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val discovered = LinkedHashMap<String, ApplicationInfo>()

                // 1. All launchable apps declared via Play-Policy-compliant <queries> MAIN/LAUNCHER
                val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolveInfos = runCatching {
                    pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
                }.getOrDefault(emptyList())
                for (ri in resolveInfos) {
                    val ai = ri.activityInfo?.applicationInfo ?: continue
                    discovered[ai.packageName] = ai
                }

                // 2. Merge any additional non-system installed user apps + self
                val installed = runCatching {
                    pm.getInstalledApplications(PackageManager.GET_META_DATA)
                }.getOrDefault(emptyList())
                for (ai in installed) {
                    val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val isUpdatedSystem = (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                    val isSelf = ai.packageName == context.packageName
                    if (!isSystem || isUpdatedSystem || isSelf) {
                        discovered.putIfAbsent(ai.packageName, ai)
                    }
                }

                discovered.values.mapNotNull { info ->
                    val path = info.sourceDir ?: return@mapNotNull null
                    val file = File(path)
                    if (!file.exists() || !file.canRead()) return@mapNotNull null
                    val label = pm.getApplicationLabel(info)?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.packageName
                    val version = runCatching {
                        pm.getPackageInfo(info.packageName, 0)?.versionName.orEmpty()
                    }.getOrDefault("")
                    val iconBmp = runCatching {
                        drawableToCrispBitmap(pm.getApplicationIcon(info), sizePx = 112)
                    }.getOrNull()

                    InstalledAppInfo(
                        packageName = info.packageName,
                        label = label,
                        versionName = version,
                        apkPath = path,
                        sizeBytes = file.length(),
                        iconBitmap = iconBmp
                    )
                }.sortedBy { it.label.lowercase() }
            }.getOrDefault(emptyList())
        }

    private fun drawableToCrispBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width == sizePx && src.height == sizePx) return src
            return Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
