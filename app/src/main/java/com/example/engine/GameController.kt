package com.example.engine

import com.example.audio.HorrorAudioEngine
import com.example.data.GameContent
import com.example.model.CheckpointData
import com.example.model.ClueDocument
import com.example.model.Difficulty
import com.example.model.EndingType
import com.example.model.EnemyAiState
import com.example.model.GameScreen
import com.example.model.GameSettings
import com.example.model.HudState
import com.example.model.InteractableKind
import com.example.model.InventoryItem
import com.example.model.InventoryItemType
import com.example.model.WorldBox
import com.example.model.WorldInteractable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class RenderSnapshot(
  val camX: Float,
  val camY: Float,
  val camZ: Float,
  val lookX: Float,
  val lookY: Float,
  val lookZ: Float,
  val flashlightIntensity: Float,
  val worldTime: Float,
  val unlockedDoors: Set<String>,
  val interactables: List<WorldInteractable>,
  val enemyX: Float,
  val enemyZ: Float,
  val enemyYaw: Float,
  val enemyState: EnemyAiState,
  val particleCount: Int
)

class GameController(
  private val audioEngine: HorrorAudioEngine,
  private val onSaveCheckpointRequested: (CheckpointData) -> Unit
) {

  private val worldBoxes: List<WorldBox> = GameContent.buildWorldBoxes()
  private val navigator = GridNavigator()

  private val _hudState = MutableStateFlow(HudState())
  val hudState: StateFlow<HudState> = _hudState.asStateFlow()

  @Volatile var settings = GameSettings()

  // Input controls written from UI thread
  @Volatile var moveInputX = 0f // -1 left, +1 right
  @Volatile var moveInputY = 0f // +1 forward, -1 backward
  @Volatile var sprintHeld = false
  @Volatile var jumpRequested = false

  // Simulation state (mutated on GL/sim thread or under stateLock)
  private val stateLock = Any()

  private var playerX = 0f
  private var playerY = 0f
  private var playerZ = 18f
  private var velY = 0f
  private var onGround = true
  private var yaw = 0f // 0 looks toward -Z
  private var pitch = 0f

  private var isCrouching = false
  private var crouchBlend = 0f // 0 = standing, 1 = crouched
  private var headBobTimer = 0f
  private var lastStepHalfCycle = 0

  private var flashlightOn = true
  private var battery = 100f
  private var worldTime = 0f
  private var elapsedSecAccum = 0f
  private var elapsedSeconds = 0

  private var interactables = GameContent.buildInteractables().toMutableList()
  private var unlockedDoors = mutableSetOf<String>()
  private var inventory = mutableListOf<InventoryItem>()
  private var discoveredClues = mutableListOf<ClueDocument>()
  private var collectedIds = mutableSetOf<String>()

  private var currentTarget: WorldInteractable? = null
  private var missionIndex = 0
  private var radioTimer = 0f
  private var toastTimer = 0f

  // Enemy AI state
  private var enemyX = 0f
  private var enemyZ = -13f
  private var enemyYaw = 0f
  private var enemyState = EnemyAiState.PATROL
  private var patrolIdx = 0
  private var investigateTarget = Vec3(0f, 0f, -13f)
  private var stateTimer = 0f
  private var pathRecalcTimer = 0f
  private var cachedNextWaypoint = Vec3(0f, 0f, -13f)
  private var lastDanger = 0f

  private var hudSyncAccum = 0f

  fun startNewGame(difficulty: Difficulty) {
    synchronized(stateLock) {
      settings = settings.copy(difficulty = difficulty)
      resetWorldState()
      _hudState.update {
        HudState(
          screen = GameScreen.PLAYING,
          zoneName = "SECTOR 7 FOREST",
          missionObjective = objectiveForMission(0),
          batteryPercent = 100f,
          flashlightOn = true,
          radioBannerTitle = "INCOMING TRANSMISSION — 144.8 MHz",
          radioBannerText = "\"...anyone receiving... Sector 7 containment failed... find the outpost keycard...\""
        )
      }
      radioTimer = 7.5f
      audioEngine.isPlayingMode = true
      audioEngine.playRadioChirp()
    }
  }

  fun loadFromCheckpoint(cp: CheckpointData) {
    synchronized(stateLock) {
      resetWorldState()
      settings = settings.copy(difficulty = cp.difficulty)
      playerX = cp.playerX
      playerY = cp.playerY
      playerZ = cp.playerZ
      yaw = cp.yaw
      battery = cp.battery.coerceIn(5f, 100f)
      flashlightOn = cp.flashlightOn
      elapsedSeconds = cp.elapsedSeconds
      missionIndex = cp.missionIndex

      val savedDoors = cp.unlockedDoorIdsCsv.split(",").filter { it.isNotBlank() }
      unlockedDoors.addAll(savedDoors)

      val savedCollected = cp.collectedIdsCsv.split(",").filter { it.isNotBlank() }
      for (id in savedCollected) {
        restoreCollectedItem(id)
      }

      // Place enemy safely away from player
      enemyX = 0f
      enemyZ = if (playerZ > -10f) -24f else -4f
      enemyState = EnemyAiState.PATROL

      _hudState.update {
        HudState(
          screen = GameScreen.PLAYING,
          zoneName = cp.zoneName.uppercase(),
          missionObjective = objectiveForMission(missionIndex),
          batteryPercent = battery,
          flashlightOn = flashlightOn,
          inventoryItems = inventory.toList(),
          discoveredClues = discoveredClues.toList(),
          elapsedSeconds = elapsedSeconds,
          statusToast = "Checkpoint loaded: ${cp.zoneName}"
        )
      }
      toastTimer = 3.5f
      audioEngine.isPlayingMode = true
    }
  }

  private fun restoreCollectedItem(id: String) {
    collectedIds.add(id)
    val idx = interactables.indexOfFirst { it.id == id }
    if (idx >= 0) {
      val item = interactables[idx]
      interactables[idx] = item.copy(collected = true)
      when (item.kind) {
        InteractableKind.KEYCARD -> addInventoryItem(item.payloadId ?: item.id, item.title, "Electronic facility access card.", InventoryItemType.KEYCARD)
        InteractableKind.MISSION_OBJECT -> addInventoryItem(item.payloadId ?: item.id, item.title, "High-capacity relay fuse cell.", InventoryItemType.MISSION_OBJECT)
        InteractableKind.DOCUMENT -> {
          val doc = GameContent.documents[item.payloadId]
          if (doc != null && discoveredClues.none { it.id == doc.id }) {
            discoveredClues.add(doc)
          }
        }
        InteractableKind.BATTERY -> addInventoryItem("spare_battery", "Lithium Battery Pack", "Tap to recharge flashlight (+75%).", InventoryItemType.BATTERY)
        else -> Unit
      }
    }
  }

  private fun resetWorldState() {
    playerX = 0f
    playerY = 0f
    playerZ = 18f
    velY = 0f
    onGround = true
    yaw = 0f
    pitch = 0f
    isCrouching = false
    crouchBlend = 0f
    headBobTimer = 0f
    lastStepHalfCycle = 0
    flashlightOn = true
    battery = 100f
    worldTime = 0f
    elapsedSecAccum = 0f
    elapsedSeconds = 0
    interactables = GameContent.buildInteractables().toMutableList()
    unlockedDoors.clear()
    inventory.clear()
    discoveredClues.clear()
    collectedIds.clear()
    currentTarget = null
    missionIndex = 0
    radioTimer = 0f
    toastTimer = 0f
    enemyX = 0f
    enemyZ = -13f
    enemyYaw = 0f
    enemyState = EnemyAiState.PATROL
    patrolIdx = 0
    stateTimer = 0f
    lastDanger = 0f
  }

  fun addLookDelta(dx: Float, dy: Float) {
    val sens = 0.0032f * settings.lookSensitivity
    val ySign = if (settings.invertY) -1f else 1f
    synchronized(stateLock) {
      yaw -= dx * sens
      pitch = (pitch - dy * sens * ySign).coerceIn(-1.25f, 1.25f)
    }
  }

  fun toggleFlashlight() {
    synchronized(stateLock) {
      if (_hudState.value.screen != GameScreen.PLAYING || _hudState.value.isPaused) return
      if (!flashlightOn && battery <= 0.5f) {
        showToast("Flashlight battery depleted! Use a Battery Pack from Pack.")
        audioEngine.playDoorLocked()
        return
      }
      flashlightOn = !flashlightOn
      audioEngine.playFlashlightClick()
      syncHudImmediate()
    }
  }

  fun toggleCrouch() {
    synchronized(stateLock) {
      if (_hudState.value.screen != GameScreen.PLAYING || _hudState.value.isPaused) return
      if (isCrouching) {
        val canStand = WorldMath.hasHeadClearanceToStand(
          playerX, playerY, playerZ, 0.34f, 1.75f, worldBoxes, unlockedDoors
        )
        if (canStand) {
          isCrouching = false
        } else {
          showToast("Low ceiling — cannot stand here.")
        }
      } else {
        isCrouching = true
      }
      syncHudImmediate()
    }
  }

  fun toggleSprint() {
    sprintHeld = !sprintHeld
    syncHudImmediate()
  }

  fun requestJump() {
    jumpRequested = true
  }

  fun interact() {
    synchronized(stateLock) {
      val target = currentTarget ?: return
      when (target.kind) {
        InteractableKind.BATTERY -> {
          markCollected(target.id)
          if (battery < 50f) {
            battery = (battery + 75f).coerceAtMost(100f)
            showToast("Inserted Battery Pack (+75% charge)")
          } else {
            addInventoryItem("spare_battery", "Lithium Battery Pack", "Tap to recharge flashlight (+75%).", InventoryItemType.BATTERY)
            showToast("Stored Lithium Battery Pack in Pack")
          }
          audioEngine.playPickup()
        }

        InteractableKind.KEYCARD -> {
          markCollected(target.id)
          val id = target.payloadId ?: target.id
          addInventoryItem(id, target.title, "Facility clearance keycard.", InventoryItemType.KEYCARD)
          audioEngine.playPickup()
          showToast("Acquired: ${target.title}")
          if (id == "key_main_gate") advanceMission(1, "Use the Keycard on the Facility Main Gate.")
          if (id == "key_lab_airlock") checkLabReadiness()
        }

        InteractableKind.MISSION_OBJECT -> {
          markCollected(target.id)
          val id = target.payloadId ?: target.id
          addInventoryItem(id, target.title, "Required for Underground Lab Airlock power.", InventoryItemType.MISSION_OBJECT)
          audioEngine.playPickup()
          showToast("Acquired: ${target.title}")
          checkLabReadiness()
        }

        InteractableKind.DOCUMENT -> {
          markCollected(target.id)
          val doc = GameContent.documents[target.payloadId]
          if (doc != null) {
            if (discoveredClues.none { it.id == doc.id }) discoveredClues.add(doc)
            audioEngine.playPickup()
            _hudState.update { it.copy(activeDocumentModal = doc, isPaused = true) }
          }
        }

        InteractableKind.DOOR -> {
          val req1 = target.requiredItemId
          val req2 = target.secondaryRequiredItemId
          val has1 = req1 == null || hasInventoryItem(req1)
          val has2 = req2 == null || hasInventoryItem(req2)
          if (has1 && has2) {
            target.linkedDoorId?.let { unlockedDoors.add(it) }
            markCollected(target.id)
            audioEngine.playDoorUnlock()
            showToast("Unlocked: ${target.title}")
            if (target.id == "door_main_gate") {
              advanceMission(2, "Search Security & Storage for Lab access. Check the lower vent.")
              triggerRadio("SIGNAL INTERCEPT", "\"Motion detected inside Lobby. Keep quiet... it hears footsteps.\"")
            } else if (target.id == "door_lab_airlock") {
              advanceMission(4, "Descend into the Underground Lab and locate the Signal Core.")
              triggerRadio("CORE PROXIMITY", "\"Harmonic carrier peaking at 144.8 MHz. Reach the transmitter console.\"")
            }
          } else {
            audioEngine.playDoorLocked()
            val missing = when {
              target.id == "door_security_locked" -> "Locked electronically from inside. Try the low crawl vent!"
              req1 == "key_main_gate" -> "Requires Facility Gate Keycard (check Forest Outpost)."
              req1 == "key_lab_airlock" && (!has1 || !has2) -> "Requires Lab Airlock Keycard & Auxiliary Fuse Cell."
              else -> "Locked."
            }
            showToast(missing)
          }
        }

        InteractableKind.SECURITY_OVERRIDE -> {
          target.linkedDoorId?.let { unlockedDoors.add(it) }
          addInventoryItem("security_override_flag", "Security Override", "Door lock disengaged.", InventoryItemType.KEYCARD)
          markCollected(target.id)
          // Also mark the outside door interactable done
          markCollected("door_security_locked")
          audioEngine.playDoorUnlock()
          showToast("Security Wing Door unlocked!")
        }

        InteractableKind.KEYPAD_DOOR -> {
          audioEngine.playKeypadBeep(false)
          _hudState.update { it.copy(showKeypadForDoorId = target.linkedDoorId, isPaused = true) }
        }

        InteractableKind.CHECKPOINT -> {
          val zone = target.payloadId ?: "Facility"
          saveCurrentCheckpoint(zone)
          audioEngine.playRadioChirp()
          showToast("Checkpoint saved: $zone")
        }

        InteractableKind.SIGNAL_CONSOLE -> {
          audioEngine.playRadioChirp()
          _hudState.update { it.copy(showSignalChoiceModal = true, isPaused = true) }
        }
      }
      syncHudImmediate()
    }
  }

  fun submitKeypadCode(code: String): Boolean {
    synchronized(stateLock) {
      if (code == GameContent.STORAGE_KEYPAD_CODE) {
        val doorId = _hudState.value.showKeypadForDoorId ?: "door_storage"
        unlockedDoors.add(doorId)
        markCollected("door_storage_keypad")
        audioEngine.playKeypadBeep(true)
        audioEngine.playDoorUnlock()
        _hudState.update { it.copy(showKeypadForDoorId = null, isPaused = false) }
        showToast("Storage Room unlocked!")
        syncHudImmediate()
        return true
      } else {
        audioEngine.playDoorLocked()
        return false
      }
    }
  }

  fun closeKeypad() {
    _hudState.update { it.copy(showKeypadForDoorId = null, isPaused = false) }
  }

  fun closeDocumentModal() {
    _hudState.update { it.copy(activeDocumentModal = null, isPaused = false) }
  }

  fun useBatteryFromInventory() {
    synchronized(stateLock) {
      val idx = inventory.indexOfFirst { it.type == InventoryItemType.BATTERY && it.quantity > 0 }
      if (idx < 0) {
        showToast("No spare battery packs in inventory.")
        return
      }
      if (battery >= 99f) {
        showToast("Flashlight battery is already full.")
        return
      }
      val curr = inventory[idx]
      if (curr.quantity > 1) {
        inventory[idx] = curr.copy(quantity = curr.quantity - 1)
      } else {
        inventory.removeAt(idx)
      }
      battery = (battery + 75f).coerceAtMost(100f)
      audioEngine.playPickup()
      showToast("Recharged flashlight to ${battery.toInt()}%")
      syncHudImmediate()
    }
  }

  fun triggerEnding(ending: EndingType) {
    synchronized(stateLock) {
      audioEngine.isPlayingMode = false
      audioEngine.playRadioChirp()
      _hudState.update {
        it.copy(
          screen = GameScreen.ENDING,
          showSignalChoiceModal = false,
          isPaused = false,
          endingType = ending,
          elapsedSeconds = elapsedSeconds,
          discoveredClues = discoveredClues.toList()
        )
      }
    }
  }

  fun saveManualCheckpoint() {
    synchronized(stateLock) {
      val zone = detectZoneName(playerZ)
      saveCurrentCheckpoint(zone)
      showToast("Progress saved ($zone)")
    }
  }

  private fun saveCurrentCheckpoint(zone: String) {
    val cp = CheckpointData(
      hasSave = true,
      zoneName = zone,
      playerX = playerX,
      playerY = playerY,
      playerZ = playerZ,
      yaw = yaw,
      battery = battery,
      flashlightOn = flashlightOn,
      collectedIdsCsv = collectedIds.joinToString(","),
      unlockedDoorIdsCsv = unlockedDoors.joinToString(","),
      missionIndex = missionIndex,
      elapsedSeconds = elapsedSeconds,
      difficulty = settings.difficulty
    )
    onSaveCheckpointRequested(cp)
  }

  fun setPaused(paused: Boolean) {
    _hudState.update {
      it.copy(
        isPaused = paused,
        showInventory = if (!paused) false else it.showInventory,
        showSettings = if (!paused) false else it.showSettings,
        showRadioDecoder = if (!paused) false else it.showRadioDecoder
      )
    }
    audioEngine.isPlayingMode = !paused && _hudState.value.screen == GameScreen.PLAYING
  }

  fun setShowInventory(show: Boolean) {
    _hudState.update { it.copy(showInventory = show, isPaused = show || it.showSettings) }
  }

  fun setShowRadioDecoder(show: Boolean) {
    _hudState.update { it.copy(showRadioDecoder = show, isPaused = show || it.showSettings) }
    audioEngine.isPlayingMode = !show && _hudState.value.screen == GameScreen.PLAYING
  }

  fun setShowSettings(show: Boolean) {
    _hudState.update { it.copy(showSettings = show) }
  }

  fun setShowControlsGuide(show: Boolean) {
    _hudState.update { it.copy(showControlsGuide = show) }
  }

  fun returnToMainMenu() {
    audioEngine.isPlayingMode = false
    _hudState.update {
      it.copy(
        screen = GameScreen.MAIN_MENU,
        isPaused = false,
        showInventory = false,
        showSettings = false,
        showRadioDecoder = false,
        showSignalChoiceModal = false,
        showKeypadForDoorId = null,
        activeDocumentModal = null
      )
    }
  }

  fun stepFrame(dt: Float) {
    synchronized(stateLock) {
      val state = _hudState.value
      if (state.screen != GameScreen.PLAYING || state.isPaused) {
        audioEngine.dangerLevel = 0f
        return
      }

      worldTime += dt
      elapsedSecAccum += dt
      if (elapsedSecAccum >= 1f) {
        elapsedSecAccum -= 1f
        elapsedSeconds++
      }

      if (radioTimer > 0f) {
        radioTimer -= dt
        if (radioTimer <= 0f) {
          _hudState.update { it.copy(radioBannerTitle = null, radioBannerText = null) }
        }
      }
      if (toastTimer > 0f) {
        toastTimer -= dt
        if (toastTimer <= 0f) {
          _hudState.update { it.copy(statusToast = null) }
        }
      }

      stepPlayerMovement(dt)
      stepFlashlight(dt)
      stepEnemyAi(dt)
      stepInteractionRaycast()

      hudSyncAccum += dt
      if (hudSyncAccum >= 0.08f) {
        hudSyncAccum = 0f
        syncHudImmediate()
      }
    }
  }

  private fun stepPlayerMovement(dt: Float) {
    // Smooth crouch height & ceiling check
    val targetCrouch = if (isCrouching) 1f else 0f
    crouchBlend += (targetCrouch - crouchBlend) * (dt * 10f).coerceAtMost(1f)
    val playerHeight = 1.75f - 0.80f * crouchBlend

    val forwardX = -sin(yaw)
    val forwardZ = -cos(yaw)
    val rightX = cos(yaw)
    val rightZ = -sin(yaw)

    var moveX = forwardX * moveInputY + rightX * moveInputX
    var moveZ = forwardZ * moveInputY + rightZ * moveInputX
    val mag = sqrt(moveX * moveX + moveZ * moveZ)
    if (mag > 1f) {
      moveX /= mag
      moveZ /= mag
    }

    val isMoving = mag > 0.12f
    val sprinting = sprintHeld && isMoving && !isCrouching && moveInputY > 0.25f
    val speed = when {
      isCrouching -> 2.35f
      sprinting -> 5.9f
      else -> 3.85f
    }

    val stepX = moveX * speed * dt
    val stepZ = moveZ * speed * dt
    val radius = 0.34f

    if (!WorldMath.collidesPlayer(playerX + stepX, playerY, playerZ, radius, playerHeight, worldBoxes, unlockedDoors)) {
      playerX += stepX
    }
    if (!WorldMath.collidesPlayer(playerX, playerY, playerZ + stepZ, radius, playerHeight, worldBoxes, unlockedDoors)) {
      playerZ += stepZ
    }

    // Jump & gravity
    if (jumpRequested) {
      jumpRequested = false
      if (onGround && !isCrouching) {
        velY = 4.9f
        onGround = false
      }
    }
    velY -= 14.5f * dt
    val nextY = playerY + velY * dt
    if (nextY <= 0f) {
      playerY = 0f
      velY = 0f
      onGround = true
    } else {
      playerY = nextY
      onGround = false
    }

    // Head bob & footstep cadence
    if (isMoving && onGround) {
      val bobRate = if (sprinting) 12.5f else if (isCrouching) 6.5f else 9.0f
      headBobTimer += dt * bobRate
      val halfCycle = (headBobTimer / Math.PI.toFloat()).toInt()
      if (halfCycle != lastStepHalfCycle) {
        lastStepHalfCycle = halfCycle
        audioEngine.playFootstep(outdoors = playerZ > 4f, sprinting = sprinting)
      }
    } else {
      headBobTimer = 0f
      lastStepHalfCycle = 0
    }
    audioEngine.isOutdoors = playerZ > 4f
  }

  private fun stepFlashlight(dt: Float) {
    if (flashlightOn) {
      battery = (battery - 0.45f * settings.difficulty.batteryDrainMultiplier * dt).coerceAtLeast(0f)
      if (battery <= 0.01f) {
        battery = 0f
        flashlightOn = false
        audioEngine.playFlashlightClick()
        showToast("Flashlight battery drained!")
      }
    }
  }

  private fun stepEnemyAi(dt: Float) {
    val playerInside = playerZ < 4.5f
    if (!playerInside) {
      // Patrol inside facility quietly until player enters
      enemyState = EnemyAiState.PATROL
      audioEngine.dangerLevel = 0f
      moveEnemyToward(GameContent.patrolWaypoints[patrolIdx], 1.5f * settings.difficulty.enemySpeedMultiplier, dt)
      if (distXZ(enemyX, enemyZ, GameContent.patrolWaypoints[patrolIdx].x, GameContent.patrolWaypoints[patrolIdx].z) < 0.8f) {
        patrolIdx = (patrolIdx + 1) % GameContent.patrolWaypoints.size
      }
      return
    }

    val diff = settings.difficulty
    val distToPlayer = distXZ(enemyX, enemyZ, playerX, playerZ)
    val eyeFrom = Vec3(enemyX, 1.65f, enemyZ)
    val eyeTo = Vec3(playerX, if (isCrouching) 0.85f else 1.45f, playerZ)
    val hasLos = WorldMath.hasLineOfSight(eyeFrom, eyeTo, worldBoxes, unlockedDoors)

    val stealthFactor = when {
      isCrouching && !flashlightOn -> 0.42f
      isCrouching -> 0.68f
      !flashlightOn -> 0.72f
      else -> 1.0f
    }
    val sightRange = 13.5f * diff.visionRangeMultiplier * stealthFactor
    val hearRange = if (sprintHeld && !isCrouching && (moveInputX != 0f || moveInputY != 0f)) 11.5f else 3.2f

    val canSeePlayer = hasLos && distToPlayer <= sightRange
    val canHearPlayer = distToPlayer <= hearRange

    stateTimer += dt

    when (enemyState) {
      EnemyAiState.PATROL -> {
        val wp = GameContent.patrolWaypoints[patrolIdx]
        moveEnemyToward(wp, 1.7f * diff.enemySpeedMultiplier, dt)
        if (distXZ(enemyX, enemyZ, wp.x, wp.z) < 0.9f) {
          patrolIdx = (patrolIdx + 1) % GameContent.patrolWaypoints.size
        }
        if (canSeePlayer) {
          enemyState = EnemyAiState.DETECTION
          stateTimer = 0f
          investigateTarget = Vec3(playerX, 0f, playerZ)
        } else if (canHearPlayer) {
          enemyState = EnemyAiState.INVESTIGATE
          stateTimer = 0f
          investigateTarget = Vec3(playerX, 0f, playerZ)
        }
      }

      EnemyAiState.INVESTIGATE -> {
        moveEnemyToward(investigateTarget, 2.3f * diff.enemySpeedMultiplier, dt)
        if (canSeePlayer) {
          enemyState = EnemyAiState.DETECTION
          stateTimer = 0f
          investigateTarget = Vec3(playerX, 0f, playerZ)
        } else if (distXZ(enemyX, enemyZ, investigateTarget.x, investigateTarget.z) < 1.0f || stateTimer > 5.5f) {
          enemyState = EnemyAiState.SEARCH
          stateTimer = 0f
        }
      }

      EnemyAiState.DETECTION -> {
        investigateTarget = Vec3(playerX, 0f, playerZ)
        faceToward(playerX, playerZ, dt)
        if (!canSeePlayer && stateTimer > 1.2f) {
          enemyState = EnemyAiState.INVESTIGATE
          stateTimer = 0f
        } else if (canSeePlayer && stateTimer >= 0.75f) {
          enemyState = EnemyAiState.CHASE
          stateTimer = 0f
          audioEngine.playAlertSting()
        }
      }

      EnemyAiState.CHASE -> {
        investigateTarget = Vec3(playerX, 0f, playerZ)
        moveEnemyToward(investigateTarget, 3.35f * diff.enemySpeedMultiplier, dt)
        if (distToPlayer < 1.05f) {
          // Caught by The Stalker -> Game Over (can instantly reload checkpoint!)
          audioEngine.isPlayingMode = false
          audioEngine.playAlertSting()
          _hudState.update { it.copy(screen = GameScreen.GAME_OVER, dangerIntensity = 1f) }
          return
        }
        if (!canSeePlayer && stateTimer > 3.5f) {
          enemyState = EnemyAiState.SEARCH
          stateTimer = 0f
        } else if (canSeePlayer) {
          stateTimer = 0f
        }
      }

      EnemyAiState.SEARCH -> {
        // Look around last known location
        enemyYaw += dt * 1.4f
        if (canSeePlayer) {
          enemyState = EnemyAiState.CHASE
          stateTimer = 0f
          audioEngine.playAlertSting()
        } else if (canHearPlayer) {
          enemyState = EnemyAiState.INVESTIGATE
          investigateTarget = Vec3(playerX, 0f, playerZ)
          stateTimer = 0f
        } else if (stateTimer > 4.2f) {
          enemyState = EnemyAiState.RETURN_TO_PATROL
          stateTimer = 0f
        }
      }

      EnemyAiState.RETURN_TO_PATROL -> {
        val wp = GameContent.patrolWaypoints[patrolIdx]
        moveEnemyToward(wp, 1.9f * diff.enemySpeedMultiplier, dt)
        if (canSeePlayer) {
          enemyState = EnemyAiState.DETECTION
          stateTimer = 0f
        } else if (distXZ(enemyX, enemyZ, wp.x, wp.z) < 1.0f) {
          enemyState = EnemyAiState.PATROL
          stateTimer = 0f
        }
      }
    }

    val danger = ((14f - distToPlayer) / 14f).coerceIn(0f, 1f) *
      when (enemyState) {
        EnemyAiState.CHASE -> 1.0f
        EnemyAiState.DETECTION -> 0.85f
        EnemyAiState.INVESTIGATE, EnemyAiState.SEARCH -> 0.55f
        else -> 0.28f
      }
    lastDanger = danger
    audioEngine.dangerLevel = danger
  }

  private fun moveEnemyToward(target: Vec3, speed: Float, dt: Float) {
    pathRecalcTimer -= dt
    if (pathRecalcTimer <= 0f) {
      pathRecalcTimer = 0.35f
      cachedNextWaypoint = navigator.findNextWaypoint(
        enemyX, enemyZ, target.x, target.z, worldBoxes, unlockedDoors
      )
    }
    val dest = if (distXZ(enemyX, enemyZ, target.x, target.z) < 2.1f) target else cachedNextWaypoint
    val dx = dest.x - enemyX
    val dz = dest.z - enemyZ
    val dist = sqrt(dx * dx + dz * dz)
    if (dist > 0.05f) {
      val nx = dx / dist
      val nz = dz / dist
      val step = (speed * dt).coerceAtMost(dist)
      enemyX += nx * step
      enemyZ += nz * step
      enemyYaw = atan2(nx, nz)
    }
  }

  private fun faceToward(tx: Float, tz: Float, dt: Float) {
    val targetYaw = atan2(tx - enemyX, tz - enemyZ)
    enemyYaw += (targetYaw - enemyYaw) * (dt * 6f).coerceAtMost(1f)
  }

  private fun stepInteractionRaycast() {
    val eyeY = playerY + (1.65f - 0.72f * crouchBlend)
    val cosP = cos(pitch)
    val lookDir = Vec3(
      -sin(yaw) * cosP,
      sin(pitch),
      -cos(yaw) * cosP
    ).normalized()
    val origin = Vec3(playerX, eyeY, playerZ)

    val wallDist = WorldMath.raycastBoxes(origin, lookDir, 3.3f, worldBoxes, unlockedDoors) ?: 3.3f
    var bestItem: WorldInteractable? = null
    var bestDist = wallDist + 0.35f

    for (item in interactables) {
      if (item.collected) continue
      val hit = WorldMath.intersectRaySphere(origin, lookDir, item.x, item.y, item.z, item.radius, 3.3f)
      if (hit != null && hit < bestDist) {
        bestDist = hit
        bestItem = item
      }
    }
    currentTarget = bestItem
  }

  fun renderSnapshot(): RenderSnapshot {
    synchronized(stateLock) {
      val bobAmp = if (headBobTimer > 0f) (if (sprintHeld && !isCrouching) 0.065f else 0.036f) else 0f
      val bobY = sin(headBobTimer) * bobAmp
      val eyeY = playerY + (1.65f - 0.72f * crouchBlend) + bobY
      val cosP = cos(pitch)
      val lx = -sin(yaw) * cosP
      val ly = sin(pitch)
      val lz = -cos(yaw) * cosP

      var flashPower = if (flashlightOn && battery > 0f) 1.0f else 0.0f
      if (flashlightOn && battery in 0.1f..20f) {
        val flick = sin(worldTime * 27f) * cos(worldTime * 13f)
        if (flick > 0.65f) flashPower *= 0.25f
      }
      if (lastDanger > 0.75f && sin(worldTime * 34f) > 0.8f) {
        flashPower *= 0.45f
      }

      return RenderSnapshot(
        camX = playerX,
        camY = eyeY,
        camZ = playerZ,
        lookX = lx,
        lookY = ly,
        lookZ = lz,
        flashlightIntensity = flashPower,
        worldTime = worldTime,
        unlockedDoors = unlockedDoors.toSet(),
        interactables = interactables.toList(),
        enemyX = enemyX,
        enemyZ = enemyZ,
        enemyYaw = enemyYaw,
        enemyState = enemyState,
        particleCount = settings.graphicsQuality.particleCount
      )
    }
  }

  private fun syncHudImmediate() {
    val canStand = WorldMath.hasHeadClearanceToStand(
      playerX, playerY, playerZ, 0.34f, 1.75f, worldBoxes, unlockedDoors
    )
    val target = currentTarget
    _hudState.update {
      it.copy(
        zoneName = detectZoneName(playerZ),
        missionObjective = objectiveForMission(missionIndex),
        batteryPercent = battery,
        flashlightOn = flashlightOn,
        isCrouching = isCrouching,
        isCrouchBlockedAbove = isCrouching && !canStand,
        isSprinting = sprintHeld && !isCrouching,
        interactionPrompt = target?.promptText,
        interactionActionLabel = target?.title,
        enemyState = enemyState,
        dangerIntensity = lastDanger,
        inventoryItems = inventory.toList(),
        discoveredClues = discoveredClues.toList(),
        elapsedSeconds = elapsedSeconds
      )
    }
  }

  private fun detectZoneName(z: Float): String = when {
    z > 4f -> "SECTOR 7 FOREST"
    z > -8f -> "RESEARCH FACILITY — WING A"
    z > -18f -> "NORTH CORRIDOR"
    else -> "UNDERGROUND SIGNAL LAB"
  }

  private fun objectiveForMission(index: Int): String = when (index) {
    0 -> "Explore the Forest Outpost to find the Facility Gate Keycard."
    1 -> "Unlock and enter the Research Facility Main Gate."
    2 -> "Crawl into Security & unlock Storage (code inside) for Lab access."
    3 -> "Take the Lab Keycard & Fuse Cell to the North Lab Airlock."
    else -> "Navigate the Underground Lab and reach the Signal Core Console."
  }

  private fun checkLabReadiness() {
    if (hasInventoryItem("key_lab_airlock") && hasInventoryItem("item_fuse_cell")) {
      advanceMission(3, objectiveForMission(3))
    }
  }

  private fun advanceMission(nextIdx: Int, toast: String? = null) {
    if (nextIdx > missionIndex) {
      missionIndex = nextIdx
      if (toast != null) showToast(toast)
    }
  }

  private fun markCollected(id: String) {
    collectedIds.add(id)
    val idx = interactables.indexOfFirst { it.id == id }
    if (idx >= 0) {
      interactables[idx] = interactables[idx].copy(collected = true)
    }
  }

  private fun addInventoryItem(id: String, name: String, desc: String, type: InventoryItemType) {
    val idx = inventory.indexOfFirst { it.id == id }
    if (idx >= 0) {
      inventory[idx] = inventory[idx].copy(quantity = inventory[idx].quantity + 1)
    } else {
      inventory.add(InventoryItem(id, name, desc, type, 1))
    }
  }

  private fun hasInventoryItem(id: String): Boolean = inventory.any { it.id == id }

  private fun triggerRadio(title: String, body: String) {
    audioEngine.playRadioChirp()
    radioTimer = 7.5f
    _hudState.update { it.copy(radioBannerTitle = title, radioBannerText = body) }
  }

  private fun showToast(msg: String) {
    toastTimer = 3.5f
    _hudState.update { it.copy(statusToast = msg) }
  }

  private fun distXZ(ax: Float, az: Float, bx: Float, bz: Float): Float {
    val dx = ax - bx
    val dz = az - bz
    return sqrt(dx * dx + dz * dz)
  }
}
