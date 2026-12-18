package com.example.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.GameContent
import com.example.model.EnemyAiState
import com.example.model.InteractableKind
import com.example.model.MaterialKind
import com.example.model.PointLightSource
import com.example.model.WorldBox
import com.example.model.WorldInteractable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class HorrorRenderer(
  private val controller: GameController
) : GLSurfaceView.Renderer {

  private var programId = 0
  private var particleProgramId = 0
  private val textures = mutableMapOf<MaterialKind, Int>()

  private val staticBuffers = mutableMapOf<MaterialKind, Pair<FloatBuffer, Int>>()
  private val worldBoxes: List<WorldBox> = GameContent.buildWorldBoxes()
  private val pointLights: List<PointLightSource> = GameContent.buildLights()

  private var unitCubeBuffer: FloatBuffer = createFloatBuffer(FloatArray(36 * 8))
  private var particleBuffer: FloatBuffer = createFloatBuffer(FloatArray(150 * 3))
  private val particleSeeds = FloatArray(150 * 3)

  private val viewMatrix = FloatArray(16)
  private val projMatrix = FloatArray(16)
  private val vpMatrix = FloatArray(16)
  private val modelMatrix = FloatArray(16)
  private val mvpMatrix = FloatArray(16)

  private var viewportWidth = 1280
  private var viewportHeight = 720
  private var lastFrameNano = System.nanoTime()

  // Uniform handles
  private var uMvp = 0
  private var uModel = 0
  private var uTex = 0
  private var uEmissive = 0
  private var uCamPos = 0
  private var uFlashPos = 0
  private var uFlashDir = 0
  private var uFlashPower = 0
  private var uFogDensity = 0
  private var uLightCount = 0
  private var uLightPos = 0
  private var uLightColor = 0
  private var uTintColor = 0

  private var puVp = 0
  private var puTime = 0
  private var puCamPos = 0

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    GLES30.glClearColor(0.020f, 0.031f, 0.047f, 1.0f)
    GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    GLES30.glEnable(GLES30.GL_CULL_FACE)
    GLES30.glCullFace(GLES30.GL_BACK)

    programId = buildShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER)
    particleProgramId = buildShaderProgram(PARTICLE_VERTEX_SHADER, PARTICLE_FRAGMENT_SHADER)
    cacheUniforms()

    textures.clear()
    textures.putAll(ProceduralTextures.createMaterialTextures())

    buildStaticGeometryBatches()
    buildUnitCubeGeometry()
    initParticles()
    lastFrameNano = System.nanoTime()
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    viewportWidth = width.coerceAtLeast(1)
    viewportHeight = height.coerceAtLeast(1)
    GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
    Matrix.perspectiveM(projMatrix, 0, 68f, aspect, 0.1f, 95f)
  }

  override fun onDrawFrame(gl: GL10?) {
    val now = System.nanoTime()
    val rawDt = (now - lastFrameNano) / 1_000_000_000f
    lastFrameNano = now
    val dt = rawDt.coerceIn(0.001f, 0.05f)

    controller.stepFrame(dt)
    val snap = controller.renderSnapshot()

    GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

    // Camera matrix
    val eyeX = snap.camX
    val eyeY = snap.camY
    val eyeZ = snap.camZ
    val lookDirX = snap.lookX
    val lookDirY = snap.lookY
    val lookDirZ = snap.lookZ

    Matrix.setLookAtM(
      viewMatrix, 0,
      eyeX, eyeY, eyeZ,
      eyeX + lookDirX, eyeY + lookDirY, eyeZ + lookDirZ,
      0f, 1f, 0f
    )
    Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

    GLES30.glUseProgram(programId)
    GLES30.glUniform3f(uCamPos, eyeX, eyeY, eyeZ)
    GLES30.glUniform3f(uFlashPos, eyeX, eyeY - 0.08f, eyeZ)
    GLES30.glUniform3f(uFlashDir, lookDirX, lookDirY, lookDirZ)
    GLES30.glUniform1f(uFlashPower, snap.flashlightIntensity)
    GLES30.glUniform1f(uFogDensity, if (snap.camZ < 4f) 0.042f else 0.032f)

    // Update dynamic point lights with subtle flicker
    val lightPosArr = FloatArray(pointLights.size * 4)
    val lightColArr = FloatArray(pointLights.size * 4)
    for (i in pointLights.indices) {
      val l = pointLights[i]
      val flicker = if (l.flickerSpeed > 0f) {
        0.65f + 0.35f * sin(snap.worldTime * l.flickerSpeed + i * 2.1f) *
          cos(snap.worldTime * l.flickerSpeed * 1.7f)
      } else 1.0f
      lightPosArr[i * 4] = l.x
      lightPosArr[i * 4 + 1] = l.y
      lightPosArr[i * 4 + 2] = l.z
      lightPosArr[i * 4 + 3] = l.radius
      lightColArr[i * 4] = l.r * l.intensity * flicker
      lightColArr[i * 4 + 1] = l.g * l.intensity * flicker
      lightColArr[i * 4 + 2] = l.b * l.intensity * flicker
      lightColArr[i * 4 + 3] = 1f
    }
    GLES30.glUniform1i(uLightCount, pointLights.size)
    GLES30.glUniform4fv(uLightPos, pointLights.size, lightPosArr, 0)
    GLES30.glUniform4fv(uLightColor, pointLights.size, lightColArr, 0)

    // Draw static geometry batches
    Matrix.setIdentityM(modelMatrix, 0)
    GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    GLES30.glUniformMatrix4fv(uMvp, 1, false, vpMatrix, 0)
    GLES30.glUniform3f(uTintColor, 1f, 1f, 1f)

    for ((mat, pair) in staticBuffers) {
      val isEmissive = mat == MaterialKind.EMISSIVE_RED ||
        mat == MaterialKind.EMISSIVE_CYAN ||
        mat == MaterialKind.EMISSIVE_AMBER
      GLES30.glUniform1f(uEmissive, if (isEmissive) 1.0f else 0.0f)
      bindTexture(textures[mat] ?: 0)
      drawVertexBuffer(pair.first, pair.second)
    }

    // Draw locked doors
    for (box in worldBoxes) {
      val doorId = box.doorId ?: continue
      if (snap.unlockedDoors.contains(doorId)) continue
      drawScaledBox(
        box.minX, box.minY, box.minZ,
        box.maxX, box.maxY, box.maxZ,
        MaterialKind.RUST_METAL,
        tintR = 0.9f, tintG = 0.72f, tintB = 0.65f,
        emissive = 0.05f
      )
    }

    // Draw uncollected interactable props (spinning glowing pickups)
    for (item in snap.interactables) {
      if (item.collected) continue
      when (item.kind) {
        InteractableKind.BATTERY -> drawPickupBox(item, 0.16f, 0.24f, 0.16f, MaterialKind.EMISSIVE_CYAN, 0.45f, 1f, 0.55f, snap.worldTime)
        InteractableKind.KEYCARD -> drawPickupBox(item, 0.22f, 0.04f, 0.14f, MaterialKind.EMISSIVE_AMBER, 1f, 0.8f, 0.2f, snap.worldTime)
        InteractableKind.DOCUMENT -> drawPickupBox(item, 0.26f, 0.04f, 0.34f, MaterialKind.CONCRETE_WALL, 1f, 0.96f, 0.85f, 0f, emissive = 0.25f)
        InteractableKind.MISSION_OBJECT -> drawPickupBox(item, 0.22f, 0.32f, 0.22f, MaterialKind.EMISSIVE_CYAN, 0.3f, 0.95f, 1f, snap.worldTime)
        InteractableKind.KEYPAD_DOOR -> drawStaticIndicator(item.x - 0.38f, item.y + 0.05f, item.z + 1.05f, 0.16f, 0.24f, 0.12f, 0.95f, 0.25f, 0.25f)
        else -> Unit
      }
    }

    // Draw The Stalker (Enemy AI 3D creature) when inside/near facility
    drawStalkerEntity(
      ex = snap.enemyX,
      ez = snap.enemyZ,
      yaw = snap.enemyYaw,
      state = snap.enemyState,
      time = snap.worldTime
    )

    // Draw floating atmospheric mist / dust particles
    drawParticles(snap.worldTime, eyeX, eyeY, eyeZ, snap.particleCount)
  }

  private fun drawPickupBox(
    item: WorldInteractable,
    sx: Float,
    sy: Float,
    sz: Float,
    mat: MaterialKind,
    r: Float,
    g: Float,
    b: Float,
    spinTime: Float,
    emissive: Float = 0.75f
  ) {
    val bob = if (spinTime > 0f) sin(spinTime * 2.5f) * 0.05f else 0f
    Matrix.setIdentityM(modelMatrix, 0)
    Matrix.translateM(modelMatrix, 0, item.x, item.y + bob, item.z)
    if (spinTime > 0f) {
      Matrix.rotateM(modelMatrix, 0, (spinTime * 55f) % 360f, 0f, 1f, 0f)
    }
    Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

    GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    GLES30.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
    GLES30.glUniform1f(uEmissive, emissive)
    GLES30.glUniform3f(uTintColor, r, g, b)
    bindTexture(textures[mat] ?: 0)
    drawVertexBuffer(unitCubeBuffer, 36)
  }

  private fun drawStaticIndicator(
    x: Float, y: Float, z: Float,
    sx: Float, sy: Float, sz: Float,
    r: Float, g: Float, b: Float
  ) {
    Matrix.setIdentityM(modelMatrix, 0)
    Matrix.translateM(modelMatrix, 0, x, y, z)
    Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
    GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    GLES30.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
    GLES30.glUniform1f(uEmissive, 0.9f)
    GLES30.glUniform3f(uTintColor, r, g, b)
    bindTexture(textures[MaterialKind.EMISSIVE_RED] ?: 0)
    drawVertexBuffer(unitCubeBuffer, 36)
  }

  private fun drawStalkerEntity(
    ex: Float,
    ez: Float,
    yaw: Float,
    state: EnemyAiState,
    time: Float
  ) {
    val sway = sin(time * if (state == EnemyAiState.CHASE) 9f else 3.2f) * 0.12f
    val hover = sin(time * 2.4f) * 0.06f
    val deg = Math.toDegrees(yaw.toDouble()).toFloat()

    // Torso
    drawEntityPart(ex, 1.35f + hover, ez, deg, 0.52f, 1.05f, 0.34f, MaterialKind.PINE_BARK, 0.15f, 0.17f, 0.2f, 0.0f)
    // Head
    drawEntityPart(ex, 2.15f + hover, ez, deg, 0.34f, 0.38f, 0.34f, MaterialKind.PINE_BARK, 0.18f, 0.2f, 0.24f, 0.0f)
    // Left & Right Legs
    val legOff = 0.16f
    val cosY = cos(yaw)
    val sinY = sin(yaw)
    drawEntityPart(ex - cosY * legOff, 0.52f, ez + sinY * legOff, deg, 0.18f, 1.0f, 0.2f, MaterialKind.PINE_BARK, 0.12f, 0.12f, 0.15f, 0f)
    drawEntityPart(ex + cosY * legOff, 0.52f, ez - sinY * legOff, deg, 0.18f, 1.0f, 0.2f, MaterialKind.PINE_BARK, 0.12f, 0.12f, 0.15f, 0f)
    // Long Arms
    drawEntityPart(ex - cosY * 0.38f, 1.25f + sway, ez + sinY * 0.38f, deg, 0.14f, 0.95f, 0.16f, MaterialKind.PINE_BARK, 0.12f, 0.14f, 0.16f, 0f)
    drawEntityPart(ex + cosY * 0.38f, 1.25f - sway, ez - sinY * 0.38f, deg, 0.14f, 0.95f, 0.16f, MaterialKind.PINE_BARK, 0.12f, 0.14f, 0.16f, 0f)

    // Glowing Eyes (bright crimson during chase, eerie pale amber during patrol)
    val eyeR = if (state == EnemyAiState.CHASE || state == EnemyAiState.DETECTION) 1.0f else 0.75f
    val eyeG = if (state == EnemyAiState.CHASE) 0.15f else 0.65f
    val eyeB = if (state == EnemyAiState.CHASE) 0.15f else 0.55f
    val forwardX = sin(yaw) * 0.18f
    val forwardZ = cos(yaw) * 0.18f
    drawEntityPart(ex + forwardX - cosY * 0.08f, 2.18f + hover, ez + forwardZ + sinY * 0.08f, deg, 0.06f, 0.05f, 0.05f, MaterialKind.EMISSIVE_RED, eyeR, eyeG, eyeB, 1.0f)
    drawEntityPart(ex + forwardX + cosY * 0.08f, 2.18f + hover, ez + forwardZ - sinY * 0.08f, deg, 0.06f, 0.05f, 0.05f, MaterialKind.EMISSIVE_RED, eyeR, eyeG, eyeB, 1.0f)
  }

  private fun drawEntityPart(
    x: Float, y: Float, z: Float,
    yawDeg: Float,
    sx: Float, sy: Float, sz: Float,
    mat: MaterialKind,
    r: Float, g: Float, b: Float,
    emissive: Float
  ) {
    Matrix.setIdentityM(modelMatrix, 0)
    Matrix.translateM(modelMatrix, 0, x, y, z)
    Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
    Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

    GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    GLES30.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
    GLES30.glUniform1f(uEmissive, emissive)
    GLES30.glUniform3f(uTintColor, r, g, b)
    bindTexture(textures[mat] ?: 0)
    drawVertexBuffer(unitCubeBuffer, 36)
  }

  private fun drawScaledBox(
    minX: Float, minY: Float, minZ: Float,
    maxX: Float, maxY: Float, maxZ: Float,
    mat: MaterialKind,
    tintR: Float, tintG: Float, tintB: Float,
    emissive: Float
  ) {
    val cx = (minX + maxX) * 0.5f
    val cy = (minY + maxY) * 0.5f
    val cz = (minZ + maxZ) * 0.5f
    val sx = maxX - minX
    val sy = maxY - minY
    val sz = maxZ - minZ
    Matrix.setIdentityM(modelMatrix, 0)
    Matrix.translateM(modelMatrix, 0, cx, cy, cz)
    Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

    GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
    GLES30.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
    GLES30.glUniform1f(uEmissive, emissive)
    GLES30.glUniform3f(uTintColor, tintR, tintG, tintB)
    bindTexture(textures[mat] ?: 0)
    drawVertexBuffer(unitCubeBuffer, 36)
  }

  private fun drawParticles(time: Float, camX: Float, camY: Float, camZ: Float, count: Int) {
    if (count <= 0) return
    val clamped = count.coerceAtMost(150)
    GLES30.glEnable(GLES30.GL_BLEND)
    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    GLES30.glUseProgram(particleProgramId)
    GLES30.glUniformMatrix4fv(puVp, 1, false, vpMatrix, 0)
    GLES30.glUniform1f(puTime, time)
    GLES30.glUniform3f(puCamPos, camX, camY, camZ)

    particleBuffer.position(0)
    GLES30.glEnableVertexAttribArray(0)
    GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, particleBuffer)
    GLES30.glDrawArrays(GLES30.GL_POINTS, 0, clamped)
    GLES30.glDisableVertexAttribArray(0)
    GLES30.glDisable(GLES30.GL_BLEND)
  }

  private fun bindTexture(texId: Int) {
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
    GLES30.glUniform1i(uTex, 0)
  }

  private fun drawVertexBuffer(buffer: FloatBuffer, vertexCount: Int) {
    val stride = 8 * 4
    buffer.position(0)
    GLES30.glEnableVertexAttribArray(0)
    GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, buffer)

    buffer.position(3)
    GLES30.glEnableVertexAttribArray(1)
    GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, buffer)

    buffer.position(6)
    GLES30.glEnableVertexAttribArray(2)
    GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, buffer)

    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    GLES30.glDisableVertexAttribArray(0)
    GLES30.glDisableVertexAttribArray(1)
    GLES30.glDisableVertexAttribArray(2)
  }

  private fun buildStaticGeometryBatches() {
    staticBuffers.clear()
    val grouped = worldBoxes.filter { it.doorId == null }.groupBy { it.material }
    for ((mat, list) in grouped) {
      val floats = ArrayList<Float>(list.size * 36 * 8)
      for (b in list) {
        appendBoxVertices(floats, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, b.textureScale)
      }
      val fb = createFloatBuffer(floats.toFloatArray())
      staticBuffers[mat] = fb to (floats.size / 8)
    }
  }

  private fun buildUnitCubeGeometry() {
    val floats = ArrayList<Float>(36 * 8)
    appendBoxVertices(floats, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 1.0f)
    unitCubeBuffer = createFloatBuffer(floats.toFloatArray())
  }

  private fun initParticles() {
    val rng = Random(4242)
    for (i in 0 until 150) {
      particleSeeds[i * 3] = rng.nextFloat() * 32f - 16f
      particleSeeds[i * 3 + 1] = rng.nextFloat() * 3.4f + 0.2f
      particleSeeds[i * 3 + 2] = rng.nextFloat() * 62f - 40f
    }
    particleBuffer = createFloatBuffer(particleSeeds)
  }

  private fun appendBoxVertices(
    out: MutableList<Float>,
    x0: Float, y0: Float, z0: Float,
    x1: Float, y1: Float, z1: Float,
    scale: Float
  ) {
    val dx = (x1 - x0) * 0.4f * scale
    val dy = (y1 - y0) * 0.4f * scale
    val dz = (z1 - z0) * 0.4f * scale

    // +Z front
    addQuad(out, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, dx, dy)
    // -Z back
    addQuad(out, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, dx, dy)
    // -X left
    addQuad(out, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, dz, dy)
    // +X right
    addQuad(out, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, dz, dy)
    // +Y top
    addQuad(out, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, dx, dz)
    // -Y bottom
    addQuad(out, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, dx, dz)
  }

  private fun addQuad(
    out: MutableList<Float>,
    ax: Float, ay: Float, az: Float,
    bx: Float, by: Float, bz: Float,
    cx: Float, cy: Float, cz: Float,
    dx: Float, dy: Float, dz: Float,
    nx: Float, ny: Float, nz: Float,
    uMax: Float, vMax: Float
  ) {
    // Triangle 1: A, B, C
    pushV(out, ax, ay, az, nx, ny, nz, 0f, 0f)
    pushV(out, bx, by, bz, nx, ny, nz, uMax, 0f)
    pushV(out, cx, cy, cz, nx, ny, nz, uMax, vMax)
    // Triangle 2: A, C, D
    pushV(out, ax, ay, az, nx, ny, nz, 0f, 0f)
    pushV(out, cx, cy, cz, nx, ny, nz, uMax, vMax)
    pushV(out, dx, dy, dz, nx, ny, nz, 0f, vMax)
  }

  private fun pushV(
    out: MutableList<Float>,
    x: Float, y: Float, z: Float,
    nx: Float, ny: Float, nz: Float,
    u: Float, v: Float
  ) {
    out.add(x); out.add(y); out.add(z)
    out.add(nx); out.add(ny); out.add(nz)
    out.add(u); out.add(v)
  }

  private fun createFloatBuffer(data: FloatArray): FloatBuffer {
    return ByteBuffer.allocateDirect(data.size * 4)
      .order(ByteOrder.nativeOrder())
      .asFloatBuffer()
      .apply {
        put(data)
        position(0)
      }
  }

  private fun cacheUniforms() {
    uMvp = GLES30.glGetUniformLocation(programId, "uMvp")
    uModel = GLES30.glGetUniformLocation(programId, "uModel")
    uTex = GLES30.glGetUniformLocation(programId, "uTex")
    uEmissive = GLES30.glGetUniformLocation(programId, "uEmissive")
    uCamPos = GLES30.glGetUniformLocation(programId, "uCamPos")
    uFlashPos = GLES30.glGetUniformLocation(programId, "uFlashPos")
    uFlashDir = GLES30.glGetUniformLocation(programId, "uFlashDir")
    uFlashPower = GLES30.glGetUniformLocation(programId, "uFlashPower")
    uFogDensity = GLES30.glGetUniformLocation(programId, "uFogDensity")
    uLightCount = GLES30.glGetUniformLocation(programId, "uLightCount")
    uLightPos = GLES30.glGetUniformLocation(programId, "uLightPos")
    uLightColor = GLES30.glGetUniformLocation(programId, "uLightColor")
    uTintColor = GLES30.glGetUniformLocation(programId, "uTintColor")

    puVp = GLES30.glGetUniformLocation(particleProgramId, "uVp")
    puTime = GLES30.glGetUniformLocation(particleProgramId, "uTime")
    puCamPos = GLES30.glGetUniformLocation(particleProgramId, "uCamPos")
  }

  private fun buildShaderProgram(vertSrc: String, fragSrc: String): Int {
    val v = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
    val f = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
    val prog = GLES30.glCreateProgram()
    GLES30.glAttachShader(prog, v)
    GLES30.glAttachShader(prog, f)
    GLES30.glLinkProgram(prog)
    GLES30.glDeleteShader(v)
    GLES30.glDeleteShader(f)
    return prog
  }

  private fun compileShader(type: Int, src: String): Int {
    val s = GLES30.glCreateShader(type)
    GLES30.glShaderSource(s, src)
    GLES30.glCompileShader(s)
    return s
  }

  companion object {
    private const val VERTEX_SHADER = """#version 300 es
      layout(location = 0) in vec3 aPos;
      layout(location = 1) in vec3 aNorm;
      layout(location = 2) in vec2 aUv;

      uniform mat4 uMvp;
      uniform mat4 uModel;

      out vec3 vWorldPos;
      out vec3 vWorldNorm;
      out vec2 vUv;

      void main() {
        vec4 worldPos = uModel * vec4(aPos, 1.0);
        vWorldPos = worldPos.xyz;
        vWorldNorm = normalize(mat3(uModel) * aNorm);
        vUv = aUv;
        gl_Position = uMvp * vec4(aPos, 1.0);
      }
    """

    private const val FRAGMENT_SHADER = """#version 300 es
      precision mediump float;

      in vec3 vWorldPos;
      in vec3 vWorldNorm;
      in vec2 vUv;

      uniform sampler2D uTex;
      uniform float uEmissive;
      uniform vec3 uCamPos;
      uniform vec3 uFlashPos;
      uniform vec3 uFlashDir;
      uniform float uFlashPower;
      uniform float uFogDensity;
      uniform int uLightCount;
      uniform vec4 uLightPos[8];
      uniform vec4 uLightColor[8];
      uniform vec3 uTintColor;

      out vec4 fragColor;

      void main() {
        vec4 texSample = texture(uTex, vUv);
        vec3 albedo = texSample.rgb * uTintColor;
        vec3 N = normalize(vWorldNorm);
        vec3 V = normalize(uCamPos - vWorldPos);

        // Cold moonlight / facility ambient base
        vec3 lighting = vec3(0.045, 0.062, 0.082);

        // Flashlight dynamic dual-cone spotlight (wide spill + bright long-range core)
        float beamFogLift = 0.0;
        if (uFlashPower > 0.01) {
          vec3 toFrag = vWorldPos - uFlashPos;
          float dist = length(toFrag);
          vec3 Ldir = toFrag / max(dist, 0.001);
          float spotCos = dot(Ldir, normalize(uFlashDir));
          float outerCone = smoothstep(0.72, 0.90, spotCos);
          float innerCore = smoothstep(0.91, 0.985, spotCos);
          float spot = outerCone * 0.72 + innerCore * 0.95;
          float atten = 1.0 / (1.0 + 0.035 * dist + 0.0075 * dist * dist);
          float ndotl = max(dot(N, -Ldir), 0.20);
          vec3 H = normalize(-Ldir + V);
          float spec = pow(max(dot(N, H), 0.0), 20.0) * 0.35;
          vec3 flashCol = vec3(0.96, 0.99, 1.0);
          lighting += flashCol * (spot * atten * ndotl * 3.85 * uFlashPower);
          lighting += flashCol * (spot * atten * spec * uFlashPower);
          beamFogLift = clamp(spot * atten * uFlashPower * 0.55, 0.0, 0.45);
        }

        // Dynamic facility & beacon point lights
        for (int i = 0; i < 8; i++) {
          if (i >= uLightCount) break;
          vec3 lPos = uLightPos[i].xyz;
          float lRad = uLightPos[i].w;
          vec3 toLight = lPos - vWorldPos;
          float dist = length(toLight);
          if (dist < lRad) {
            vec3 L = toLight / max(dist, 0.001);
            float falloff = clamp(1.0 - dist / lRad, 0.0, 1.0);
            falloff = falloff * falloff;
            float diff = max(dot(N, L), 0.12);
            lighting += uLightColor[i].rgb * (diff * falloff * 1.45);
          }
        }

        vec3 litColor = albedo * lighting + albedo * (uEmissive * 1.35);

        // Atmospheric exponential squared fog (flashlight beam cuts slightly through mist)
        float camDist = length(uCamPos - vWorldPos);
        float fogFactor = exp(-uFogDensity * uFogDensity * camDist * camDist);
        fogFactor = clamp(fogFactor + beamFogLift, 0.0, 1.0);
        vec3 fogColor = vec3(0.020, 0.032, 0.048);
        vec3 finalRgb = mix(fogColor, litColor, fogFactor);

        fragColor = vec4(finalRgb, 1.0);
      }
    """

    private const val PARTICLE_VERTEX_SHADER = """#version 300 es
      layout(location = 0) in vec3 aSeedPos;
      uniform mat4 uVp;
      uniform float uTime;
      uniform vec3 uCamPos;
      out float vAlpha;

      void main() {
        vec3 p = aSeedPos;
        p.x += sin(uTime * 0.45 + aSeedPos.z) * 0.6;
        p.y = mod(p.y + uTime * 0.12, 3.5);
        gl_Position = uVp * vec4(p, 1.0);
        float d = length(uCamPos - p);
        gl_PointSize = clamp(24.0 / max(d, 0.8), 2.0, 8.0);
        vAlpha = clamp(1.0 - d / 18.0, 0.0, 0.42);
      }
    """

    private const val PARTICLE_FRAGMENT_SHADER = """#version 300 es
      precision mediump float;
      in float vAlpha;
      out vec4 fragColor;
      void main() {
        vec2 c = gl_PointCoord - vec2(0.5);
        float r = dot(c, c);
        if (r > 0.25) discard;
        fragColor = vec4(0.68, 0.82, 0.88, vAlpha * (1.0 - r * 4.0));
      }
    """
  }
}
