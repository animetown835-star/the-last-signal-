package com.example

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudCheckpoint
import com.example.data.CloudProgressRepository
import com.example.data.ExpeditionRecord
import com.example.model.CheckpointData
import com.example.model.Difficulty
import com.example.model.EndingType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
  data object Loading : CloudUiState<Nothing>
  data class Success<T>(val data: T) : CloudUiState<T>
  data class Error(val message: String) : CloudUiState<Nothing>
}

class CloudProgressViewModel(
  private val repository: CloudProgressRepository,
  private val currentUserId: String
) : ViewModel() {

  private val _syncNotice = MutableStateFlow<String?>(null)
  val syncNotice: StateFlow<String?> = _syncNotice.asStateFlow()

  val cloudCheckpointState: StateFlow<CloudUiState<CloudCheckpoint?>> =
    repository.observeLatestCheckpoint(currentUserId)
      .map<CloudCheckpoint?, CloudUiState<CloudCheckpoint?>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing cloud checkpoint", rootError)
        emit(CloudUiState.Error(rootError.localizedMessage ?: "Failed to sync cloud checkpoint"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading
      )

  val expeditionsState: StateFlow<CloudUiState<List<ExpeditionRecord>>> =
    repository.observeExpeditions(currentUserId)
      .map<List<ExpeditionRecord>, CloudUiState<List<ExpeditionRecord>>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing expedition history", rootError)
        emit(CloudUiState.Error(rootError.localizedMessage ?: "Failed to load expedition logs"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading
      )

  fun syncCheckpoint(cp: CheckpointData) {
    viewModelScope.launch {
      repository.saveCheckpoint(currentUserId, cp)
        .onSuccess {
          _syncNotice.value = "Cloud checkpoint synced (${cp.zoneName})"
        }
        .onFailure { err ->
          _syncNotice.value = err.localizedMessage ?: "Cloud checkpoint sync queued offline"
        }
    }
  }

  fun recordExpedition(
    ending: EndingType,
    difficulty: Difficulty,
    cluesFound: Int,
    elapsedSeconds: Int
  ) {
    viewModelScope.launch {
      repository.recordExpedition(
        userId = currentUserId,
        ending = ending,
        difficulty = difficulty,
        cluesFound = cluesFound,
        elapsedSeconds = elapsedSeconds
      ).onFailure { err ->
        _syncNotice.value = err.localizedMessage ?: "Could not archive expedition log"
      }
    }
  }

  fun deleteExpedition(expeditionId: String) {
    viewModelScope.launch {
      repository.deleteExpedition(currentUserId, expeditionId)
        .onFailure { err ->
          _syncNotice.value = err.localizedMessage ?: "Could not remove expedition log"
        }
    }
  }

  fun dismissSyncNotice() {
    _syncNotice.value = null
  }

  private companion object {
    const val TAG = "CloudProgressVM"
    const val STOP_TIMEOUT_MILLIS = 5_000L
  }
}
