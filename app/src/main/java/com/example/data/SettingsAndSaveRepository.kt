package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CheckpointData
import com.example.model.Difficulty
import com.example.model.GameSettings
import com.example.model.GraphicsQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.gameDataStore by preferencesDataStore(name = "last_signal_prefs")

class SettingsAndSaveRepository(private val context: Context) {

  private object Keys {
    val DIFFICULTY = stringPreferencesKey("difficulty")
    val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
    val LOOK_SENSITIVITY = floatPreferencesKey("look_sensitivity")
    val MASTER_VOLUME = floatPreferencesKey("master_volume")
    val INVERT_Y = booleanPreferencesKey("invert_y")
    val CONTROLS_OPACITY = floatPreferencesKey("controls_opacity")

    val SAVE_EXISTS = booleanPreferencesKey("save_exists")
    val SAVE_ZONE = stringPreferencesKey("save_zone")
    val SAVE_X = floatPreferencesKey("save_x")
    val SAVE_Y = floatPreferencesKey("save_y")
    val SAVE_Z = floatPreferencesKey("save_z")
    val SAVE_YAW = floatPreferencesKey("save_yaw")
    val SAVE_BATTERY = floatPreferencesKey("save_battery")
    val SAVE_FLASHLIGHT = booleanPreferencesKey("save_flashlight")
    val SAVE_COLLECTED = stringPreferencesKey("save_collected")
    val SAVE_DOORS = stringPreferencesKey("save_doors")
    val SAVE_MISSION = intPreferencesKey("save_mission")
    val SAVE_ELAPSED = intPreferencesKey("save_elapsed")
    val SAVE_DIFFICULTY = stringPreferencesKey("save_difficulty")
  }

  val settingsFlow: Flow<GameSettings> = context.gameDataStore.data.map { prefs ->
    GameSettings(
      difficulty = prefs[Keys.DIFFICULTY]?.let { runCatching { Difficulty.valueOf(it) }.getOrNull() } ?: Difficulty.STANDARD,
      graphicsQuality = prefs[Keys.GRAPHICS_QUALITY]?.let { runCatching { GraphicsQuality.valueOf(it) }.getOrNull() } ?: GraphicsQuality.MEDIUM,
      lookSensitivity = prefs[Keys.LOOK_SENSITIVITY] ?: 1.0f,
      masterVolume = prefs[Keys.MASTER_VOLUME] ?: 0.85f,
      invertY = prefs[Keys.INVERT_Y] ?: false,
      controlsOpacity = prefs[Keys.CONTROLS_OPACITY] ?: 0.75f
    )
  }

  val checkpointFlow: Flow<CheckpointData> = context.gameDataStore.data.map { prefs ->
    CheckpointData(
      hasSave = prefs[Keys.SAVE_EXISTS] ?: false,
      zoneName = prefs[Keys.SAVE_ZONE] ?: "Forest Outpost",
      playerX = prefs[Keys.SAVE_X] ?: 0f,
      playerY = prefs[Keys.SAVE_Y] ?: 0f,
      playerZ = prefs[Keys.SAVE_Z] ?: 18f,
      yaw = prefs[Keys.SAVE_YAW] ?: 0f,
      battery = prefs[Keys.SAVE_BATTERY] ?: 100f,
      flashlightOn = prefs[Keys.SAVE_FLASHLIGHT] ?: true,
      collectedIdsCsv = prefs[Keys.SAVE_COLLECTED] ?: "",
      unlockedDoorIdsCsv = prefs[Keys.SAVE_DOORS] ?: "",
      missionIndex = prefs[Keys.SAVE_MISSION] ?: 0,
      elapsedSeconds = prefs[Keys.SAVE_ELAPSED] ?: 0,
      difficulty = prefs[Keys.SAVE_DIFFICULTY]?.let { runCatching { Difficulty.valueOf(it) }.getOrNull() } ?: Difficulty.STANDARD
    )
  }

  suspend fun saveSettings(settings: GameSettings) {
    context.gameDataStore.edit { prefs ->
      prefs[Keys.DIFFICULTY] = settings.difficulty.name
      prefs[Keys.GRAPHICS_QUALITY] = settings.graphicsQuality.name
      prefs[Keys.LOOK_SENSITIVITY] = settings.lookSensitivity
      prefs[Keys.MASTER_VOLUME] = settings.masterVolume
      prefs[Keys.INVERT_Y] = settings.invertY
      prefs[Keys.CONTROLS_OPACITY] = settings.controlsOpacity
    }
  }

  suspend fun saveCheckpoint(data: CheckpointData) {
    context.gameDataStore.edit { prefs ->
      prefs[Keys.SAVE_EXISTS] = true
      prefs[Keys.SAVE_ZONE] = data.zoneName
      prefs[Keys.SAVE_X] = data.playerX
      prefs[Keys.SAVE_Y] = data.playerY
      prefs[Keys.SAVE_Z] = data.playerZ
      prefs[Keys.SAVE_YAW] = data.yaw
      prefs[Keys.SAVE_BATTERY] = data.battery
      prefs[Keys.SAVE_FLASHLIGHT] = data.flashlightOn
      prefs[Keys.SAVE_COLLECTED] = data.collectedIdsCsv
      prefs[Keys.SAVE_DOORS] = data.unlockedDoorIdsCsv
      prefs[Keys.SAVE_MISSION] = data.missionIndex
      prefs[Keys.SAVE_ELAPSED] = data.elapsedSeconds
      prefs[Keys.SAVE_DIFFICULTY] = data.difficulty.name
    }
  }

  suspend fun loadCheckpointOnce(): CheckpointData = checkpointFlow.first()
}
