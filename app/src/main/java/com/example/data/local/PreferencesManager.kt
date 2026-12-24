package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.strings.AppLanguage
import com.example.ui.theme.GlassEffectMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lutStudioDataStore by preferencesDataStore(name = "lutstudio_prefs")

enum class AppThemeMode { LIGHT, DARK }

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ID,
    val exportFolderUri: String? = null,
    val exportFolderLabel: String = "Download/LutStudio",
    val highQualityPreview: Boolean = false,
    val glassMode: GlassEffectMode = GlassEffectMode.FULL,
    val reduceMotion: Boolean = false,
    val onboardingDone: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val splashIntroSeen: Boolean = false
)

data class BootFlags(
    val onboardingDone: Boolean = false,
    val splashIntroSeen: Boolean = false,
    val reduceMotion: Boolean = false
)

class PreferencesManager(private val context: Context) {
    private val bootPrefs by lazy {
        context.applicationContext.getSharedPreferences("lutstudio_boot", Context.MODE_PRIVATE)
    }

    fun readBootFlags(): BootFlags = BootFlags(
        onboardingDone = bootPrefs.getBoolean("onboarding_done", false),
        splashIntroSeen = bootPrefs.getBoolean("splash_intro_seen", false),
        reduceMotion = bootPrefs.getBoolean("reduce_motion", false)
    )
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val EXPORT_FOLDER_URI = stringPreferencesKey("export_folder_uri")
        val EXPORT_FOLDER_LABEL = stringPreferencesKey("export_folder_label")
        val HIGH_QUALITY = booleanPreferencesKey("high_quality_preview")
        val GLASS_MODE = stringPreferencesKey("glass_mode")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SPLASH_INTRO_SEEN = booleanPreferencesKey("splash_intro_seen")
    }

    val preferences: Flow<UserPreferences> = context.lutStudioDataStore.data.map { prefs ->
        val lang = enumValues<AppLanguage>().firstOrNull { it.name == prefs[Keys.LANGUAGE] } ?: AppLanguage.ID
        val glass = enumValues<GlassEffectMode>().firstOrNull { it.name == prefs[Keys.GLASS_MODE] } ?: GlassEffectMode.FULL
        val theme = enumValues<AppThemeMode>().firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: AppThemeMode.LIGHT
        UserPreferences(
            language = lang,
            exportFolderUri = prefs[Keys.EXPORT_FOLDER_URI],
            exportFolderLabel = prefs[Keys.EXPORT_FOLDER_LABEL] ?: "Download/LutStudio",
            highQualityPreview = prefs[Keys.HIGH_QUALITY] ?: false,
            glassMode = glass,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            themeMode = theme,
            splashIntroSeen = prefs[Keys.SPLASH_INTRO_SEEN] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.lutStudioDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setExportFolder(uri: String?, label: String) {
        context.lutStudioDataStore.edit {
            if (uri == null) it.remove(Keys.EXPORT_FOLDER_URI) else it[Keys.EXPORT_FOLDER_URI] = uri
            it[Keys.EXPORT_FOLDER_LABEL] = label
        }
    }

    suspend fun setHighQualityPreview(enabled: Boolean) {
        context.lutStudioDataStore.edit { it[Keys.HIGH_QUALITY] = enabled }
    }

    suspend fun setGlassMode(mode: GlassEffectMode) {
        context.lutStudioDataStore.edit { it[Keys.GLASS_MODE] = mode.name }
    }

    suspend fun setReduceMotion(reduce: Boolean) {
        bootPrefs.edit().putBoolean("reduce_motion", reduce).apply()
        context.lutStudioDataStore.edit { it[Keys.REDUCE_MOTION] = reduce }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        bootPrefs.edit().putBoolean("onboarding_done", done).apply()
        context.lutStudioDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.lutStudioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSplashIntroSeen(seen: Boolean) {
        bootPrefs.edit().putBoolean("splash_intro_seen", seen).apply()
        context.lutStudioDataStore.edit { it[Keys.SPLASH_INTRO_SEEN] = seen }
    }
}
