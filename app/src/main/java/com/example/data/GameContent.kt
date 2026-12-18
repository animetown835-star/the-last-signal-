package com.example.data

import com.example.engine.Vec3
import com.example.model.ClueDocument
import com.example.model.InteractableKind
import com.example.model.MaterialKind
import com.example.model.PointLightSource
import com.example.model.WorldBox
import com.example.model.WorldInteractable

object GameContent {

  const val STORAGE_KEYPAD_CODE = "4829"

  val documents: Map<String, ClueDocument> = mapOf(
    "doc_outpost_log" to ClueDocument(
      id = "doc_outpost_log",
      title = "RANGER OUTPOST LOG #04",
      timestamp = "OCT 19 // 02:14",
      body = "The 144.8 MHz carrier began pulsing from beneath Sector 7 three nights ago. All staff evacuated the upper compound, yet the main gate remains sealed on emergency backup. If you're reading this, grab the spare gate keycard on the bench and keep your flashlight beam low inside."
    ),
    "doc_security_memo" to ClueDocument(
      id = "doc_security_memo",
      title = "SECURITY OVERRIDE MEMO",
      timestamp = "OCT 21 // 23:41",
      body = "Maintenance sealed the Security wing after the containment alarm tripped, leaving only the lower crawl vent open. Storage Room keypad has been rotated to 4829. The auxiliary Lab Fuse Cell is locked inside Storage—we need it to power the underground airlock."
    ),
    "doc_echo_warning" to ClueDocument(
      id = "doc_echo_warning",
      title = "PROJECT ECHO — INCIDENT BRIEF",
      timestamp = "OCT 22 // 01:08",
      body = "The Resonant Entity does not hunt by sight alone. It tracks sprinting footsteps and high-lumen beams across the corridors. When its static fills your headset, crouch behind concrete cover and kill your flashlight until it passes."
    ),
    "doc_signal_truth" to ClueDocument(
      id = "doc_signal_truth",
      title = "CLASSIFIED: THE LAST SIGNAL",
      timestamp = "OCT 22 // 03:55",
      body = "The transmission wasn't an SOS—it was a harmonic lure amplifying subterranean echoes. At the Signal Core Console, you have two choices: sever the core forever to protect the valley, or broadcast the encrypted research logs to the outside world."
    )
  )

  val patrolWaypoints: List<Vec3> = listOf(
    Vec3(0f, 0f, -2.5f),
    Vec3(0f, 0f, -13.0f),
    Vec3(-2.5f, 0f, -23.0f),
    Vec3(7.0f, 0f, -27.0f),
    Vec3(-7.0f, 0f, -29.0f),
    Vec3(0f, 0f, -14.0f),
    Vec3(3.5f, 0f, -3.5f)
  )

  fun buildWorldBoxes(): List<WorldBox> {
    val boxes = mutableListOf<WorldBox>()

    // 1. Grounds & Floors
    // Exterior forest ground
    boxes += WorldBox(-20f, -0.4f, 4f, 20f, 0f, 24f, MaterialKind.FOREST_GROUND, textureScale = 6f)
    // Research Facility ground (Lobby, Security, Storage, Corridor)
    boxes += WorldBox(-14.5f, -0.4f, -18f, 14.5f, 0f, 4.2f, MaterialKind.CONCRETE_WALL, textureScale = 5f)
    // Underground Lab tile floor
    boxes += WorldBox(-12.5f, -0.4f, -40.5f, 12.5f, 0f, -18f, MaterialKind.LAB_TILE, textureScale = 5f)

    // Ceilings inside facility & lab
    boxes += WorldBox(-14.5f, 3.6f, -18f, 14.5f, 4.0f, 4.2f, MaterialKind.CONCRETE_WALL, textureScale = 5f)
    boxes += WorldBox(-12.5f, 3.8f, -40.5f, 12.5f, 4.2f, -18f, MaterialKind.CONCRETE_WALL, textureScale = 5f)

    // 2. Forest Boundary & Outpost Shed
    // Perimeter boundary walls (invisible/rocky berm feel using dark pine border)
    boxes += WorldBox(-20f, 0f, 22f, 20f, 4f, 23f, MaterialKind.PINE_BARK, textureScale = 4f)
    boxes += WorldBox(-20f, 0f, 4f, -18f, 4f, 22f, MaterialKind.PINE_BARK, textureScale = 4f)
    boxes += WorldBox(18f, 0f, 4f, 20f, 4f, 22f, MaterialKind.PINE_BARK, textureScale = 4f)

    // Forest Ranger Outpost Shed (X: -12..-6, Z: 6..12)
    boxes += WorldBox(-12f, 0f, 6f, -11.6f, 2.9f, 12f, MaterialKind.RUST_METAL, textureScale = 2f)
    boxes += WorldBox(-12f, 0f, 5.7f, -6f, 2.9f, 6.1f, MaterialKind.RUST_METAL, textureScale = 2f)
    boxes += WorldBox(-12f, 0f, 11.7f, -6f, 2.9f, 12.1f, MaterialKind.RUST_METAL, textureScale = 2f)
    // Outpost East wall with doorway at Z: 8..10
    boxes += WorldBox(-6.3f, 0f, 6f, -5.9f, 2.9f, 8f, MaterialKind.RUST_METAL, textureScale = 1.5f)
    boxes += WorldBox(-6.3f, 0f, 10f, -5.9f, 2.9f, 12f, MaterialKind.RUST_METAL, textureScale = 1.5f)
    boxes += WorldBox(-12.2f, 2.9f, 5.7f, -5.8f, 3.2f, 12.1f, MaterialKind.RUST_METAL, textureScale = 2f)
    // Outpost desk
    boxes += WorldBox(-11.2f, 0f, 7.2f, -9.8f, 0.85f, 10.8f, MaterialKind.RUST_METAL, textureScale = 1f)

    // Radio Tower in Forest (X: 9..11, Z: 11..13)
    boxes += WorldBox(9.3f, 0f, 11.3f, 10.7f, 1.2f, 12.7f, MaterialKind.CONCRETE_WALL, textureScale = 1f)
    boxes += WorldBox(9.75f, 1.2f, 11.75f, 10.25f, 11.5f, 12.25f, MaterialKind.RUST_METAL, textureScale = 3f)
    boxes += WorldBox(9.65f, 11.5f, 11.65f, 10.35f, 12.1f, 12.35f, MaterialKind.EMISSIVE_RED, collidable = false)

    // Decorative 3D Pine Trees across Forest
    val treeCoords = listOf(
      -15f to 17f, -15f to 10f, -14.5f to 6f,
      -3.5f to 14f, 4.5f to 16f, 13.5f to 17f,
      14f to 9f, 6.5f to 8.5f, -8.5f to 16.5f,
      7f to 19.5f, -11f to 19.5f, 15.5f to 13.5f
    )
    for ((tx, tz) in treeCoords) {
      boxes += WorldBox(tx - 0.35f, 0f, tz - 0.35f, tx + 0.35f, 3.2f, tz + 0.35f, MaterialKind.PINE_BARK, textureScale = 1.5f)
      boxes += WorldBox(tx - 1.5f, 2.4f, tz - 1.5f, tx + 1.5f, 4.5f, tz + 1.5f, MaterialKind.PINE_NEEDLE, collidable = false, textureScale = 1.5f)
      boxes += WorldBox(tx - 1.0f, 4.5f, tz - 1.0f, tx + 1.0f, 6.4f, tz + 1.0f, MaterialKind.PINE_NEEDLE, collidable = false, textureScale = 1.2f)
    }

    // 3. Research Facility Outer & Main Gate (Z = 4)
    boxes += WorldBox(-14.5f, 0f, 3.6f, -1.5f, 3.8f, 4.4f, MaterialKind.CONCRETE_WALL, textureScale = 3f)
    boxes += WorldBox(1.5f, 0f, 3.6f, 14.5f, 3.8f, 4.4f, MaterialKind.CONCRETE_WALL, textureScale = 3f)
    boxes += WorldBox(-1.5f, 2.8f, 3.6f, 1.5f, 3.8f, 4.4f, MaterialKind.CONCRETE_WALL, textureScale = 1.5f)
    // Main Gate Door (door_main_gate)
    boxes += WorldBox(-1.5f, 0f, 3.8f, 1.5f, 2.8f, 4.2f, MaterialKind.RUST_METAL, doorId = "door_main_gate", textureScale = 1.5f)

    // Facility West & East outer walls (Z: -18..4)
    boxes += WorldBox(-14.5f, 0f, -18f, -14.0f, 3.6f, 4.0f, MaterialKind.CONCRETE_WALL, textureScale = 4f)
    boxes += WorldBox(14.0f, 0f, -18f, 14.5f, 3.6f, 4.0f, MaterialKind.CONCRETE_WALL, textureScale = 4f)

    // North wall of Security & Storage Wings (Z = -8), leaving corridor X: -4..4 open
    boxes += WorldBox(-14.0f, 0f, -8.3f, -4.0f, 3.6f, -7.8f, MaterialKind.CONCRETE_WALL, textureScale = 3f)
    boxes += WorldBox(4.0f, 0f, -8.3f, 14.0f, 3.6f, -7.8f, MaterialKind.CONCRETE_WALL, textureScale = 3f)
    // Corridor side walls (X = -4 and X = +4, Z: -18..-8)
    boxes += WorldBox(-4.3f, 0f, -18f, -3.9f, 3.6f, -8f, MaterialKind.CONCRETE_WALL, textureScale = 3f)
    boxes += WorldBox(3.9f, 0f, -18f, 4.3f, 3.6f, -8f, MaterialKind.CONCRETE_WALL, textureScale = 3f)

    // Security Room Partition (X = -6, Z: -8..4)
    boxes += WorldBox(-6.3f, 0f, -8.0f, -5.8f, 3.6f, -3.0f, MaterialKind.CONCRETE_WALL, textureScale = 2f)
    boxes += WorldBox(-6.3f, 0f, -1.0f, -5.8f, 3.6f, 1.0f, MaterialKind.CONCRETE_WALL, textureScale = 1.5f)
    boxes += WorldBox(-6.3f, 0f, 3.0f, -5.8f, 3.6f, 4.0f, MaterialKind.CONCRETE_WALL, textureScale = 1.5f)
    // Door header above Security Door
    boxes += WorldBox(-6.3f, 2.7f, -3.0f, -5.8f, 3.6f, -1.0f, MaterialKind.CONCRETE_WALL, textureScale = 1f)
    // Security Door (locked electronically from outside)
    boxes += WorldBox(-6.2f, 0f, -3.0f, -5.9f, 2.7f, -1.0f, MaterialKind.RUST_METAL, doorId = "door_security", textureScale = 1f)
    // Low Maintenance Crawl Vent at Z: 1..3 (clearance = 1.35m -> requires crouching + blocks standing up!)
    boxes += WorldBox(-6.4f, 1.35f, 1.0f, -5.7f, 3.6f, 3.0f, MaterialKind.RUST_METAL, textureScale = 1f)

    // Storage Room Partition (X = +6, Z: -8..4)
    boxes += WorldBox(5.8f, 0f, -8.0f, 6.3f, 3.6f, -3.0f, MaterialKind.CONCRETE_WALL, textureScale = 2f)
    boxes += WorldBox(5.8f, 0f, -1.0f, 6.3f, 3.6f, 4.0f, MaterialKind.CONCRETE_WALL, textureScale = 2f)
    boxes += WorldBox(5.8f, 2.7f, -3.0f, 6.3f, 3.6f, -1.0f, MaterialKind.CONCRETE_WALL, textureScale = 1f)
    // Storage Keypad Door
    boxes += WorldBox(5.9f, 0f, -3.0f, 6.2f, 2.7f, -1.0f, MaterialKind.RUST_METAL, doorId = "door_storage", textureScale = 1f)

    // Lobby furniture & Checkpoint pedestal
    boxes += WorldBox(-2.2f, 0f, -0.5f, 1.2f, 0.9f, 0.4f, MaterialKind.CONCRETE_WALL, textureScale = 1f)
    boxes += WorldBox(-4.6f, 0f, 0.2f, -3.8f, 1.1f, 1.0f, MaterialKind.RUST_METAL, textureScale = 1f)
    boxes += WorldBox(-4.45f, 1.1f, 0.45f, -3.95f, 1.45f, 0.75f, MaterialKind.EMISSIVE_CYAN, collidable = false)

    // Security Room Desk & Override Console
    boxes += WorldBox(-12.5f, 0f, -5.5f, -10.5f, 0.9f, -1.5f, MaterialKind.RUST_METAL, textureScale = 1.2f)
    boxes += WorldBox(-7.1f, 0.9f, -3.7f, -6.5f, 1.5f, -3.1f, MaterialKind.EMISSIVE_AMBER, collidable = false)

    // Storage Room Crates
    boxes += WorldBox(9.0f, 0f, -6.2f, 11.2f, 1.2f, -4.4f, MaterialKind.RUST_METAL, textureScale = 1f)
    boxes += WorldBox(10.5f, 0f, 0.5f, 12.2f, 1.4f, 2.2f, MaterialKind.RUST_METAL, textureScale = 1f)

    // 4. Lab Airlock Wall (Z = -18)
    boxes += WorldBox(-14.5f, 0f, -18.4f, -1.5f, 3.8f, -17.7f, MaterialKind.CONCRETE_WALL, textureScale = 3f)
    boxes += WorldBox(1.5f, 0f, -18.4f, 14.5f, 3.8f, -17.7f, MaterialKind.CONCRETE_WALL, textureScale = 3f)
    boxes += WorldBox(-1.5f, 2.8f, -18.4f, 1.5f, 3.8f, -17.7f, MaterialKind.CONCRETE_WALL, textureScale = 1.5f)
    // Lab Airlock Door
    boxes += WorldBox(-1.5f, 0f, -18.2f, 1.5f, 2.8f, -17.8f, MaterialKind.RUST_METAL, doorId = "door_lab_airlock", textureScale = 1.5f)
    // Checkpoint #2 outside Lab Airlock
    boxes += WorldBox(2.6f, 0f, -16.8f, 3.4f, 1.1f, -16.0f, MaterialKind.RUST_METAL, textureScale = 1f)
    boxes += WorldBox(2.75f, 1.1f, -16.65f, 3.25f, 1.45f, -16.15f, MaterialKind.EMISSIVE_CYAN, collidable = false)

    // 5. Underground Laboratory Walls & Pillars (X: -12..12, Z: -40..-18)
    boxes += WorldBox(-12.5f, 0f, -40.5f, -12.0f, 3.8f, -18f, MaterialKind.CONCRETE_WALL, textureScale = 4f)
    boxes += WorldBox(12.0f, 0f, -40.5f, 12.5f, 3.8f, -18f, MaterialKind.CONCRETE_WALL, textureScale = 4f)
    boxes += WorldBox(-12.5f, 0f, -40.5f, 12.5f, 3.8f, -40.0f, MaterialKind.CONCRETE_WALL, textureScale = 4f)

    // Containment Pillars for stealth cover
    val pillars = listOf(-5.5f to -25f, 5.5f to -25f, -5.5f to -32f, 5.5f to -32f)
    for ((px, pz) in pillars) {
      boxes += WorldBox(px - 0.7f, 0f, pz - 0.7f, px + 0.7f, 3.8f, pz + 0.7f, MaterialKind.CONCRETE_WALL, textureScale = 1.5f)
    }

    // Signal Core Transmitter Console at far north (0, 0, -37.2)
    boxes += WorldBox(-1.6f, 0f, -38.2f, 1.6f, 1.15f, -36.5f, MaterialKind.RUST_METAL, textureScale = 1.5f)
    boxes += WorldBox(-0.6f, 1.15f, -37.8f, 0.6f, 3.6f, -36.9f, MaterialKind.EMISSIVE_CYAN, textureScale = 1f)

    // Ceiling emergency light fixtures
    boxes += WorldBox(-0.4f, 3.45f, -3.5f, 0.4f, 3.6f, -2.7f, MaterialKind.EMISSIVE_RED, collidable = false)
    boxes += WorldBox(-0.4f, 3.45f, -13.5f, 0.4f, 3.6f, -12.7f, MaterialKind.EMISSIVE_RED, collidable = false)
    boxes += WorldBox(-0.4f, 3.65f, -28.0f, 0.4f, 3.8f, -27.2f, MaterialKind.EMISSIVE_CYAN, collidable = false)

    return boxes
  }

  fun buildLights(): List<PointLightSource> = listOf(
    // Forest tower crimson beacon
    PointLightSource(10f, 11.5f, 12f, 1.0f, 0.18f, 0.18f, 1.2f, flickerSpeed = 2.2f, radius = 14f),
    // Outpost warm lantern
    PointLightSource(-9.0f, 2.3f, 9.0f, 1.0f, 0.72f, 0.35f, 0.9f, flickerSpeed = 0.8f, radius = 8f),
    // Facility Lobby flickering emergency red
    PointLightSource(0f, 3.2f, -3.1f, 0.95f, 0.2f, 0.2f, 0.85f, flickerSpeed = 5.5f, radius = 10f),
    // Corridor emergency light
    PointLightSource(0f, 3.2f, -13.1f, 0.95f, 0.22f, 0.2f, 0.75f, flickerSpeed = 3.1f, radius = 9.5f),
    // Security room amber terminal glow
    PointLightSource(-10.5f, 2.2f, -3.5f, 0.95f, 0.65f, 0.25f, 0.7f, flickerSpeed = 0f, radius = 8f),
    // Lab containment cool cyan
    PointLightSource(0f, 3.3f, -27.6f, 0.25f, 0.85f, 0.85f, 0.95f, flickerSpeed = 1.1f, radius = 13f),
    // Signal core glow
    PointLightSource(0f, 2.4f, -37.2f, 0.3f, 0.95f, 0.9f, 1.25f, flickerSpeed = 1.8f, radius = 11f)
  )

  fun buildInteractables(): List<WorldInteractable> = listOf(
    WorldInteractable(
      id = "doc_outpost_log",
      kind = InteractableKind.DOCUMENT,
      title = "Ranger Outpost Log",
      promptText = "Read Outpost Log #04",
      x = -10.4f, y = 1.0f, z = 8.4f,
      payloadId = "doc_outpost_log"
    ),
    WorldInteractable(
      id = "key_main_gate",
      kind = InteractableKind.KEYCARD,
      title = "Facility Gate Keycard",
      promptText = "Take Facility Gate Keycard",
      x = -10.4f, y = 1.0f, z = 9.8f,
      payloadId = "key_main_gate"
    ),
    WorldInteractable(
      id = "batt_outpost",
      kind = InteractableKind.BATTERY,
      title = "Lithium Cell (+75%)",
      promptText = "Take Battery Pack (+75%)",
      x = -7.2f, y = 0.7f, z = 6.9f
    ),
    WorldInteractable(
      id = "door_main_gate",
      kind = InteractableKind.DOOR,
      title = "Facility Main Gate",
      promptText = "Open Facility Main Gate",
      x = 0f, y = 1.4f, z = 4.0f, radius = 1.3f,
      requiredItemId = "key_main_gate",
      linkedDoorId = "door_main_gate"
    ),
    WorldInteractable(
      id = "checkpoint_lobby",
      kind = InteractableKind.CHECKPOINT,
      title = "Lobby Emergency Terminal",
      promptText = "Save Checkpoint (Lobby)",
      x = -4.2f, y = 1.25f, z = 0.6f,
      payloadId = "Facility Lobby"
    ),
    WorldInteractable(
      id = "batt_lobby",
      kind = InteractableKind.BATTERY,
      title = "Lithium Cell (+75%)",
      promptText = "Take Battery Pack (+75%)",
      x = 4.2f, y = 0.7f, z = -2.0f
    ),
    WorldInteractable(
      id = "door_security_locked",
      kind = InteractableKind.DOOR,
      title = "Security Wing Door",
      promptText = "Sealed from Inside — Check Lower Vent",
      x = -6.0f, y = 1.35f, z = -2.0f, radius = 1.2f,
      requiredItemId = "security_override_flag",
      linkedDoorId = "door_security"
    ),
    WorldInteractable(
      id = "security_override",
      kind = InteractableKind.SECURITY_OVERRIDE,
      title = "Security Door Release",
      promptText = "Unlock Security Door from Inside",
      x = -6.8f, y = 1.25f, z = -3.4f,
      linkedDoorId = "door_security"
    ),
    WorldInteractable(
      id = "doc_security_memo",
      kind = InteractableKind.DOCUMENT,
      title = "Security Override Memo",
      promptText = "Read Security Memo",
      x = -11.3f, y = 1.0f, z = -3.2f,
      payloadId = "doc_security_memo"
    ),
    WorldInteractable(
      id = "key_lab_airlock",
      kind = InteractableKind.KEYCARD,
      title = "Lab Airlock Keycard",
      promptText = "Take Lab Airlock Keycard",
      x = -11.3f, y = 1.0f, z = -4.5f,
      payloadId = "key_lab_airlock"
    ),
    WorldInteractable(
      id = "batt_security",
      kind = InteractableKind.BATTERY,
      title = "Lithium Cell (+75%)",
      promptText = "Take Battery Pack (+75%)",
      x = -9.2f, y = 0.7f, z = 2.0f
    ),
    WorldInteractable(
      id = "door_storage_keypad",
      kind = InteractableKind.KEYPAD_DOOR,
      title = "Storage Room Keypad",
      promptText = "Enter Keypad Code (Storage)",
      x = 6.0f, y = 1.35f, z = -2.0f, radius = 1.2f,
      linkedDoorId = "door_storage"
    ),
    WorldInteractable(
      id = "item_fuse_cell",
      kind = InteractableKind.MISSION_OBJECT,
      title = "Auxiliary Fuse Cell",
      promptText = "Take Auxiliary Fuse Cell",
      x = 10.1f, y = 1.35f, z = -5.2f,
      payloadId = "item_fuse_cell"
    ),
    WorldInteractable(
      id = "doc_echo_warning",
      kind = InteractableKind.DOCUMENT,
      title = "Project Echo Brief",
      promptText = "Read Incident Brief",
      x = 11.2f, y = 1.55f, z = 1.3f,
      payloadId = "doc_echo_warning"
    ),
    WorldInteractable(
      id = "batt_storage",
      kind = InteractableKind.BATTERY,
      title = "Lithium Cell (+75%)",
      promptText = "Take Battery Pack (+75%)",
      x = 8.0f, y = 0.7f, z = 1.5f
    ),
    WorldInteractable(
      id = "checkpoint_airlock",
      kind = InteractableKind.CHECKPOINT,
      title = "Airlock Backup Terminal",
      promptText = "Save Checkpoint (Lab Airlock)",
      x = 3.0f, y = 1.25f, z = -16.4f,
      payloadId = "Underground Lab Airlock"
    ),
    WorldInteractable(
      id = "door_lab_airlock",
      kind = InteractableKind.DOOR,
      title = "Underground Lab Airlock",
      promptText = "Open Underground Lab Airlock",
      x = 0f, y = 1.4f, z = -18.0f, radius = 1.3f,
      requiredItemId = "key_lab_airlock",
      secondaryRequiredItemId = "item_fuse_cell",
      linkedDoorId = "door_lab_airlock"
    ),
    WorldInteractable(
      id = "batt_lab",
      kind = InteractableKind.BATTERY,
      title = "Lithium Cell (+75%)",
      promptText = "Take Battery Pack (+75%)",
      x = -9.2f, y = 0.7f, z = -28.0f
    ),
    WorldInteractable(
      id = "doc_signal_truth",
      kind = InteractableKind.DOCUMENT,
      title = "Classified Signal Archive",
      promptText = "Read Classified Archive",
      x = 9.0f, y = 0.85f, z = -26.0f,
      payloadId = "doc_signal_truth"
    ),
    WorldInteractable(
      id = "signal_core_console",
      kind = InteractableKind.SIGNAL_CONSOLE,
      title = "Signal Core Transmitter",
      promptText = "Access Signal Core Console",
      x = 0f, y = 1.5f, z = -37.2f, radius = 1.5f
    )
  )
}
