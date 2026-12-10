package com.lifeos.hub.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.lifeos.hub.data.model.AccentPalette
import com.lifeos.hub.data.model.AppearanceMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * User preferences. Kept separate from the Room database because these values are
 * device configuration, not user content.
 */
data class AppSettings(
    val onboardingComplete: Boolean = false,
    val userName: String = "Alex",
    val appearance: AppearanceMode = AppearanceMode.DARK,
    val palette: AccentPalette = AccentPalette.VIOLET,
    val currencySymbol: String = "€",
    val weeklyWorkoutTarget: Int = 5,
    val showCompletedTasks: Boolean = true,
    val autoProposeReminders: Boolean = true,
    val aiEnabled: Boolean = false,
    val driveTreeUri: String? = null,
    val backupPassphrase: String? = null,
    val encryptBackups: Boolean = true,
    val lastBackupAt: Long? = null,
    val lastSyncAt: Long? = null,
    val firstLaunchAt: Long = 0L,
) {
    val backupConfigured: Boolean get() = !driveTreeUri.isNullOrBlank()
    val displayName: String get() = userName.ifBlank { "there" }
    /** First name only, for the greeting. */
    val firstName: String get() = userName.trim().split(" ").firstOrNull()?.ifBlank { "there" } ?: "there"
}

interface SettingsStore {
    val settings: StateFlow<AppSettings>
    fun update(transform: (AppSettings) -> AppSettings)
}

/** SharedPreferences-backed store with a synchronously readable StateFlow. */
class AndroidSettingsStore(context: Context) : SettingsStore {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("lifeos_settings", Context.MODE_PRIVATE)

    private val state = MutableStateFlow(read())
    override val settings: StateFlow<AppSettings> = state.asStateFlow()

    override fun update(transform: (AppSettings) -> AppSettings) {
        synchronized(this) {
            val next = transform(state.value)
            write(next)
            state.value = next
        }
    }

    private fun read(): AppSettings = AppSettings(
        onboardingComplete = prefs.getBoolean(KEY_ONBOARDING, false),
        userName = prefs.getString(KEY_NAME, "Alex") ?: "Alex",
        appearance = AppearanceMode.fromKey(prefs.getString(KEY_APPEARANCE, "dark")),
        palette = AccentPalette.fromKey(prefs.getString(KEY_PALETTE, "violet")),
        currencySymbol = prefs.getString(KEY_CURRENCY, "€") ?: "€",
        weeklyWorkoutTarget = prefs.getInt(KEY_WEEKLY_TARGET, 5),
        showCompletedTasks = prefs.getBoolean(KEY_SHOW_COMPLETED, true),
        autoProposeReminders = prefs.getBoolean(KEY_AUTO_PROPOSE, true),
        aiEnabled = prefs.getBoolean(KEY_AI, false),
        driveTreeUri = prefs.getString(KEY_DRIVE_TREE, null),
        backupPassphrase = prefs.getString(KEY_BACKUP_PASSPHRASE, null),
        encryptBackups = prefs.getBoolean(KEY_ENCRYPT, true),
        lastBackupAt = prefs.getLong(KEY_LAST_BACKUP, 0L).takeIf { it > 0L },
        lastSyncAt = prefs.getLong(KEY_LAST_SYNC, 0L).takeIf { it > 0L },
        firstLaunchAt = prefs.getLong(KEY_FIRST_LAUNCH, 0L).takeIf { it > 0L } ?: 0L,
    )

    private fun write(settings: AppSettings) {
        prefs.edit()
            .putBoolean(KEY_ONBOARDING, settings.onboardingComplete)
            .putString(KEY_NAME, settings.userName)
            .putString(KEY_APPEARANCE, settings.appearance.key)
            .putString(KEY_PALETTE, settings.palette.key)
            .putString(KEY_CURRENCY, settings.currencySymbol)
            .putInt(KEY_WEEKLY_TARGET, settings.weeklyWorkoutTarget)
            .putBoolean(KEY_SHOW_COMPLETED, settings.showCompletedTasks)
            .putBoolean(KEY_AUTO_PROPOSE, settings.autoProposeReminders)
            .putBoolean(KEY_AI, settings.aiEnabled)
            .putString(KEY_DRIVE_TREE, settings.driveTreeUri)
            .putString(KEY_BACKUP_PASSPHRASE, settings.backupPassphrase)
            .putBoolean(KEY_ENCRYPT, settings.encryptBackups)
            .putLong(KEY_LAST_BACKUP, settings.lastBackupAt ?: 0L)
            .putLong(KEY_LAST_SYNC, settings.lastSyncAt ?: 0L)
            .putLong(KEY_FIRST_LAUNCH, settings.firstLaunchAt)
            .apply()
    }

    private companion object {
        const val KEY_ONBOARDING = "onboarding_complete"
        const val KEY_NAME = "user_name"
        const val KEY_APPEARANCE = "appearance"
        const val KEY_PALETTE = "palette"
        const val KEY_CURRENCY = "currency"
        const val KEY_WEEKLY_TARGET = "weekly_workout_target"
        const val KEY_SHOW_COMPLETED = "show_completed_tasks"
        const val KEY_AUTO_PROPOSE = "auto_propose_reminders"
        const val KEY_AI = "ai_enabled"
        const val KEY_DRIVE_TREE = "drive_tree_uri"
        const val KEY_BACKUP_PASSPHRASE = "backup_passphrase"
        const val KEY_ENCRYPT = "encrypt_backups"
        const val KEY_LAST_BACKUP = "last_backup_at"
        const val KEY_LAST_SYNC = "last_sync_at"
        const val KEY_FIRST_LAUNCH = "first_launch_at"
    }
}

/** In-memory settings store, used by previews and instrumentation tests. */
class MemorySettingsStore(initial: AppSettings = AppSettings()) : SettingsStore {
    private val state = MutableStateFlow(initial)
    override val settings: StateFlow<AppSettings> = state.asStateFlow()

    override fun update(transform: (AppSettings) -> AppSettings) {
        state.value = transform(state.value)
    }
}
