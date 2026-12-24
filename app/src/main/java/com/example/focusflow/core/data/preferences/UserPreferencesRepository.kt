package com.example.focusflow.core.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

enum class ThemeMode(val labelVi: String) {
    SYSTEM("Theo hệ thống"),
    LIGHT("Sáng"),
    DARK("Tối")
}

enum class AccentColor(val labelVi: String, val primaryHex: Long) {
    INDIGO("Xanh Indigo", 0xFF4F46E5),
    EMERALD("Xanh Ngọc", 0xFF059669),
    CORAL("San Hô", 0xFFE11D48),
    AMBER("Hổ Phách", 0xFFD97706)
}

enum class AmbientSound(val labelVi: String) {
    NONE("Tắt âm thanh"),
    RAIN("Tiếng mưa"),
    CAFE("Quán cà phê"),
    FOREST("Rừng cây")
}

data class UserPreferences(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val focusSeconds: Int = focusMinutes * 60,
    val shortBreakSeconds: Int = shortBreakMinutes * 60,
    val longBreakSeconds: Int = longBreakMinutes * 60,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.INDIGO,
    val ambientSound: AmbientSound = AmbientSound.NONE,
    val ambientVolume: Float = 0.5f,
    val autoDndEnabled: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val FOCUS_MINUTES = intPreferencesKey("focus_minutes")
        val SHORT_BREAK_MINUTES = intPreferencesKey("short_break_minutes")
        val LONG_BREAK_MINUTES = intPreferencesKey("long_break_minutes")
        val FOCUS_SECONDS = intPreferencesKey("focus_seconds")
        val SHORT_BREAK_SECONDS = intPreferencesKey("short_break_seconds")
        val LONG_BREAK_SECONDS = intPreferencesKey("long_break_seconds")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val AMBIENT_SOUND = stringPreferencesKey("ambient_sound")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val AUTO_DND_ENABLED = booleanPreferencesKey("auto_dnd_enabled")
        val INITIAL_DEMO_SEEDED = booleanPreferencesKey("initial_demo_seeded")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val fallbackFocusMin = (prefs[Keys.FOCUS_MINUTES] ?: 25).coerceIn(1, 120)
        val fallbackShortMin = (prefs[Keys.SHORT_BREAK_MINUTES] ?: 5).coerceIn(1, 60)
        val fallbackLongMin = (prefs[Keys.LONG_BREAK_MINUTES] ?: 15).coerceIn(1, 90)

        val focusSec = (prefs[Keys.FOCUS_SECONDS] ?: (fallbackFocusMin * 60)).coerceIn(1, 120 * 60)
        val shortSec = (prefs[Keys.SHORT_BREAK_SECONDS] ?: (fallbackShortMin * 60)).coerceIn(1, 60 * 60)
        val longSec = (prefs[Keys.LONG_BREAK_SECONDS] ?: (fallbackLongMin * 60)).coerceIn(1, 90 * 60)

        UserPreferences(
            focusMinutes = (focusSec / 60).coerceAtLeast(1),
            shortBreakMinutes = (shortSec / 60).coerceAtLeast(1),
            longBreakMinutes = (longSec / 60).coerceAtLeast(1),
            focusSeconds = focusSec,
            shortBreakSeconds = shortSec,
            longBreakSeconds = longSec,
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.SYSTEM,
            accentColor = prefs[Keys.ACCENT_COLOR]?.let { name ->
                AccentColor.entries.firstOrNull { it.name == name }
            } ?: AccentColor.INDIGO,
            ambientSound = prefs[Keys.AMBIENT_SOUND]?.let { name ->
                AmbientSound.entries.firstOrNull { it.name == name }
            } ?: AmbientSound.NONE,
            ambientVolume = (prefs[Keys.AMBIENT_VOLUME] ?: 0.5f).coerceIn(0f, 1f),
            autoDndEnabled = prefs[Keys.AUTO_DND_ENABLED] ?: false
        )
    }

    suspend fun updatePomodoroDurationsSeconds(
        focusSeconds: Int,
        shortBreakSeconds: Int,
        longBreakSeconds: Int
    ) {
        val safeFocus = focusSeconds.coerceIn(1, 120 * 60)
        val safeShort = shortBreakSeconds.coerceIn(1, 60 * 60)
        val safeLong = longBreakSeconds.coerceIn(1, 90 * 60)

        context.dataStore.edit { prefs ->
            prefs[Keys.FOCUS_SECONDS] = safeFocus
            prefs[Keys.SHORT_BREAK_SECONDS] = safeShort
            prefs[Keys.LONG_BREAK_SECONDS] = safeLong
            prefs[Keys.FOCUS_MINUTES] = (safeFocus / 60).coerceAtLeast(1)
            prefs[Keys.SHORT_BREAK_MINUTES] = (safeShort / 60).coerceAtLeast(1)
            prefs[Keys.LONG_BREAK_MINUTES] = (safeLong / 60).coerceAtLeast(1)
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateAccentColor(accent: AccentColor) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCENT_COLOR] = accent.name
        }
    }

    suspend fun updateAmbientSound(sound: AmbientSound, volume: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AMBIENT_SOUND] = sound.name
            prefs[Keys.AMBIENT_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun updateAutoDndEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_DND_ENABLED] = enabled
        }
    }

    suspend fun isInitialDemoSeeded(): Boolean {
        return context.dataStore.data.first()[Keys.INITIAL_DEMO_SEEDED] ?: false
    }

    suspend fun markInitialDemoSeeded() {
        context.dataStore.edit { prefs ->
            prefs[Keys.INITIAL_DEMO_SEEDED] = true
        }
    }
}
