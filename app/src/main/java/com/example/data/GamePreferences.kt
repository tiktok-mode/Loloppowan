package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lightWarDataStore: DataStore<Preferences> by preferencesDataStore(name = "light_war_prefs")

class GamePreferences(private val context: Context) {

    private object Keys {
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val ROUND_DURATION = intPreferencesKey("round_duration_sec")
        val LASER_COLOR = intPreferencesKey("laser_color_index")
        val HIGH_SCORE_AR = intPreferencesKey("high_score_ar")
        val HIGH_SCORE_TRAINING = intPreferencesKey("high_score_training")
        val LAST_MODE = stringPreferencesKey("last_mode")
    }

    val settingsFlow: Flow<GameSettings> = context.lightWarDataStore.data.map { prefs ->
        val modeKey = prefs[Keys.LAST_MODE] ?: GameMode.AR_PEOPLE.key
        GameSettings(
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            roundDurationSec = (prefs[Keys.ROUND_DURATION] ?: 60).takeIf { it in listOf(30, 60, 90) } ?: 60,
            laserColor = LaserColorOption.fromIndex(prefs[Keys.LASER_COLOR] ?: 0),
            highScoreAr = prefs[Keys.HIGH_SCORE_AR] ?: 0,
            highScoreTraining = prefs[Keys.HIGH_SCORE_TRAINING] ?: 0,
            lastMode = if (modeKey == GameMode.TRAINING.key) GameMode.TRAINING else GameMode.AR_PEOPLE,
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.lightWarDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.lightWarDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setRoundDuration(seconds: Int) {
        context.lightWarDataStore.edit { it[Keys.ROUND_DURATION] = seconds }
    }

    suspend fun setLaserColor(option: LaserColorOption) {
        context.lightWarDataStore.edit { it[Keys.LASER_COLOR] = option.index }
    }

    suspend fun setLastMode(mode: GameMode) {
        context.lightWarDataStore.edit { it[Keys.LAST_MODE] = mode.key }
    }

    suspend fun updateHighScoreIfBetter(mode: GameMode, score: Int): Boolean {
        var isNewRecord = false
        context.lightWarDataStore.edit { prefs ->
            val key = if (mode == GameMode.AR_PEOPLE) Keys.HIGH_SCORE_AR else Keys.HIGH_SCORE_TRAINING
            val current = prefs[key] ?: 0
            if (score > current) {
                prefs[key] = score
                isNewRecord = true
            }
        }
        return isNewRecord
    }
}
