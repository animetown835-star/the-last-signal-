package com.example.ai

import android.util.Log
import com.example.model.HudState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout

private const val TAG = "SignalAiAdvisor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

sealed interface SignalAiUiState {
  data object Idle : SignalAiUiState
  data object Loading : SignalAiUiState
  data class Streaming(val text: String) : SignalAiUiState
  data class Success(val text: String) : SignalAiUiState
  data class Error(val message: String) : SignalAiUiState
}

class SignalAiAdvisor {

  private val sharedSystemInstruction = content {
    text(
      """
      You are the 144.8 MHz Field Radio Tactical Decoder in the 3D survival horror game "THE LAST SIGNAL".
      Respond concisely (3-5 crisp sentences max) in an atmospheric, tactical field-analyst tone.
      Base advice strictly on the survivor's current zone, objective, battery, inventory items, and discovered clues.
      Remind them of stealth mechanics (crouching through low vents, turning off flashlight around the Resonant Entity) when relevant, without spoiling unfound codes directly unless they already recovered the Security Memo.
      """.trimIndent()
    )
  }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = sharedSystemInstruction
    )

  private val primaryModel by lazy {
    createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private val _uiState = MutableStateFlow<SignalAiUiState>(SignalAiUiState.Idle)
  val uiState: StateFlow<SignalAiUiState> = _uiState.asStateFlow()

  fun resetState() {
    _uiState.value = SignalAiUiState.Idle
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    block: suspend (GenerativeModel) -> T
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  suspend fun analyzeSignal(userQuestion: String, hud: HudState) {
    val itemSummary = if (hud.inventoryItems.isEmpty()) "None"
    else hud.inventoryItems.joinToString(", ") { "${it.name} (x${it.quantity})" }
    val clueSummary = if (hud.discoveredClues.isEmpty()) "None"
    else hud.discoveredClues.joinToString(" | ") { "${it.title}: ${it.body}" }

    val prompt = """
      LIVE FIELD TELEMETRY:
      - Zone: ${hud.zoneName}
      - Current Objective: ${hud.missionObjective}
      - Flashlight Battery: ${hud.batteryPercent.toInt()}% (Light ON: ${hud.flashlightOn})
      - Stance: ${if (hud.isCrouching) "Crouched" else "Standing"}
      - Entity Status: ${hud.enemyState.name}
      - Pack Items: $itemSummary
      - Recovered Logs: $clueSummary

      SURVIVOR TRANSMISSION:
      $userQuestion
    """.trimIndent()

    _uiState.value = SignalAiUiState.Loading
    try {
      val fullText = runWithFallback { model ->
        val accumulatedText = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            accumulatedText.append(delta)
            _uiState.value = SignalAiUiState.Streaming(accumulatedText.toString())
          }
        }
        accumulatedText.toString()
      }

      if (fullText.isNotBlank()) {
        _uiState.value = SignalAiUiState.Success(fullText)
      } else {
        _uiState.value = SignalAiUiState.Error("Radio decoder returned an empty transmission.")
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Signal analysis timed out after fallback attempt", e)
      _uiState.value = SignalAiUiState.Error("Transmission timed out. Check connection and try again.")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Firebase AI generation failed", e)
      _uiState.value = SignalAiUiState.Error(e.localizedMessage ?: "Failed to decode transmission.")
    }
  }
}
