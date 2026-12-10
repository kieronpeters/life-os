package com.lifeos.hub.integration

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import com.lifeos.hub.sync.InstalledApp
import com.lifeos.hub.sync.ServiceCatalog

/**
 * Everything LifeOS needs from the Android platform to talk to companion apps.
 * Kept behind an interface so proposal handoff can be tested without a device.
 */
interface CompanionBridge {
    fun installedApps(): List<InstalledApp>
    fun isInstalled(packageName: String): Boolean
    fun launchApp(packageName: String): Boolean
    fun shareTo(packageName: String?, subject: String, text: String): Boolean
    fun copyToClipboard(text: String): Boolean
    fun insertCalendarEvent(title: String, description: String, beginMillis: Long, endMillis: Long): Boolean
}

/** PackageManager + Intent implementation. Fails quietly and reports false. */
class AndroidCompanionBridge(private val context: Context) : CompanionBridge {

    private val packageManager: PackageManager get() = context.packageManager

    override fun installedApps(): List<InstalledApp> {
        val packages = ServiceCatalog.all.mapNotNull { it.packageName }.distinct() + listOf(
            "com.google.android.gms",
            "com.google.android.googlequicksearchbox",
        )
        return packages.mapNotNull { name ->
            val info = runCatching {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(name, 0)
            }.getOrNull() ?: return@mapNotNull null
            InstalledApp(
                packageName = name,
                label = runCatching {
                    info.applicationInfo?.let { packageManager.getApplicationLabel(it).toString() }
                }.getOrNull(),
                versionName = info.versionName,
            )
        }
    }

    override fun isInstalled(packageName: String): Boolean =
        runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }.isSuccess

    override fun launchApp(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(intent)
    }

    override fun shareTo(packageName: String?, subject: String, text: String): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val intent = if (packageName != null) {
            Intent(send).setPackage(packageName)
        } else {
            Intent.createChooser(send, subject)
        }
        if (packageName != null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(intent)
    }

    override fun copyToClipboard(text: String): Boolean = runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("LifeOS", text))
        true
    }.getOrDefault(false)

    override fun insertCalendarEvent(
        title: String,
        description: String,
        beginMillis: Long,
        endMillis: Long,
    ): Boolean {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return start(intent)
    }

    /** Opens a web URL, used for service documentation and privacy links. */
    fun openUrl(url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(intent)
    }

    private fun start(intent: Intent): Boolean = runCatching {
        if (intent.resolveActivity(packageManager) == null) return false
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
