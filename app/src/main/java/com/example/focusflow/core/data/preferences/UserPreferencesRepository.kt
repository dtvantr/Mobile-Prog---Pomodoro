package com.example.focusflow.core.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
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
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.INDIGO,
    val ambientSound: AmbientSound = AmbientSound.NONE,
    val ambientVolume: Float = 0.5f
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val FOCUS_MINUTES = intPreferencesKey("focus_minutes")
        val SHORT_BREAK_MINUTES = intPreferencesKey("short_break_minutes")
        val LONG_BREAK_MINUTES = intPreferencesKey("long_break_minutes")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val AMBIENT_SOUND = stringPreferencesKey("ambient_sound")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            focusMinutes = (prefs[Keys.FOCUS_MINUTES] ?: 25).coerceIn(1, 120),
            shortBreakMinutes = (prefs[Keys.SHORT_BREAK_MINUTES] ?: 5).coerceIn(1, 60),
            longBreakMinutes = (prefs[Keys.LONG_BREAK_MINUTES] ?: 15).coerceIn(1, 90),
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.SYSTEM,
            accentColor = prefs[Keys.ACCENT_COLOR]?.let { name ->
                AccentColor.entries.firstOrNull { it.name == name }
            } ?: AccentColor.INDIGO,
            ambientSound = prefs[Keys.AMBIENT_SOUND]?.let { name ->
                AmbientSound.entries.firstOrNull { it.name == name }
            } ?: AmbientSound.NONE,
            ambientVolume = (prefs[Keys.AMBIENT_VOLUME] ?: 0.5f).coerceIn(0f, 1f)
        )
    }

    suspend fun updatePomodoroDurations(focus: Int, shortBreak: Int, longBreak: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FOCUS_MINUTES] = focus.coerceIn(1, 120)
            prefs[Keys.SHORT_BREAK_MINUTES] = shortBreak.coerceIn(1, 60)
            prefs[Keys.LONG_BREAK_MINUTES] = longBreak.coerceIn(1, 90)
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
}
