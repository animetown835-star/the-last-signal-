package com.example.engine

import com.example.model.WorldBox
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
  operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
  operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
  operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
  fun lengthSq(): Float = x * x + y * y + z * z
  fun length(): Float = sqrt(lengthSq())
  fun normalized(): Vec3 {
    val len = length()
    return if (len > 1e-5f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 0f)
  }
}

object WorldMath {

  fun collidesPlayer(
    px: Float,
    py: Float,
    pz: Float,
    halfRadius: Float,
    playerHeight: Float,
    boxes: List<WorldBox>,
    unlockedDoors: Set<String>
  ): Boolean {
    val minX = px - halfRadius
    val maxX = px + halfRadius
    val minY = py + 0.05f
    val maxY = py + playerHeight
    val minZ = pz - halfRadius
    val maxZ = pz + halfRadius

    for (i in boxes.indices) {
      val b = boxes[i]
      if (!b.collidable) continue
      if (b.doorId != null && unlockedDoors.contains(b.doorId)) continue
      if (
        maxX > b.minX && minX < b.maxX &&
        maxY > b.minY && minY < b.maxY &&
        maxZ > b.minZ && minZ < b.maxZ
      ) {
        return true
      }
    }
    return false
  }

  /**
   * Ceiling clearance check when transitioning from crouch to stand.
   */
  fun hasHeadClearanceToStand(
    px: Float,
    py: Float,
    pz: Float,
    halfRadius: Float,
    standingHeight: Float,
    boxes: List<WorldBox>,
    unlockedDoors: Set<String>
  ): Boolean {
    return !collidesPlayer(px, py, pz, halfRadius, standingHeight, boxes, unlockedDoors)
  }

  /**
   * Ray-AABB intersection returning hit distance in [0, maxDist], or null if missed.
   */
  fun raycastBoxes(
    origin: Vec3,
    dir: Vec3,
    maxDist: Float,
    boxes: List<WorldBox>,
    unlockedDoors: Set<String>
  ): Float? {
    var closest = maxDist
    var hitAny = false
    for (i in boxes.indices) {
      val b = boxes[i]
      if (!b.collidable) continue
      if (b.doorId != null && unlockedDoors.contains(b.doorId)) continue
      val t = intersectRayBox(origin, dir, b, closest)
      if (t != null && t < closest) {
        closest = t
        hitAny = true
      }
    }
    return if (hitAny) closest else null
  }

  fun intersectRayBox(origin: Vec3, dir: Vec3, b: WorldBox, maxDist: Float): Float? {
    var tMin = 0f
    var tMax = maxDist

    // X slab
    if (abs(dir.x) < 1e-6f) {
      if (origin.x < b.minX || origin.x > b.maxX) return null
    } else {
      val invD = 1f / dir.x
      var t1 = (b.minX - origin.x) * invD
      var t2 = (b.maxX - origin.x) * invD
      if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
      tMin = max(tMin, t1)
      tMax = min(tMax, t2)
      if (tMin > tMax) return null
    }

    // Y slab
    if (abs(dir.y) < 1e-6f) {
      if (origin.y < b.minY || origin.y > b.maxY) return null
    } else {
      val invD = 1f / dir.y
      var t1 = (b.minY - origin.y) * invD
      var t2 = (b.maxY - origin.y) * invD
      if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
      tMin = max(tMin, t1)
      tMax = min(tMax, t2)
      if (tMin > tMax) return null
    }

    // Z slab
    if (abs(dir.z) < 1e-6f) {
      if (origin.z < b.minZ || origin.z > b.maxZ) return null
    } else {
      val invD = 1f / dir.z
      var t1 = (b.minZ - origin.z) * invD
      var t2 = (b.maxZ - origin.z) * invD
      if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
      tMin = max(tMin, t1)
      tMax = min(tMax, t2)
      if (tMin > tMax) return null
    }

    return tMin
  }

  /**
   * Ray-sphere intersection for interactable pickups/consoles.
   */
  fun intersectRaySphere(
    origin: Vec3,
    dir: Vec3,
    cx: Float,
    cy: Float,
    cz: Float,
    radius: Float,
    maxDist: Float
  ): Float? {
    val ocX = origin.x - cx
    val ocY = origin.y - cy
    val ocZ = origin.z - cz
    val b = ocX * dir.x + ocY * dir.y + ocZ * dir.z
    val c = ocX * ocX + ocY * ocY + ocZ * ocZ - radius * radius
    val disc = b * b - c
    if (disc < 0f) return null
    val sqrtD = sqrt(disc)
    val t = -b - sqrtD
    if (t in 0f..maxDist) return t
    val t2 = -b + sqrtD
    return if (t2 in 0f..maxDist) t2 else null
  }

  /**
   * Checks whether line of sight between two 3D points is unobstructed by facility walls.
   */
  fun hasLineOfSight(
    from: Vec3,
    to: Vec3,
    boxes: List<WorldBox>,
    unlockedDoors: Set<String>
  ): Boolean {
    val diff = to - from
    val dist = diff.length()
    if (dist < 0.1f) return true
    val dir = diff * (1f / dist)
    val hit = raycastBoxes(from, dir, dist - 0.1f, boxes, unlockedDoors)
    return hit == null
  }
}

/**
 * Lightweight 2D grid navigation agent equivalent to NavigationAgent3D for corridor/room AI.
 */
class GridNavigator(
  private val minX: Int = -16,
  private val maxX: Int = 16,
  private val minZ: Int = -42,
  private val maxZ: Int = 22,
  private val cellSize: Float = 2.0f
) {
  private val cols = ((maxX - minX) / cellSize).toInt() + 1
  private val rows = ((maxZ - minZ) / cellSize).toInt() + 1

  private fun toCell(wx: Float, wz: Float): Pair<Int, Int> {
    val cx = ((wx - minX) / cellSize).toInt().coerceIn(0, cols - 1)
    val cz = ((wz - minZ) / cellSize).toInt().coerceIn(0, rows - 1)
    return cx to cz
  }

  private fun toWorld(cx: Int, cz: Int): Vec3 {
    return Vec3(minX + (cx + 0.5f) * cellSize, 0f, minZ + (cz + 0.5f) * cellSize)
  }

  private fun isBlocked(
    cx: Int,
    cz: Int,
    boxes: List<WorldBox>,
    unlockedDoors: Set<String>
  ): Boolean {
    val w = toWorld(cx, cz)
    return WorldMath.collidesPlayer(
      px = w.x,
      py = 0f,
      pz = w.z,
      halfRadius = 0.42f,
      playerHeight = 1.6f,
      boxes = boxes,
      unlockedDoors = unlockedDoors
    )
  }

  fun findNextWaypoint(
    fromX: Float,
    fromZ: Float,
    targetX: Float,
    targetZ: Float,
    boxes: List<WorldBox>,
    unlockedDoors: Set<String>
  ): Vec3 {
    val (sx, sz) = toCell(fromX, fromZ)
    val (tx, tz) = toCell(targetX, targetZ)
    if (sx == tx && sz == tz) return Vec3(targetX, 0f, targetZ)

    val total = cols * rows
    val visited = BooleanArray(total)
    val parent = IntArray(total) { -1 }
    val queue = ArrayDeque<Int>()

    val startIdx = sz * cols + sx
    val targetIdx = tz * cols + tx
    visited[startIdx] = true
    queue.add(startIdx)

    val dirs = arrayOf(
      1 to 0, -1 to 0, 0 to 1, 0 to -1,
      1 to 1, -1 to 1, 1 to -1, -1 to -1
    )

    var found = false
    while (queue.isNotEmpty()) {
      val curr = queue.removeFirst()
      if (curr == targetIdx) {
        found = true
        break
      }
      val cx = curr % cols
      val cz = curr / cols
      for ((dx, dz) in dirs) {
        val nx = cx + dx
        val nz = cz + dz
        if (nx !in 0 until cols || nz !in 0 until rows) continue
        val nIdx = nz * cols + nx
        if (visited[nIdx]) continue
        if (nIdx != targetIdx && isBlocked(nx, nz, boxes, unlockedDoors)) continue
        // Avoid corner cutting on diagonals
        if (dx != 0 && dz != 0) {
          if (isBlocked(cx + dx, cz, boxes, unlockedDoors) || isBlocked(cx, cz + dz, boxes, unlockedDoors)) {
            continue
          }
        }
        visited[nIdx] = true
        parent[nIdx] = curr
        queue.add(nIdx)
      }
    }

    if (!found) {
      return Vec3(targetX, 0f, targetZ)
    }

    var step = targetIdx
    var prev = parent[step]
    while (prev != -1 && prev != startIdx) {
      step = prev
      prev = parent[step]
    }
    val wx = step % cols
    val wz = step / cols
    return toWorld(wx, wz)
  }
}
