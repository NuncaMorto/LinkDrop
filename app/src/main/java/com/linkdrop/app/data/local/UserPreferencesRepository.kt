package com.linkdrop.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.linkdrop.app.BuildConfig
import com.linkdrop.app.domain.model.AppColorPalette
import com.linkdrop.app.domain.model.AppThemeMode
import com.linkdrop.app.domain.model.GifExportMode
import com.linkdrop.app.domain.model.PreferredVideoQuality
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "linkdrop_prefs")

data class UserPreferences(
    val gifExportMode: GifExportMode = GifExportMode.ASK,
    val preferredVideoQuality: PreferredVideoQuality = PreferredVideoQuality.BEST,
    val autoDetectClipboard: Boolean = true,
    val colorPalette: AppColorPalette = AppColorPalette.SYSTEM,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val autoCheckUpdates: Boolean = true,
    val githubRepoOwner: String = BuildConfig.GITHUB_OWNER,
    val githubRepoName: String = BuildConfig.GITHUB_REPO,
    val lastUpdateCheckMillis: Long = 0L
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val GIF_MODE = stringPreferencesKey("gif_export_mode")
        val VIDEO_QUALITY = stringPreferencesKey("preferred_video_quality")
        val AUTO_CLIPBOARD = booleanPreferencesKey("auto_detect_clipboard")
        val DYNAMIC_COLOR_LEGACY = booleanPreferencesKey("dynamic_color")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val GITHUB_OWNER = stringPreferencesKey("github_repo_owner")
        val GITHUB_REPO = stringPreferencesKey("github_repo_name")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check_millis")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val resolvedPalette = prefs[Keys.COLOR_PALETTE]?.let {
            runCatching { AppColorPalette.valueOf(it) }.getOrNull()
        } ?: if (prefs[Keys.DYNAMIC_COLOR_LEGACY] == false) {
            AppColorPalette.INDIGO
        } else {
            AppColorPalette.SYSTEM
        }

        UserPreferences(
            gifExportMode = prefs[Keys.GIF_MODE]?.let {
                runCatching { GifExportMode.valueOf(it) }.getOrNull()
            } ?: GifExportMode.ASK,
            preferredVideoQuality = prefs[Keys.VIDEO_QUALITY]?.let {
                runCatching { PreferredVideoQuality.valueOf(it) }.getOrNull()
            } ?: PreferredVideoQuality.BEST,
            autoDetectClipboard = prefs[Keys.AUTO_CLIPBOARD] ?: true,
            colorPalette = resolvedPalette,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.SYSTEM,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            githubRepoOwner = prefs[Keys.GITHUB_OWNER]?.takeIf { it.isNotBlank() } ?: BuildConfig.GITHUB_OWNER,
            githubRepoName = prefs[Keys.GITHUB_REPO]?.takeIf { it.isNotBlank() } ?: BuildConfig.GITHUB_REPO,
            lastUpdateCheckMillis = prefs[Keys.LAST_UPDATE_CHECK] ?: 0L
        )
    }

    suspend fun setGifExportMode(mode: GifExportMode) {
        context.dataStore.edit { it[Keys.GIF_MODE] = mode.name }
    }

    suspend fun setPreferredVideoQuality(quality: PreferredVideoQuality) {
        context.dataStore.edit { it[Keys.VIDEO_QUALITY] = quality.name }
    }

    suspend fun setAutoDetectClipboard(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CLIPBOARD] = enabled }
    }

    suspend fun setColorPalette(palette: AppColorPalette) {
        context.dataStore.edit {
            it[Keys.COLOR_PALETTE] = palette.name
            it[Keys.DYNAMIC_COLOR_LEGACY] = (palette == AppColorPalette.SYSTEM)
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setGithubRepo(owner: String, repo: String) {
        context.dataStore.edit {
            it[Keys.GITHUB_OWNER] = owner.trim()
            it[Keys.GITHUB_REPO] = repo.trim()
        }
    }

    suspend fun setLastUpdateCheck(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK] = millis }
    }
}
