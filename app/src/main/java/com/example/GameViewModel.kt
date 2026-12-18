package com.example

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SignalAiAdvisor
import com.example.ai.SignalAiUiState
import com.example.audio.HorrorAudioEngine
import com.example.data.SettingsAndSaveRepository
import com.example.engine.GameController
import com.example.model.CheckpointData
import com.example.model.Difficulty
import com.example.model.EndingType
import com.example.model.GameSettings
import com.example.model.HudState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GameViewModel(
  application: Application
) : AndroidViewModel(application) {

  private val repository = SettingsAndSaveRepository(application)
  val audioEngine = HorrorAudioEngine()
  private val signalAiAdvisor = SignalAiAdvisor()

  @Volatile
  var onCheckpointSaved: ((CheckpointData) -> Unit)? = null

  val gameController = GameController(
    audioEngine = audioEngine,
    onSaveCheckpointRequested = { cp ->
      viewModelScope.launch { repository.saveCheckpoint(cp) }
      onCheckpointSaved?.invoke(cp)
    }
  )

  val hudState: StateFlow<HudState> = gameController.hudState
  val signalAiState: StateFlow<SignalAiUiState> = signalAiAdvisor.uiState

  val settingsState: StateFlow<GameSettings> = repository.settingsFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = GameSettings()
  )

  val checkpointState: StateFlow<CheckpointData> = repository.checkpointFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = CheckpointData()
  )

  init {
    audioEngine.start()
    viewModelScope.launch {
      repository.settingsFlow.collect { s ->
        gameController.settings = s
        audioEngine.masterVolume = s.masterVolume
      }
    }
  }

  fun startNewGame(difficulty: Difficulty) {
    signalAiAdvisor.resetState()
    updateSettings(settingsState.value.copy(difficulty = difficulty))
    gameController.startNewGame(difficulty)
  }

  fun continueFromCheckpoint(cloudCheckpoint: CheckpointData? = null) {
    signalAiAdvisor.resetState()
    viewModelScope.launch {
      val local = repository.loadCheckpointOnce()
      val target = when {
        cloudCheckpoint != null && cloudCheckpoint.hasSave &&
          (!local.hasSave || cloudCheckpoint.elapsedSeconds >= local.elapsedSeconds) -> cloudCheckpoint
        local.hasSave -> local
        cloudCheckpoint != null && cloudCheckpoint.hasSave -> cloudCheckpoint
        else -> null
      }
      if (target != null) {
        gameController.loadFromCheckpoint(target)
      }
    }
  }

  fun cacheCloudCheckpoint(cloudCheckpoint: CheckpointData) {
    viewModelScope.launch {
      repository.saveCheckpoint(cloudCheckpoint)
    }
  }

  fun updateSettings(newSettings: GameSettings) {
    gameController.settings = newSettings
    audioEngine.masterVolume = newSettings.masterVolume
    viewModelScope.launch {
      repository.saveSettings(newSettings)
    }
  }

  fun submitKeypadCode(code: String): Boolean = gameController.submitKeypadCode(code)

  fun triggerEnding(ending: EndingType) = gameController.triggerEnding(ending)

  fun askRadioDecoder(question: String) {
    val trimmed = question.trim()
    if (trimmed.isEmpty()) return
    audioEngine.playRadioChirp()
    viewModelScope.launch {
      signalAiAdvisor.analyzeSignal(trimmed, hudState.value)
    }
  }

  override fun onCleared() {
    super.onCleared()
    audioEngine.stop()
  }
}
