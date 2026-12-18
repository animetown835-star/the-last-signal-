package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.model.CheckpointData
import com.example.model.Difficulty
import com.example.model.EndingType
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudCheckpoint(
  @DocumentId val id: String = "",
  val userId: String = "",
  val zoneName: String = "Forest Outpost",
  val playerX: Double = 0.0,
  val playerY: Double = 0.0,
  val playerZ: Double = 18.0,
  val yaw: Double = 0.0,
  val battery: Double = 100.0,
  val flashlightActive: Boolean = true,
  val collectedIdsCsv: String = "",
  val unlockedDoorIdsCsv: String = "",
  val missionIndex: Long = 0L,
  val elapsedSeconds: Long = 0L,
  val difficulty: String = Difficulty.STANDARD.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  fun toCheckpointData(): CheckpointData {
    val parsedDifficulty = enumValues<Difficulty>()
      .firstOrNull { it.name == difficulty } ?: Difficulty.STANDARD
    return CheckpointData(
      hasSave = true,
      zoneName = zoneName.ifBlank { "Forest Outpost" },
      playerX = playerX.toFloat(),
      playerY = playerY.toFloat(),
      playerZ = playerZ.toFloat(),
      yaw = yaw.toFloat(),
      battery = battery.toFloat().coerceIn(0f, 100f),
      flashlightOn = flashlightActive,
      collectedIdsCsv = collectedIdsCsv,
      unlockedDoorIdsCsv = unlockedDoorIdsCsv,
      missionIndex = missionIndex.toInt().coerceIn(0, 10),
      elapsedSeconds = elapsedSeconds.toInt().coerceAtLeast(0),
      difficulty = parsedDifficulty
    )
  }
}

@Keep
@IgnoreExtraProperties
data class ExpeditionRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val endingType: String = EndingType.SILENCE_SIGNAL.name,
  val difficulty: String = Difficulty.STANDARD.name,
  val cluesFound: Long = 0L,
  val elapsedSeconds: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null
) {
  fun parsedEnding(): EndingType =
    enumValues<EndingType>().firstOrNull { it.name == endingType } ?: EndingType.SILENCE_SIGNAL

  fun parsedDifficulty(): Difficulty =
    enumValues<Difficulty>().firstOrNull { it.name == difficulty } ?: Difficulty.STANDARD
}

class CloudProgressRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeLatestCheckpoint(userId: String): Flow<CloudCheckpoint?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch; refusing checkpoint stream." }
    val path = "users/$uid/checkpoints"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("checkpoints")
        .limit(1)
        .snapshots()
        .map { snapshot ->
          snapshot.documents.firstOrNull()?.toObject(
            CloudCheckpoint::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeExpeditions(userId: String): Flow<List<ExpeditionRecord>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch; refusing expedition stream." }
    val path = "users/$uid/expeditions"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("expeditions")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(10)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ExpeditionRecord::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun saveCheckpoint(userId: String, cp: CheckpointData): Result<Unit> {
    var docPath = "users/$userId/checkpoints/$LATEST_CHECKPOINT_DOC_ID"
    var opType = OperationType.WRITE
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val docRef = db.collection("users")
        .document(uid)
        .collection("checkpoints")
        .document(LATEST_CHECKPOINT_DOC_ID)
      docPath = docRef.path

      val sanitizedZone = cp.zoneName.trim().ifBlank { "Forest Outpost" }.take(80)
      val mutableFields = mapOf(
        "zoneName" to sanitizedZone,
        "playerX" to cp.playerX.toDouble().coerceIn(-500.0, 500.0),
        "playerY" to cp.playerY.toDouble().coerceIn(-100.0, 100.0),
        "playerZ" to cp.playerZ.toDouble().coerceIn(-500.0, 500.0),
        "yaw" to cp.yaw.toDouble().coerceIn(-1000.0, 1000.0),
        "battery" to cp.battery.toDouble().coerceIn(0.0, 100.0),
        "flashlightActive" to cp.flashlightOn,
        "collectedIdsCsv" to cp.collectedIdsCsv.take(500),
        "unlockedDoorIdsCsv" to cp.unlockedDoorIdsCsv.take(500),
        "missionIndex" to cp.missionIndex.toLong().coerceIn(0L, 10L),
        "elapsedSeconds" to cp.elapsedSeconds.toLong().coerceIn(0L, 864000L),
        "difficulty" to cp.difficulty.name,
        "updatedAt" to FieldValue.serverTimestamp()
      )

      val existingSnap = docRef.get().await()
      if (existingSnap.exists()) {
        opType = OperationType.UPDATE
        docRef.update(mutableFields).await()
      } else {
        opType = OperationType.CREATE
        val createPayload = mutableFields + mapOf(
          "userId" to uid,
          "createdAt" to FieldValue.serverTimestamp()
        )
        docRef.set(createPayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, opType, docPath)
      Result.failure(e)
    }
  }

  suspend fun recordExpedition(
    userId: String,
    ending: EndingType,
    difficulty: Difficulty,
    cluesFound: Int,
    elapsedSeconds: Int
  ): Result<Unit> {
    var docPath = "users/$userId/expeditions"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val docRef = db.collection("users")
        .document(uid)
        .collection("expeditions")
        .document()
      docPath = docRef.path

      val payload = mapOf(
        "userId" to uid,
        "endingType" to ending.name,
        "difficulty" to difficulty.name,
        "cluesFound" to cluesFound.toLong().coerceIn(0L, 4L),
        "elapsedSeconds" to elapsedSeconds.toLong().coerceIn(0L, 864000L),
        "createdAt" to FieldValue.serverTimestamp()
      )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteExpedition(userId: String, expeditionId: String): Result<Unit> {
    var docPath = "users/$userId/expeditions/$expeditionId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(expeditionId.isNotBlank()) { "Expedition ID must not be blank" }
      val docRef = db.collection("users")
        .document(uid)
        .collection("expeditions")
        .document(expeditionId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  companion object {
    const val LATEST_CHECKPOINT_DOC_ID = "latest"
  }
}
