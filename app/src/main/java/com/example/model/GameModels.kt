package com.example.model

enum class GameScreen {
  MAIN_MENU,
  PLAYING,
  GAME_OVER,
  ENDING
}

enum class Difficulty(
  val label: String,
  val subtitle: String,
  val enemySpeedMultiplier: Float,
  val visionRangeMultiplier: Float,
  val batteryDrainMultiplier: Float
) {
  STORY(
    label = "STORY",
    subtitle = "Reduced threat, slower battery drain",
    enemySpeedMultiplier = 0.72f,
    visionRangeMultiplier = 0.75f,
    batteryDrainMultiplier = 0.65f
  ),
  STANDARD(
    label = "STANDARD",
    subtitle = "Balanced survival horror tension",
    enemySpeedMultiplier = 1.0f,
    visionRangeMultiplier = 1.0f,
    batteryDrainMultiplier = 1.0f
  ),
  NIGHTMARE(
    label = "NIGHTMARE",
    subtitle = "Relentless pursuit, scarce power",
    enemySpeedMultiplier = 1.25f,
    visionRangeMultiplier = 1.28f,
    batteryDrainMultiplier = 1.35f
  )
}

enum class GraphicsQuality(val label: String, val renderScale: Float, val particleCount: Int) {
  LOW("MOBILE LOW", 0.68f, 45),
  MEDIUM("BALANCED", 0.85f, 85),
  HIGH("HIGH", 1.0f, 140)
}

enum class EnemyAiState {
  PATROL,
  INVESTIGATE,
  DETECTION,
  CHASE,
  SEARCH,
  RETURN_TO_PATROL
}

enum class EndingType(
  val title: String,
  val subtitle: String,
  val epilogue: String
) {
  SILENCE_SIGNAL(
    title = "ENDING A: SIGNAL SILENCED",
    subtitle = "THE RESONANCE COLLAPSES",
    epilogue = "You severed the underground core before the containment breach could widen. As the forest falls dead silent, only the crunch of pine needles beneath your boots remains—though the static in your radio never quite stops."
  ),
  BROADCAST_TRUTH(
    title = "ENDING B: TRUTH TRANSMITTED",
    subtitle = "FREQUENCY 144.8 MHz — GLOBAL RELAY",
    epilogue = "You overrode the lockdown and transmitted Project Echo's archives across every open band. Someone out there now knows what lies beneath Sector 7—and whatever answered the signal knows you are still inside."
  )
}

enum class InventoryItemType {
  KEYCARD,
  BATTERY,
  MISSION_OBJECT
}

data class InventoryItem(
  val id: String,
  val name: String,
  val description: String,
  val type: InventoryItemType,
  val quantity: Int = 1
)

data class ClueDocument(
  val id: String,
  val title: String,
  val timestamp: String,
  val body: String
)

enum class InteractableKind {
  DOOR,
  BATTERY,
  KEYCARD,
  MISSION_OBJECT,
  DOCUMENT,
  KEYPAD_DOOR,
  SECURITY_OVERRIDE,
  CHECKPOINT,
  SIGNAL_CONSOLE
}

data class WorldInteractable(
  val id: String,
  val kind: InteractableKind,
  val title: String,
  val promptText: String,
  val x: Float,
  val y: Float,
  val z: Float,
  val radius: Float = 0.75f,
  val requiredItemId: String? = null,
  val secondaryRequiredItemId: String? = null,
  val linkedDoorId: String? = null,
  val payloadId: String? = null,
  val collected: Boolean = false,
  val unlocked: Boolean = false
)

enum class MaterialKind {
  FOREST_GROUND,
  CONCRETE_WALL,
  RUST_METAL,
  LAB_TILE,
  PINE_BARK,
  PINE_NEEDLE,
  EMISSIVE_RED,
  EMISSIVE_CYAN,
  EMISSIVE_AMBER
}

data class WorldBox(
  val minX: Float,
  val minY: Float,
  val minZ: Float,
  val maxX: Float,
  val maxY: Float,
  val maxZ: Float,
  val material: MaterialKind,
  val collidable: Boolean = true,
  val doorId: String? = null,
  val textureScale: Float = 1.0f
)

data class PointLightSource(
  val x: Float,
  val y: Float,
  val z: Float,
  val r: Float,
  val g: Float,
  val b: Float,
  val intensity: Float,
  val flickerSpeed: Float = 0f,
  val radius: Float = 9.0f
)

data class GameSettings(
  val difficulty: Difficulty = Difficulty.STANDARD,
  val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
  val lookSensitivity: Float = 1.0f,
  val masterVolume: Float = 0.85f,
  val invertY: Boolean = false,
  val controlsOpacity: Float = 0.75f
)

data class CheckpointData(
  val hasSave: Boolean = false,
  val zoneName: String = "Forest Outpost",
  val playerX: Float = 0f,
  val playerY: Float = 0f,
  val playerZ: Float = 18f,
  val yaw: Float = 0f,
  val battery: Float = 100f,
  val flashlightOn: Boolean = true,
  val collectedIdsCsv: String = "",
  val unlockedDoorIdsCsv: String = "",
  val missionIndex: Int = 0,
  val elapsedSeconds: Int = 0,
  val difficulty: Difficulty = Difficulty.STANDARD
)

data class HudState(
  val screen: GameScreen = GameScreen.MAIN_MENU,
  val isPaused: Boolean = false,
  val showInventory: Boolean = false,
  val showSettings: Boolean = false,
  val showControlsGuide: Boolean = false,
  val showRadioDecoder: Boolean = false,
  val showKeypadForDoorId: String? = null,
  val showSignalChoiceModal: Boolean = false,
  val activeDocumentModal: ClueDocument? = null,
  val zoneName: String = "SECTOR 7 FOREST",
  val missionObjective: String = "Investigate the forest outpost for facility access.",
  val batteryPercent: Float = 100f,
  val flashlightOn: Boolean = true,
  val isCrouching: Boolean = false,
  val isCrouchBlockedAbove: Boolean = false,
  val isSprinting: Boolean = false,
  val interactionPrompt: String? = null,
  val interactionActionLabel: String? = null,
  val radioBannerTitle: String? = null,
  val radioBannerText: String? = null,
  val enemyState: EnemyAiState = EnemyAiState.PATROL,
  val dangerIntensity: Float = 0f,
  val inventoryItems: List<InventoryItem> = emptyList(),
  val discoveredClues: List<ClueDocument> = emptyList(),
  val statusToast: String? = null,
  val elapsedSeconds: Int = 0,
  val endingType: EndingType? = null
)
