package com.example

import com.example.data.GameContent
import com.example.engine.GridNavigator
import com.example.engine.Vec3
import com.example.engine.WorldMath
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldMathTest {

  @Test
  fun crouchVentBlocksStandingAndAllowsCrouching() {
    val boxes = GameContent.buildWorldBoxes()
    val doors = emptySet<String>()

    // Inside the low maintenance crawl vent at X = -6.0, Z = 2.0 (ceiling = 1.35m)
    val standingBlocked = WorldMath.collidesPlayer(-6.0f, 0f, 2.0f, 0.34f, 1.75f, boxes, doors)
    val crouchAllowed = !WorldMath.collidesPlayer(-6.0f, 0f, 2.0f, 0.34f, 0.95f, boxes, doors)
    val canStandUp = WorldMath.hasHeadClearanceToStand(-6.0f, 0f, 2.0f, 0.34f, 1.75f, boxes, doors)

    assertTrue("Standing inside 1.35m vent should collide", standingBlocked)
    assertTrue("Crouching inside 1.35m vent should pass freely", crouchAllowed)
    assertFalse("Ceiling clearance check must prevent standing inside vent", canStandUp)
  }

  @Test
  fun raycastDetectsLockedGateAndOpensWhenUnlocked() {
    val boxes = GameContent.buildWorldBoxes()
    val origin = Vec3(0f, 1.4f, 6.0f)
    val dir = Vec3(0f, 0f, -1f)

    val hitLocked = WorldMath.raycastBoxes(origin, dir, 4.0f, boxes, emptySet())
    val hitUnlocked = WorldMath.raycastBoxes(origin, dir, 4.0f, boxes, setOf("door_main_gate"))

    assertNotNull("Locked main gate should block raycast", hitLocked)
    assertTrue("Unlocked main gate should allow ray through", hitUnlocked == null)
  }

  @Test
  fun gridNavigatorFindsPathAroundCorridorWalls() {
    val boxes = GameContent.buildWorldBoxes()
    val navigator = GridNavigator()
    val next = navigator.findNextWaypoint(
      fromX = 0f,
      fromZ = -12f,
      targetX = 0f,
      targetZ = -26f,
      boxes = boxes,
      unlockedDoors = setOf("door_lab_airlock")
    )
    assertTrue("Next waypoint should advance toward lab", next.z <= -12f)
  }
}
