package com.example.game.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.example.game.data.GameCatalog
import com.example.game.model.*
import com.example.game.physics.PhysicsEngine
import com.example.game.physics.RagdollCharacter
import com.example.game.physics.RagdollState
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class GameRenderer(
    private val physics: PhysicsEngine,
    private val onHudFrame: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var isLobbyMode = true
    @Volatile var lobbyYawOffsetDeg = 0f
    @Volatile var lobbyCustom = PlayerCustomization()
    @Volatile var lobbyPlayerName = "MomoHero"
    @Volatile var graphicsQuality = GraphicsQuality.HIGH
    @Volatile var cameraYawDeg = 0f
    @Volatile var cameraPitchDeg = 22f
    @Volatile var onSendNetState: ((x: Float, y: Float, z: Float, yaw: Float, vx: Float, vy: Float, vz: Float, anim: Int) -> Unit)? = null

    private var program = 0
    private var aPos = 0
    private var aNorm = 0
    private var aUv = 0
    private var uMvp = 0
    private var uModel = 0
    private var uColor = 0
    private var uTex = 0
    private var uUvOffset = 0
    private var uUvScale = 0
    private var uFogColor = 0
    private var uUseLighting = 0
    private var uAlpha = 0
    @Volatile private var isGlReady = false
    @Volatile private var pendingCameraReset = false
    private var firstFrameDrawn = false

    private val textures = TextureAtlas()
    private lateinit var boxMesh: GlMesh
    private lateinit var sphereMesh: GlMesh
    private lateinit var capsuleMesh: GlMesh
    private lateinit var cylMesh: GlMesh
    private lateinit var coneMesh: GlMesh
    private lateinit var torusMesh: GlMesh
    private lateinit var hexMesh: GlMesh
    private lateinit var archMesh: GlMesh
    private lateinit var flatQuad: GlMesh
    private lateinit var faceQuad: GlMesh

    // Reusable matrices (zero GC pressure!)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)
    private val childLocalMatrix = FloatArray(16)
    private val rgb = FloatArray(3)
    private val fogRgb = FloatArray(3)
    private val projXY = FloatArray(2)

    // Smooth camera state
    private var camX = 0f
    private var camY = 8f
    private var camZ = -14f
    private var lookX = 0f
    private var lookY = 2f
    private var lookZ = 4f
    private var lastFrameNs = System.nanoTime()
    private var accumulator = 0f
    private var lobbyTime = 0f
    private var netSyncAccum = 0f
    private var hudAccum = 0f
    private var fpsFrames = 0
    private var fpsTimer = 0f
    private var currentFps = 60

    private val lobbyCharacter = RagdollCharacter(
        index = 0, name = "Hero", isLocalPlayer = true,
        archetype = GameCatalog.characters.first(),
        customization = PlayerCustomization()
    )

    // Scenery props generated once
    private val cloudPositions = FloatArray(16 * 4) // x, y, z, scale
    private val balloonPositions = FloatArray(8 * 4)
    private val mountainPositions = FloatArray(12 * 4)

    init {
        for (i in 0 until 16) {
            cloudPositions[i * 4 + 0] = ((i % 4) - 1.5f) * 38f + (i * 5.7f % 11f)
            cloudPositions[i * 4 + 1] = 22f + (i % 5) * 4.5f
            cloudPositions[i * 4 + 2] = -20f + i * 16f
            cloudPositions[i * 4 + 3] = 2.6f + (i % 3) * 1.1f
        }
        for (i in 0 until 8) {
            balloonPositions[i * 4 + 0] = (if (i % 2 == 0) -1f else 1f) * (24f + (i % 3) * 14f)
            balloonPositions[i * 4 + 1] = 10f + (i % 4) * 5.5f
            balloonPositions[i * 4 + 2] = 12f + i * 24f
            balloonPositions[i * 4 + 3] = 0.9f + (i % 3) * 0.25f
        }
        for (i in 0 until 12) {
            val side = if (i % 2 == 0) -1f else 1f
            mountainPositions[i * 4 + 0] = side * (46f + (i % 3) * 16f)
            mountainPositions[i * 4 + 1] = 14f + (i % 4) * 8f
            mountainPositions[i * 4 + 2] = -15f + i * 24f
            mountainPositions[i * 4 + 3] = 22f + (i % 3) * 10f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        isGlReady = false
        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == 0) {
            Log.e("GameRenderer", "Failed to build OpenGL ES 2.0 shader program")
            return
        }
        aPos = GLES20.glGetAttribLocation(program, "aPos")
        aNorm = GLES20.glGetAttribLocation(program, "aNorm")
        aUv = GLES20.glGetAttribLocation(program, "aUv")
        uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uColor = GLES20.glGetUniformLocation(program, "uColor")
        uTex = GLES20.glGetUniformLocation(program, "uTex")
        uUvOffset = GLES20.glGetUniformLocation(program, "uUvOffset")
        uUvScale = GLES20.glGetUniformLocation(program, "uUvScale")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uUseLighting = GLES20.glGetUniformLocation(program, "uUseLighting")
        uAlpha = GLES20.glGetUniformLocation(program, "uAlpha")

        textures.initAll()
        boxMesh = MeshBuilder.createBox().also { it.upload() }
        sphereMesh = MeshBuilder.createSphere(12, 16).also { it.upload() }
        capsuleMesh = MeshBuilder.createCapsule(0.45f, 0.50f, 9, 16).also { it.upload() }
        cylMesh = MeshBuilder.createCylinder(16).also { it.upload() }
        coneMesh = MeshBuilder.createCone(14).also { it.upload() }
        torusMesh = MeshBuilder.createTorus(0.42f, 0.13f, 18, 10).also { it.upload() }
        hexMesh = MeshBuilder.createHexPrism().also { it.upload() }
        archMesh = MeshBuilder.createArch(0.5f, 0.085f, 16, 8).also { it.upload() }
        flatQuad = MeshBuilder.createFlatQuad().also { it.upload() }
        faceQuad = MeshBuilder.createFaceQuad().also { it.upload() }
        firstFrameDrawn = false
        isGlReady = true
    }

    fun resetCameraToSpawn() {
        pendingCameraReset = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 56f, aspect, 0.5f, 260f)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (!isGlReady || program == 0) {
            GLES20.glClearColor(0.08f, 0.61f, 0.97f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            return
        }

        if (!firstFrameDrawn) {
            // Commit an instant sky clear on Frame 1 so Android's SurfaceSyncGroup finishes immediately.
            firstFrameDrawn = true
            lastFrameNs = System.nanoTime()
            GLES20.glClearColor(0.08f, 0.61f, 0.97f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            return
        }
        textures.stepWarmup(count = 2)

        val now = System.nanoTime()
        val rawDt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.06f)
        lastFrameNs = now
        lobbyTime += rawDt

        fpsFrames++
        fpsTimer += rawDt
        if (fpsTimer >= 0.6f) {
            currentFps = (fpsFrames / fpsTimer).toInt().coerceIn(1, 120)
            fpsFrames = 0
            fpsTimer = 0f
        }

        val theme = synchronized(physics.lock) { physics.level?.theme }
        val skyTopHex = if (isLobbyMode) 0xFF159CF7 else (theme?.skyTop ?: 0xFF159CF7)
        val skyHorHex = if (isLobbyMode) 0xFF9DF0FF else (theme?.skyHorizon ?: 0xFFA2EEFF)
        val waterHex = if (isLobbyMode) 0xFF00B8FF else (theme?.waterColor ?: 0xFF00B8FF)
        Math3D.colorToRgb(skyHorHex, fogRgb)
        Math3D.colorToRgb(skyTopHex, rgb)

        GLES20.glClearColor(rgb[0], rgb[1], rgb[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uFogColor, fogRgb[0], fogRgb[1], fogRgb[2])
        GLES20.glUniform2f(uUvOffset, 0f, 0f)
        GLES20.glUniform2f(uUvScale, 1f, 1f)
        GLES20.glUniform1f(uUseLighting, 1f)
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(uTex, 0)

        if (isLobbyMode) {
            renderLobbyScene(rawDt, skyHorHex, waterHex)
        } else {
            // Fixed-timestep physics update under lock!
            var sendPacket: NetPacket? = null
            accumulator += rawDt
            val fixedDt = 1f / 60f
            var steps = 0
            synchronized(physics.lock) {
                if (physics.level != null) {
                    while (accumulator >= fixedDt && steps < 4) {
                        physics.cameraYawRad = Math.toRadians(cameraYawDeg.toDouble()).toFloat()
                        physics.step(fixedDt)
                        accumulator -= fixedDt
                        steps++
                    }

                    // Network state broadcast (~20Hz)
                    if (physics.isMultiplayer && physics.phase == GamePhase.PLAYING) {
                        netSyncAccum += rawDt
                        if (netSyncAccum >= 0.05f) {
                            netSyncAccum = 0f
                            physics.characters.firstOrNull()?.let { p ->
                                val a = when {
                                    p.state == RagdollState.FINISHED -> 4
                                    p.state == RagdollState.RAGDOLL -> 3
                                    !p.grounded -> 1
                                    else -> 0
                                }
                                sendPacket = NetPacket(p.x, p.y, p.z, p.yaw, p.vx, p.vy, p.vz, a)
                            }
                        }
                    }

                    updateGameplayCamera(rawDt)
                    Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

                    drawSkyBackdrop(skyHorHex)
                    drawWater(waterHex, camX, camZ)
                    drawScenery(theme?.mountainColor ?: 0xFF7B8DF2, camZ)
                    drawLevelAndObstacles()
                    drawCharacters()
                    drawParticles()
                } else {
                    renderLobbyScene(rawDt, skyHorHex, waterHex)
                }
            }

            sendPacket?.let { pkt ->
                onSendNetState?.invoke(pkt.x, pkt.y, pkt.z, pkt.yaw, pkt.vx, pkt.vy, pkt.vz, pkt.anim)
            }

            // Emit throttled HUD snapshot (~18Hz) to Compose
            hudAccum += rawDt
            if (hudAccum >= 0.055f) {
                hudAccum = 0f
                val snap = synchronized(physics.lock) { buildHudSnapshot() }
                if (snap != null) onHudFrame(snap)
            }
        }
    }

    private data class NetPacket(
        val x: Float, val y: Float, val z: Float,
        val yaw: Float, val vx: Float, val vy: Float, val vz: Float, val anim: Int
    )

    private fun renderLobbyScene(dt: Float, skyHorHex: Long, waterHex: Long) {
        // Spinning festival podium camera showing player's customized 3D bean hero!
        val dist = 5.9f
        val elev = 2.1f
        val camYaw = 0f
        camX = sin(camYaw) * dist + 1.05f // shift slightly right so UI buttons stay clear
        camY = elev
        camZ = -cos(camYaw) * dist
        lookX = 0.85f
        lookY = 1.25f
        lookZ = 0f

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSkyBackdrop(skyHorHex)
        drawWater(waterHex, 0f, 20f)
        drawScenery(0xFF7B8DF2, 0f)

        // Festive circular podium
        drawMesh(cylMesh, textures.stripeTex, 0xFFFF2E93, 0f, -0.35f, 0f, 0f, lobbyTime * 18f, 0f, 3.6f, 0.7f, 3.6f)
        drawMesh(cylMesh, textures.trackTex, 0xFFFFD600, 0f, 0.06f, 0f, 0f, -lobbyTime * 12f, 0f, 2.7f, 0.25f, 2.7f)
        drawMesh(torusMesh, textures.whiteTex, 0xFF00E5FF, 0f, 0.14f, 0f, 0f, lobbyTime * 30f, 0f, 3.4f, 0.9f, 3.4f)

        // Rotating background party arch & floating mini crown
        drawMesh(archMesh, textures.stripeTex, 0xFFFF59B0, 0f, 0.2f, 3.4f, 0f, 0f, 0f, 7.6f, 7.0f, 4.0f)
        drawMesh(torusMesh, textures.whiteTex, 0xFFFFD600, -3.5f, 2.8f + sin(lobbyTime * 2f) * 0.3f, 2.5f, 45f, lobbyTime * 50f, 0f, 1.3f, 1.3f, 1.3f)
        drawMesh(sphereMesh, textures.whiteTex, 0xFFFF2E93, 3.6f, 3.2f + cos(lobbyTime * 1.8f) * 0.35f, 2.2f, 0f, 0f, 0f, 0.85f, 0.85f, 0.85f)

        // Animated waving lobby character!
        val arch = GameCatalog.characterById(lobbyCustom.characterId)
        lobbyCharacter.customization = lobbyCustom
        lobbyCharacter.x = 0f
        lobbyCharacter.y = 0.22f + abs(sin(lobbyTime * 2.5f)) * 0.18f
        lobbyCharacter.z = 0f
        lobbyCharacter.yaw = Math.toRadians((180f + lobbyYawOffsetDeg + sin(lobbyTime * 0.8f) * 14f).toDouble()).toFloat()
        lobbyCharacter.state = RagdollState.ACTIVE
        lobbyCharacter.grounded = true
        lobbyCharacter.leftArmPitch = -135f + sin(lobbyTime * 5.2f) * 28f
        lobbyCharacter.leftArmRoll = 32f
        lobbyCharacter.rightArmPitch = -12f + cos(lobbyTime * 2.8f) * 10f
        lobbyCharacter.rightArmRoll = -24f
        lobbyCharacter.leftLegPitch = sin(lobbyTime * 2.5f) * 10f
        lobbyCharacter.rightLegPitch = -sin(lobbyTime * 2.5f) * 10f
        lobbyCharacter.expression = if ((lobbyTime.toInt() % 5) == 0) FaceExpression.WINK else arch.defaultFace
        drawCharacter(lobbyCharacter, arch)
    }

    private fun updateGameplayCamera(dt: Float) {
        val local = physics.characters.firstOrNull() ?: return
        val isWin = physics.phase == GamePhase.FINISHED
        val yawRad = if (isWin) (lobbyTime * 0.65f) else Math.toRadians(cameraYawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians((if (isWin) 18f else cameraPitchDeg).toDouble()).toFloat()
        val dist = if (isWin) 7.5f else 11.2f

        val shake = if (physics.screenShake > 0f) (sin(lobbyTime * 62f) * physics.screenShake * 0.45f) else 0f
        val targetCamX = local.x - sin(yawRad) * cos(pitchRad) * dist + shake
        val targetCamY = (local.y + 2.2f) + sin(pitchRad) * dist
        val targetCamZ = local.z - cos(yawRad) * cos(pitchRad) * dist

        val targetLookX = local.x + shake * 0.4f
        val targetLookY = local.y + 1.4f
        val targetLookZ = local.z + if (isWin) 0f else cos(yawRad) * 2.6f

        val lerpFactor = if (pendingCameraReset) {
            pendingCameraReset = false
            1f
        } else {
            min(1f, dt * 8.5f)
        }
        camX += (targetCamX - camX) * lerpFactor
        camY += (targetCamY - camY) * lerpFactor
        camZ += (targetCamZ - camZ) * lerpFactor
        lookX += (targetLookX - lookX) * lerpFactor
        lookY += (targetLookY - lookY) * lerpFactor
        lookZ += (targetLookZ - lookZ) * lerpFactor

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
    }

    private fun drawSkyBackdrop(skyHorHex: Long) {
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUniform1f(uUseLighting, 0f)
        drawMesh(flatQuad, textures.whiteTex, skyHorHex, camX, 4f, camZ + 170f, 90f, 0f, 0f, 380f, 1f, 160f)
        GLES20.glUniform1f(uUseLighting, 1f)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
    }

    private fun drawWater(waterHex: Long, centerX: Float, centerZ: Float) {
        GLES20.glUniform2f(uUvOffset, lobbyTime * 0.04f, lobbyTime * 0.03f)
        GLES20.glUniform2f(uUvScale, 16f, 16f)
        drawMesh(flatQuad, textures.waterTex, waterHex, centerX, -5.8f, centerZ + 40f, 0f, 0f, 0f, 260f, 1f, 320f, alpha = 0.94f)
        GLES20.glUniform2f(uUvOffset, 0f, 0f)
        GLES20.glUniform2f(uUvScale, 1f, 1f)
    }

    private fun drawScenery(mountainHex: Long, baseZ: Float) {
        val cloudLimit = graphicsQuality.cloudCount
        for (i in 0 until cloudLimit) {
            val cx = cloudPositions[i * 4] + sin(lobbyTime * 0.14f + i) * 4f
            val cy = cloudPositions[i * 4 + 1]
            val cz = cloudPositions[i * 4 + 2]
            val cs = cloudPositions[i * 4 + 3]
            drawMesh(sphereMesh, textures.whiteTex, 0xFFFFFFFF, cx, cy, cz, 0f, 0f, 0f, cs * 2.4f, cs * 1.1f, cs * 1.5f)
            drawMesh(sphereMesh, textures.whiteTex, 0xFFF2FAFF, cx - cs * 0.9f, cy - 0.3f, cz, 0f, 0f, 0f, cs * 1.6f, cs * 0.9f, cs * 1.2f)
            drawMesh(sphereMesh, textures.whiteTex, 0xFFF2FAFF, cx + cs * 0.9f, cy - 0.2f, cz, 0f, 0f, 0f, cs * 1.5f, cs * 0.85f, cs * 1.2f)
        }
        if (!graphicsQuality.drawDistantProps) return

        // Distant cartoon mountains with snow caps
        for (i in 0 until 12) {
            val mx = mountainPositions[i * 4]
            val mh = mountainPositions[i * 4 + 1]
            val mz = mountainPositions[i * 4 + 2] + baseZ * 0.1f
            val mw = mountainPositions[i * 4 + 3]
            drawMesh(coneMesh, textures.whiteTex, mountainHex, mx, mh * 0.5f - 6f, mz, 0f, 0f, 0f, mw, mh, mw)
            drawMesh(coneMesh, textures.whiteTex, 0xFFFFFFFF, mx, mh * 0.82f - 6f, mz, 0f, 0f, 0f, mw * 0.38f, mh * 0.36f, mw * 0.38f)
        }

        // Bobbing colorful Hot Air Balloons
        for (i in 0 until 8) {
            val bx = balloonPositions[i * 4]
            val by = balloonPositions[i * 4 + 1] + sin(lobbyTime * 0.7f + i * 1.3f) * 1.8f
            val bz = balloonPositions[i * 4 + 2]
            val bs = balloonPositions[i * 4 + 3]
            drawMesh(sphereMesh, textures.balloonTex, 0xFFFFFFFF, bx, by, bz, 0f, lobbyTime * 8f, 0f, 4.4f * bs, 5.2f * bs, 4.4f * bs)
            drawMesh(boxMesh, textures.woodTex, 0xFFD49A60, bx, by - 3.6f * bs, bz, 0f, 0f, 0f, 1.4f * bs, 1.0f * bs, 1.4f * bs)
        }
    }

    private fun drawLevelAndObstacles() {
        val lvl = physics.level ?: return
        val t = physics.worldTime + physics.obstacleSyncOffset

        // Platforms
        for (p in physics.platforms) {
            if (!p.active) continue
            val d = p.def
            val shakeX = if (p.triggered && d.surface == SurfaceType.DISAPPEARING) sin(t * 48f) * 0.14f else 0f
            val compressY = p.bounceCompress * 0.35f
            val tex = when (d.surface) {
                SurfaceType.FINISH -> textures.checkerTex
                SurfaceType.ICE -> textures.iceTex
                SurfaceType.BOUNCY -> textures.bouncyTex
                SurfaceType.CONVEYOR_FORWARD, SurfaceType.CONVEYOR_LEFT, SurfaceType.CONVEYOR_RIGHT -> textures.conveyorTex
                SurfaceType.SLIDE -> textures.iceTex
                else -> textures.trackTex
            }
            val color = if (p.triggered && d.surface == SurfaceType.DISAPPEARING && ((t * 10f).toInt() % 2 == 0)) {
                0xFFFF1744L
            } else d.color

            if (d.surface == SurfaceType.CONVEYOR_FORWARD) {
                GLES20.glUniform2f(uUvOffset, 0f, t * 1.4f)
            }
            GLES20.glUniform2f(uUvScale, max(1f, d.w / 4f), max(1f, d.d / 4f))
            val mesh = if (d.isHex) hexMesh else boxMesh
            drawMesh(mesh, tex, color, p.x + shakeX, p.y - compressY * 0.5f, p.z, 0f, 0f, 0f, d.w, d.h - compressY, d.d)
            GLES20.glUniform2f(uUvOffset, 0f, 0f)
            GLES20.glUniform2f(uUvScale, 1f, 1f)

            // Side bright cartoon bumpers on non-hex course platforms
            if (!d.isHex && d.surface != SurfaceType.DISAPPEARING && d.d > 10f) {
                drawMesh(boxMesh, textures.whiteTex, d.accentColor, p.x - d.w * 0.5f, p.y + 0.35f, p.z, 0f, 0f, 0f, 0.5f, 0.8f, d.d)
                drawMesh(boxMesh, textures.whiteTex, d.accentColor, p.x + d.w * 0.5f, p.y + 0.35f, p.z, 0f, 0f, 0f, 0.5f, 0.8f, d.d)
            }
        }

        // Start Arch
        if (lvl.mode == GameMode.CRAZY_RACE || lvl.mode == GameMode.CROWN_CHALLENGE) {
            drawMesh(archMesh, textures.stripeTex, 0xFFFF2E93, lvl.spawnX, 0.6f, lvl.spawnZ + 5.5f, 0f, 0f, 0f, 15.5f, 13.0f, 8.0f)
            // Finish Arch & Checkered Pillars
            drawMesh(archMesh, textures.checkerTex, 0xFFFFFFFF, 0f, lvl.finishY + 0.6f, lvl.finishZ - 1f, 0f, 0f, 0f, 16.5f, 14.0f, 8.0f)
            drawMesh(cylMesh, textures.stripeTex, 0xFFFFD600, -7.8f, lvl.finishY + 4.5f, lvl.finishZ - 1f, 0f, 0f, 0f, 1.4f, 9f, 1.4f)
            drawMesh(cylMesh, textures.stripeTex, 0xFFFFD600, 7.8f, lvl.finishY + 4.5f, lvl.finishZ - 1f, 0f, 0f, 0f, 1.4f, 9f, 1.4f)
        }

        // Checkpoints
        for (cp in lvl.checkpoints) {
            val active = (physics.characters.firstOrNull()?.checkpointIndex ?: 0) >= cp.index
            val cHex = if (active) 0xFF00E676L else 0xFFFFD600L
            drawMesh(cylMesh, textures.whiteTex, cHex, cp.x - cp.width * 0.45f, cp.y + 2.0f, cp.z, 0f, 0f, 0f, 0.55f, 4.2f, 0.55f)
            drawMesh(cylMesh, textures.whiteTex, cHex, cp.x + cp.width * 0.45f, cp.y + 2.0f, cp.z, 0f, 0f, 0f, 0.55f, 4.2f, 0.55f)
            drawMesh(sphereMesh, textures.whiteTex, cHex, cp.x - cp.width * 0.45f, cp.y + 4.4f, cp.z, 0f, 0f, 0f, 1.1f, 1.1f, 1.1f)
            drawMesh(sphereMesh, textures.whiteTex, cHex, cp.x + cp.width * 0.45f, cp.y + 4.4f, cp.z, 0f, 0f, 0f, 1.1f, 1.1f, 1.1f)
        }

        // Floating Golden Crown!
        if (lvl.hasCrown) {
            val cy = lvl.finishY + 2.8f + sin(t * 2.8f) * 0.45f
            val cr = t * 65f
            drawMesh(torusMesh, textures.whiteTex, 0xFFFFD600, 0f, cy - 0.5f, lvl.finishZ, 0f, cr, 0f, 3.0f, 1.8f, 3.0f)
            for (i in 0 until 5) {
                val a = (cr + i * 72f) * Math.PI.toFloat() / 180f
                drawMesh(coneMesh, textures.whiteTex, 0xFFFFC400, cos(a) * 1.15f, cy + 0.55f, lvl.finishZ + sin(a) * 1.15f, 0f, 0f, 0f, 0.72f, 1.7f, 0.72f)
            }
            drawMesh(sphereMesh, textures.whiteTex, 0xFFFF2E93, 0f, cy + 0.2f, lvl.finishZ, 0f, 0f, 0f, 1.1f, 1.1f, 1.1f)
        }

        // 12 Animated Obstacles!
        for (o in lvl.obstacles) {
            when (o.type) {
                ObstacleType.ROTATING_HAMMER -> {
                    val angDeg = Math.toDegrees((t * o.speed + o.phase).toDouble()).toFloat()
                    val rad = (t * o.speed + o.phase)
                    // Pivot hub
                    drawMesh(cylMesh, textures.whiteTex, o.color, o.x, o.y, o.z, 90f, 0f, 0f, 1.35f, 2.2f, 1.35f)
                    // Arm
                    val midX = o.x + sin(rad) * o.radius * 0.36f
                    val midY = o.y + cos(rad) * o.radius * 0.36f
                    drawMesh(cylMesh, textures.whiteTex, 0xFFFFFFFF, midX, midY, o.z, 0f, 0f, -angDeg, 0.55f, o.radius * 0.75f, 0.55f)
                    // Giant candy striped hammer head
                    val hx = o.x + sin(rad) * o.radius * 0.72f
                    val hy = o.y + cos(rad) * o.radius * 0.72f
                    drawMesh(cylMesh, textures.stripeTex, o.accentColor, hx, hy, o.z, 0f, 0f, -angDeg + 90f, 2.1f, 3.2f, 2.1f)
                }
                ObstacleType.SWINGING_BALL -> {
                    val swing = sin(t * o.speed + o.phase) * 1.15f
                    val deg = Math.toDegrees(swing.toDouble()).toFloat()
                    val bx = o.x + sin(swing) * o.length
                    val by = o.y - cos(swing) * o.length
                    drawMesh(boxMesh, textures.hazardTex, 0xFFFFFFFF, o.x, o.y + 0.5f, o.z, 0f, 0f, 0f, 10f, 0.9f, 0.9f)
                    val cx = o.x + sin(swing) * o.length * 0.5f
                    val cy = o.y - cos(swing) * o.length * 0.5f
                    drawMesh(cylMesh, textures.whiteTex, 0xFFFF2E63, cx, cy, o.z, 0f, 0f, deg, 0.35f, o.length, 0.35f)
                    drawMesh(sphereMesh, textures.whiteTex, o.color, bx, by, o.z, 0f, 0f, 0f, o.radius * 2f, o.radius * 2f, o.radius * 2f)
                }
                ObstacleType.SPINNING_PLATFORM -> {
                    val angDeg = Math.toDegrees((t * o.speed + o.phase).toDouble()).toFloat()
                    drawMesh(cylMesh, textures.stripeTex, o.color, o.x, o.y, o.z, 0f, angDeg, 0f, o.radius * 2f, 0.65f, o.radius * 2f)
                    drawMesh(torusMesh, textures.whiteTex, 0xFFFFD600, o.x, o.y + 0.25f, o.z, 0f, angDeg, 0f, o.radius * 2.15f, 0.8f, o.radius * 2.15f)
                }
                ObstacleType.ROTATING_SWEEPER -> {
                    val angDeg = Math.toDegrees((t * o.speed + o.phase).toDouble()).toFloat()
                    drawMesh(cylMesh, textures.stripeTex, o.color, o.x, o.y, o.z, 0f, -angDeg, 0f, 1.5f, 2.2f, 1.5f)
                    drawMesh(cylMesh, textures.whiteTex, o.color, o.x, o.y, o.z, 0f, -angDeg, 90f, 1.05f, o.radius * 2.0f, 1.05f)
                    // White bumper spikes
                    val rad = t * o.speed + o.phase
                    for (s in listOf(-0.85f, -0.5f, 0.5f, 0.85f)) {
                        val sx = o.x + cos(rad) * o.radius * s
                        val sz = o.z + sin(rad) * o.radius * s
                        drawMesh(coneMesh, textures.whiteTex, 0xFFFFFFFF, sx, o.y + 0.72f, sz, 0f, 0f, 0f, 0.52f, 0.75f, 0.52f)
                    }
                }
                ObstacleType.SCARECROW_SPINNER -> {
                    val angDeg = Math.toDegrees((t * o.speed + o.phase).toDouble()).toFloat()
                    drawMesh(cylMesh, textures.woodTex, o.color, o.x, o.y, o.z, 0f, -angDeg, 0f, 1.2f, 3.6f, 1.2f)
                    drawMesh(sphereMesh, textures.whiteTex, o.color, o.x, o.y + 1.85f, o.z, 0f, -angDeg, 0f, 1.35f, 1.35f, 1.35f)
                    drawMesh(cylMesh, textures.whiteTex, o.accentColor, o.x, o.y + 0.5f, o.z, 0f, -angDeg, 90f, 0.65f, o.radius * 2f, 0.65f)
                    val rad = t * o.speed + o.phase
                    drawMesh(sphereMesh, textures.whiteTex, o.color, o.x + cos(rad) * o.radius, o.y + 0.5f, o.z + sin(rad) * o.radius, 0f, 0f, 0f, 1.1f, 1.1f, 1.1f)
                    drawMesh(sphereMesh, textures.whiteTex, o.color, o.x - cos(rad) * o.radius, o.y + 0.5f, o.z - sin(rad) * o.radius, 0f, 0f, 0f, 1.1f, 1.1f, 1.1f)
                }
                ObstacleType.MOVING_WALL -> {
                    val mx = o.x + sin(t * o.speed + o.phase) * o.dirX
                    drawMesh(boxMesh, textures.hazardTex, o.color, mx, o.y, o.z, 0f, 0f, 0f, o.radius * 2f, 3.4f, 1.5f)
                }
                ObstacleType.ROLLING_BALL -> {
                    val cycle = ((t * o.speed * 0.08f + o.phase * 0.2f) % 1f + 1f) % 1f
                    val bz = o.z + o.dirZ * cycle * o.length
                    drawMesh(sphereMesh, textures.checkerTex, o.color, o.x, o.y, bz, t * 220f * o.dirZ, 0f, 0f, o.radius * 2f, o.radius * 2f, o.radius * 2f)
                }
                ObstacleType.BOXING_GLOVE -> {
                    val punch = max(0f, sin(t * o.speed + o.phase))
                    val reach = punch * punch * punch * 6.8f
                    val gx = o.x + o.dirX * reach
                    // Spring scissor shaft
                    drawMesh(cylMesh, textures.whiteTex, o.accentColor, o.x + o.dirX * reach * 0.5f, o.y, o.z, 0f, 0f, 90f, 0.5f, reach + 0.5f, 0.5f)
                    // Giant red boxing glove
                    drawMesh(sphereMesh, textures.whiteTex, o.color, gx, o.y, o.z, 0f, 0f, 0f, o.radius * 2.0f, o.radius * 1.65f, o.radius * 1.65f)
                    drawMesh(cylMesh, textures.whiteTex, 0xFFFFFFFF, gx - o.dirX * 1.1f, o.y, o.z, 0f, 0f, 90f, 1.5f, 0.7f, 1.5f)
                }
                else -> {}
            }
        }
    }

    private fun drawCharacters() {
        for (c in physics.characters) {
            if (c.state == RagdollState.ELIMINATED) continue
            // Ground contact shadow blob
            if (c.y > -4f) {
                drawMesh(flatQuad, textures.shadowTex, 0xFFFFFFFF, c.x, c.y + 0.04f, c.z, 0f, 0f, 0f, 1.45f, 1f, 1.45f, alpha = 0.65f)
            }
            drawCharacter(c, c.archetype)
        }
    }

    private fun drawCharacter(c: RagdollCharacter, arch: CharacterArchetype) {
        val bs = arch.bodyShape
        val bodyColor = if (physics.level?.mode == GameMode.TEAM_BATTLE && !isLobbyMode) {
            if (c.team == 0) 0xFFFF3D57L else 0xFF2979FFL
        } else c.customization.bodyColorHex

        val yawDeg = Math.toDegrees(c.yaw.toDouble()).toFloat() + c.bodySpin
        val rootY = c.y + 0.88f * bs.scaleY + c.headBob

        // Parent root transform
        Math3D.setTransform(
            tempMatrix,
            c.x, rootY, c.z,
            rxDeg = c.bodyPitch,
            ryDeg = yawDeg,
            rzDeg = c.bodyRoll,
            sx = c.squashXZ,
            sy = c.squashY,
            sz = c.squashXZ
        )

        // Torso capsule
        drawChild(capsuleMesh, textures.whiteTex, bodyColor, 0f, 0.06f, 0f, 0f, 0f, 0f, bs.scaleX * 1.05f, bs.scaleY * 1.08f, bs.scaleZ * 1.05f)

        // Outfit overlay!
        when (c.customization.outfit) {
            OutfitType.BUILDER -> {
                drawChild(cylMesh, textures.whiteTex, 0xFF00BCD4, 0f, -0.02f, 0f, 0f, 0f, 0f, bs.scaleX * 1.0f, bs.scaleY * 0.56f, bs.scaleZ * 0.96f)
                drawChild(cylMesh, textures.whiteTex, 0xFFFFD600, 0f, -0.22f, 0f, 0f, 0f, 0f, bs.scaleX * 1.04f, 0.14f, bs.scaleZ * 1.0f)
            }
            OutfitType.DAURA -> {
                drawChild(cylMesh, textures.dauraTex, 0xFFFFFFFF, 0f, -0.08f, 0f, 0f, 0f, 0f, bs.scaleX * 1.01f, bs.scaleY * 0.58f, bs.scaleZ * 0.97f)
            }
            OutfitType.HERO -> {
                drawChild(boxMesh, textures.whiteTex, 0xFFE53935, 0f, 0.02f, -0.45f * bs.scaleZ, 18f, 0f, 0f, 0.78f * bs.scaleX, 0.85f * bs.scaleY, 0.08f)
            }
            OutfitType.CHEF -> {
                drawChild(boxMesh, textures.whiteTex, 0xFFFFFFFF, 0f, -0.10f, 0.36f * bs.scaleZ, 0f, 0f, 0f, 0.65f * bs.scaleX, 0.55f * bs.scaleY, 0.16f)
            }
            OutfitType.SPACE -> {
                drawChild(cylMesh, textures.whiteTex, 0xFFE0F7FA, 0f, -0.05f, 0f, 0f, 0f, 0f, bs.scaleX * 1.02f, bs.scaleY * 0.65f, bs.scaleZ * 0.99f)
                drawChild(torusMesh, textures.whiteTex, 0xFFFF7A29, 0f, 0.18f, 0f, 0f, 0f, 0f, 0.95f * bs.scaleX, 0.55f, 0.95f * bs.scaleZ)
            }
            OutfitType.NINJA -> {
                drawChild(cylMesh, textures.whiteTex, 0xFF263238, 0f, -0.05f, 0f, 0f, 0f, 0f, bs.scaleX * 1.02f, bs.scaleY * 0.62f, bs.scaleZ * 0.98f)
                drawChild(cylMesh, textures.whiteTex, 0xFFFF1744, 0f, -0.24f, 0f, 0f, 0f, 0f, bs.scaleX * 1.05f, 0.14f, bs.scaleZ * 1.01f)
            }
            OutfitType.TRACKSUIT -> {
                drawChild(cylMesh, textures.whiteTex, 0xFF76FF03, 0f, -0.04f, 0f, 0f, 0f, 0f, bs.scaleX * 1.02f, bs.scaleY * 0.58f, bs.scaleZ * 0.98f)
            }
            OutfitType.DEFAULT -> {}
        }

        // Expressive Faceplate decal on front (+Z) slightly offset to avoid Z-fighting
        val faceTex = textures.getFaceTexture(c.expression)
        drawChild(faceQuad, faceTex, 0xFFFFFFFF, 0f, 0.25f * bs.scaleY, 0.505f * bs.scaleZ, 0f, 0f, c.headTilt, 0.64f * bs.headScale, 0.54f * bs.headScale, 1f)

        // Arms (Left & Right articulated swinging limbs!)
        val armX = 0.54f * bs.scaleX
        drawChild(capsuleMesh, textures.whiteTex, bodyColor, -armX, 0.08f * bs.scaleY, 0f, c.leftArmPitch, 0f, c.leftArmRoll, 0.24f * bs.armScale, 0.56f * bs.armScale, 0.24f * bs.armScale)
        drawChild(capsuleMesh, textures.whiteTex, bodyColor, armX, 0.08f * bs.scaleY, 0f, c.rightArmPitch, 0f, c.rightArmRoll, 0.24f * bs.armScale, 0.56f * bs.armScale, 0.24f * bs.armScale)

        // Legs & Feet
        val legX = 0.23f * bs.scaleX
        drawChild(capsuleMesh, textures.whiteTex, bodyColor, -legX, -0.58f * bs.scaleY, 0f, c.leftLegPitch, 0f, c.leftLegRoll, 0.27f * bs.legScale, 0.42f * bs.legScale, 0.28f * bs.legScale)
        drawChild(capsuleMesh, textures.whiteTex, bodyColor, legX, -0.58f * bs.scaleY, 0f, c.rightLegPitch, 0f, c.rightLegRoll, 0.27f * bs.legScale, 0.42f * bs.legScale, 0.28f * bs.legScale)
        // Cute contrasting shoes
        drawChild(boxMesh, textures.whiteTex, arch.accentColor, -legX, -0.78f * bs.scaleY, 0.08f, c.leftLegPitch, 0f, 0f, 0.24f * bs.legScale, 0.16f, 0.34f)
        drawChild(boxMesh, textures.whiteTex, arch.accentColor, legX, -0.78f * bs.scaleY, 0.08f, c.rightLegPitch, 0f, 0f, 0.24f * bs.legScale, 0.16f, 0.34f)

        // Hats!
        val hatY = 0.68f * bs.scaleY
        when (c.customization.hat) {
            HatType.HARD_HAT -> {
                drawChild(sphereMesh, textures.whiteTex, 0xFFFFD600, 0f, hatY, 0f, 0f, 0f, 0f, 0.88f * bs.scaleX, 0.56f, 0.88f * bs.scaleZ)
                drawChild(cylMesh, textures.whiteTex, 0xFFFFC400, 0f, hatY - 0.12f, 0.08f, 0f, 0f, 0f, 1.05f * bs.scaleX, 0.10f, 1.12f * bs.scaleZ)
            }
            HatType.DHAKA_TOPI -> {
                drawChild(cylMesh, textures.dauraTex, 0xFFFFFFFF, 0f, hatY + 0.02f, 0f, 0f, 0f, 0f, 0.78f * bs.scaleX, 0.36f, 0.78f * bs.scaleZ)
            }
            HatType.CROWN -> {
                drawChild(torusMesh, textures.whiteTex, 0xFFFFC400, 0f, hatY, 0f, 0f, 0f, 0f, 0.76f * bs.scaleX, 0.5f, 0.76f * bs.scaleZ)
                for (i in 0..3) {
                    val a = i * 90f * Math.PI.toFloat() / 180f
                    drawChild(coneMesh, textures.whiteTex, 0xFFFFD600, cos(a) * 0.28f, hatY + 0.18f, sin(a) * 0.28f, 0f, 0f, 0f, 0.24f, 0.38f, 0.24f)
                }
            }
            HatType.PROPELLER -> {
                drawChild(sphereMesh, textures.whiteTex, 0xFF00D4FF, 0f, hatY, 0f, 0f, 0f, 0f, 0.76f, 0.44f, 0.76f)
                drawChild(boxMesh, textures.whiteTex, 0xFFFF2E93, 0f, hatY + 0.28f, 0f, 0f, lobbyTime * 480f, 0f, 0.85f, 0.06f, 0.16f)
            }
            HatType.VIKING -> {
                drawChild(sphereMesh, textures.whiteTex, 0xFF78909C, 0f, hatY, 0f, 0f, 0f, 0f, 0.82f, 0.50f, 0.82f)
                drawChild(coneMesh, textures.whiteTex, 0xFFFFF8E1, -0.45f, hatY + 0.12f, 0f, 0f, 0f, 62f, 0.22f, 0.55f, 0.22f)
                drawChild(coneMesh, textures.whiteTex, 0xFFFFF8E1, 0.45f, hatY + 0.12f, 0f, 0f, 0f, -62f, 0.22f, 0.55f, 0.22f)
            }
            HatType.CHEF_HAT -> {
                drawChild(cylMesh, textures.whiteTex, 0xFFFFFFFF, 0f, hatY + 0.1f, 0f, 0f, 0f, 0f, 0.66f, 0.44f, 0.66f)
                drawChild(sphereMesh, textures.whiteTex, 0xFFFFFFFF, 0f, hatY + 0.34f, 0f, 0f, 0f, 0f, 0.88f, 0.42f, 0.88f)
            }
            HatType.WIZARD -> {
                drawChild(cylMesh, textures.whiteTex, 0xFF7C4DFF, 0f, hatY - 0.06f, 0f, 0f, 0f, 0f, 1.1f, 0.08f, 1.1f)
                drawChild(coneMesh, textures.whiteTex, 0xFF7C4DFF, 0f, hatY + 0.36f, 0f, 0f, 0f, 0f, 0.72f, 0.88f, 0.72f)
            }
            HatType.NONE -> {}
        }

        // Glasses!
        val gY = 0.29f * bs.scaleY
        val gZ = 0.52f * bs.scaleZ
        when (c.customization.glasses) {
            GlassesType.SHADES -> {
                drawChild(boxMesh, textures.whiteTex, 0xFF1A1446, -0.15f, gY, gZ, 0f, 0f, 0f, 0.24f, 0.14f, 0.08f)
                drawChild(boxMesh, textures.whiteTex, 0xFF1A1446, 0.15f, gY, gZ, 0f, 0f, 0f, 0.24f, 0.14f, 0.08f)
                drawChild(boxMesh, textures.whiteTex, 0xFF1A1446, 0f, gY + 0.02f, gZ, 0f, 0f, 0f, 0.12f, 0.05f, 0.08f)
            }
            GlassesType.NERD -> {
                drawChild(torusMesh, textures.whiteTex, 0xFF1A1446, -0.14f, gY, gZ, 90f, 0f, 0f, 0.26f, 0.26f, 0.26f)
                drawChild(torusMesh, textures.whiteTex, 0xFF1A1446, 0.14f, gY, gZ, 90f, 0f, 0f, 0.26f, 0.26f, 0.26f)
            }
            GlassesType.VR_VISOR -> {
                drawChild(boxMesh, textures.whiteTex, 0xFF00E5FF, 0f, gY, gZ, 0f, 0f, 0f, 0.62f, 0.22f, 0.16f)
            }
            GlassesType.STAR -> {
                drawChild(sphereMesh, textures.whiteTex, 0xFFFFD600, -0.15f, gY, gZ, 0f, 0f, 0f, 0.24f, 0.24f, 0.10f)
                drawChild(sphereMesh, textures.whiteTex, 0xFFFF2E93, 0.15f, gY, gZ, 0f, 0f, 0f, 0.24f, 0.24f, 0.10f)
            }
            GlassesType.MONOCLE -> {
                drawChild(torusMesh, textures.whiteTex, 0xFFFFC400, 0.15f, gY, gZ, 90f, 0f, 0f, 0.28f, 0.28f, 0.28f)
            }
            GlassesType.NONE -> {}
        }

        // Accessories!
        when (c.customization.accessory) {
            AccessoryType.TOOL_BELT -> {
                drawChild(cylMesh, textures.whiteTex, 0xFFFF2E93, 0f, -0.22f * bs.scaleY, 0f, 0f, 0f, 0f, bs.scaleX * 1.06f, 0.16f, bs.scaleZ * 1.06f)
                drawChild(boxMesh, textures.whiteTex, 0xFFFFD600, 0f, -0.22f * bs.scaleY, 0.50f * bs.scaleZ, 0f, 0f, 0f, 0.24f, 0.18f, 0.10f)
            }
            AccessoryType.BACKPACK -> {
                drawChild(boxMesh, textures.whiteTex, 0xFF00BCD4, 0f, 0.04f, -0.50f * bs.scaleZ, 0f, 0f, 0f, 0.62f, 0.65f, 0.34f)
            }
            AccessoryType.WINGS -> {
                drawChild(boxMesh, textures.whiteTex, 0xFFFFFFFF, -0.55f * bs.scaleX, 0.12f, -0.45f * bs.scaleZ, 0f, -20f, 24f + sin(lobbyTime * 8f) * 12f, 0.68f, 0.42f, 0.08f)
                drawChild(boxMesh, textures.whiteTex, 0xFFFFFFFF, 0.55f * bs.scaleX, 0.12f, -0.45f * bs.scaleZ, 0f, 20f, -24f - sin(lobbyTime * 8f) * 12f, 0.68f, 0.42f, 0.08f)
            }
            AccessoryType.SCARF -> {
                drawChild(torusMesh, textures.whiteTex, 0xFFFF3D57, 0f, 0.08f, 0f, 0f, 0f, 0f, 1.0f * bs.scaleX, 0.55f, 1.0f * bs.scaleZ)
                drawChild(boxMesh, textures.whiteTex, 0xFFFF3D57, 0.18f, -0.05f, -0.52f * bs.scaleZ, 22f, 0f, -15f, 0.22f, 0.62f, 0.08f)
            }
            AccessoryType.JETPACK -> {
                drawChild(cylMesh, textures.whiteTex, 0xFFB0BEC5, -0.22f, 0.04f, -0.52f * bs.scaleZ, 0f, 0f, 0f, 0.24f, 0.68f, 0.24f)
                drawChild(cylMesh, textures.whiteTex, 0xFFB0BEC5, 0.22f, 0.04f, -0.52f * bs.scaleZ, 0f, 0f, 0f, 0.24f, 0.68f, 0.24f)
                drawChild(coneMesh, textures.whiteTex, 0xFFFF7A29, -0.22f, -0.36f, -0.52f * bs.scaleZ, 180f, 0f, 0f, 0.20f, 0.35f, 0.20f)
                drawChild(coneMesh, textures.whiteTex, 0xFFFF7A29, 0.22f, -0.36f, -0.52f * bs.scaleZ, 180f, 0f, 0f, 0.20f, 0.35f, 0.20f)
            }
            AccessoryType.NONE -> {}
        }

        // Crown badge above head if holding Crown Challenge crown
        if (c.crownHolder) {
            drawChild(coneMesh, textures.whiteTex, 0xFFFFD600, 0f, hatY + 0.55f, 0f, 0f, lobbyTime * 90f, 0f, 0.55f, 0.55f, 0.55f)
        }
    }

    private fun drawParticles() {
        val skip = if (graphicsQuality == GraphicsQuality.LOW) 2 else 1
        for (i in physics.particles.indices step skip) {
            val p = physics.particles[i]
            val a = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawMesh(boxMesh, textures.whiteTex, p.colorHex, p.x, p.y, p.z, p.life * 360f, p.life * 220f, 0f, p.size * a, p.size * a, p.size * a, alpha = a)
        }
    }

    private fun drawChild(
        mesh: GlMesh, texId: Int, colorHex: Long,
        tx: Float, ty: Float, tz: Float,
        rx: Float, ry: Float, rz: Float,
        sx: Float, sy: Float, sz: Float
    ) {
        if (texId == 0) return
        Math3D.setTransform(childLocalMatrix, tx, ty, tz, rx, ry, rz, sx, sy, sz)
        Matrix.multiplyMM(modelMatrix, 0, tempMatrix, 0, childLocalMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        Math3D.colorToRgb(colorHex, rgb)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(uColor, rgb[0], rgb[1], rgb[2])
        GLES20.glUniform1f(uAlpha, 1f)
        GLES20.glUniform1f(uUseLighting, 1f)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        mesh.draw(aPos, aNorm, aUv)
    }

    private fun drawMesh(
        mesh: GlMesh, texId: Int, colorHex: Long,
        tx: Float, ty: Float, tz: Float,
        rx: Float, ry: Float, rz: Float,
        sx: Float, sy: Float, sz: Float,
        alpha: Float = 1f
    ) {
        if (texId == 0) return
        Math3D.setTransform(modelMatrix, tx, ty, tz, rx, ry, rz, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        Math3D.colorToRgb(colorHex, rgb)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(uColor, rgb[0], rgb[1], rgb[2])
        GLES20.glUniform1f(uAlpha, alpha)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        mesh.draw(aPos, aNorm, aUv)
    }

    private fun buildHudSnapshot(): HudSnapshot? {
        val lvl = physics.level ?: return null
        val local = physics.characters.firstOrNull() ?: return null
        val bubbles = mutableListOf<FloatingBubble>()
        for (c in physics.characters) {
            if (c.state == RagdollState.ELIMINATED) continue
            val headY = c.y + 2.35f * c.archetype.bodyShape.scaleY
            if (Math3D.projectPoint(c.x, headY, c.z, vpMatrix, projXY)) {
                val dist = Math3D.dist3D(camX, camY, camZ, c.x, c.y, c.z)
                if (dist < 42f && (c.isLocalPlayer || c.speechText != null || dist < 24f)) {
                    bubbles.add(
                        FloatingBubble(
                            id = c.index,
                            screenX = projXY[0],
                            screenY = projXY[1],
                            name = c.name,
                            speechText = c.speechText ?: "",
                            isLocalPlayer = c.isLocalPlayer,
                            team = c.team,
                            crownHolder = c.crownHolder,
                            distMeters = dist
                        )
                    )
                }
            }
        }
        val prog = if (lvl.finishZ > lvl.spawnZ && (lvl.mode == GameMode.CRAZY_RACE || lvl.mode == GameMode.CROWN_CHALLENGE)) {
            ((local.z - lvl.spawnZ) / (lvl.finishZ - lvl.spawnZ)).coerceIn(0f, 1f)
        } else {
            (physics.matchTime / lvl.timeLimitSec.coerceAtLeast(1)).coerceIn(0f, 1f)
        }
        val speed = (sqrt(local.vx * local.vx + local.vz * local.vz) * 3.6f).toInt()
        return HudSnapshot(
            phase = physics.phase,
            mode = lvl.mode,
            levelNumber = lvl.number,
            levelName = lvl.name,
            countdownValue = ceil(physics.countdownTimer).toInt().coerceAtLeast(0),
            elapsedSec = physics.matchTime,
            remainingSec = (lvl.timeLimitSec - physics.matchTime).coerceAtLeast(0f),
            rank = physics.getLocalRank(),
            totalPlayers = physics.characters.size,
            aliveCount = physics.characters.count { it.state != RagdollState.ELIMINATED },
            progressFraction = prog,
            checkpointIndex = local.checkpointIndex,
            totalCheckpoints = lvl.checkpoints.size,
            redScore = physics.redScore,
            blueScore = physics.blueScore,
            fps = currentFps,
            isRagdoll = local.state == RagdollState.RAGDOLL,
            grabActive = physics.grabHeld,
            speedKmh = speed,
            bubbles = bubbles,
            checkpointFlash = physics.checkpointFlashTimer > 0f,
            isPractice = physics.isPractice,
            isMultiplayer = physics.isMultiplayer
        )
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        if (vShader == 0 || fShader == 0) {
            if (vShader != 0) GLES20.glDeleteShader(vShader)
            if (fShader != 0) GLES20.glDeleteShader(fShader)
            return 0
        }
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vShader)
        GLES20.glAttachShader(prog, fShader)
        GLES20.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        GLES20.glDeleteShader(vShader)
        GLES20.glDeleteShader(fShader)
        if (linkStatus[0] == 0) {
            Log.e("GameRenderer", "Program link failed: ${GLES20.glGetProgramInfoLog(prog)}")
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        if (s == 0) return 0
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e("GameRenderer", "Shader compile failed ($type): ${GLES20.glGetShaderInfoLog(s)}")
            GLES20.glDeleteShader(s)
            return 0
        }
        return s
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform vec2 uUvOffset;
            uniform vec2 uUvScale;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec2 aUv;
            varying vec3 vNormal;
            varying vec2 vUv;
            varying float vDist;
            void main() {
                vec3 nWorld = uModel[0].xyz * aNorm.x + uModel[1].xyz * aNorm.y + uModel[2].xyz * aNorm.z;
                vNormal = normalize(nWorld + vec3(0.0, 0.0001, 0.0));
                vUv = aUv * uUvScale + uUvOffset;
                gl_Position = uMvp * vec4(aPos, 1.0);
                vDist = length(gl_Position.xyz);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uColor;
            uniform sampler2D uTex;
            uniform vec3 uFogColor;
            uniform float uUseLighting;
            uniform float uAlpha;
            varying vec3 vNormal;
            varying vec2 vUv;
            varying float vDist;
            void main() {
                vec4 texel = texture2D(uTex, vUv);
                vec3 base = texel.rgb * uColor;
                float a = texel.a * uAlpha;
                if (a < 0.08) discard;
                vec3 lit;
                if (uUseLighting > 0.5) {
                    vec3 n = normalize(vNormal + vec3(0.0, 0.0001, 0.0));
                    vec3 sunDir = normalize(vec3(0.45, 0.85, -0.55));
                    float ndl = max(dot(n, sunDir), 0.0);
                    float hemi = n.y * 0.5 + 0.5;
                    vec3 ambient = mix(vec3(0.55, 0.52, 0.72), vec3(0.95, 0.98, 1.0), hemi) * 0.62;
                    vec3 diffuse = vec3(1.0, 0.97, 0.90) * (smoothstep(0.08, 0.55, ndl) * 0.52);
                    vec3 viewDir = normalize(vec3(0.0, 0.25, -1.0));
                    vec3 halfV = normalize(sunDir + viewDir);
                    float spec = pow(max(dot(n, halfV), 0.0001), 18.0) * 0.24;
                    float rim = pow(max(1.0 - max(dot(n, viewDir), 0.0), 0.0001), 3.0) * 0.14;
                    lit = base * (ambient + diffuse) + vec3(spec) + vec3(0.85, 0.95, 1.0) * rim;
                } else {
                    lit = base;
                }
                float fogF = clamp((vDist - 55.0) / 150.0, 0.0, 0.78);
                vec3 finalRgb = mix(lit, uFogColor, fogF);
                gl_FragColor = vec4(finalRgb, a);
            }
        """
    }
}
