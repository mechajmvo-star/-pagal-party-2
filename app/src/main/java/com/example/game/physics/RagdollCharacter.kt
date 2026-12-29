package com.example.game.physics

import com.example.game.model.*
import kotlin.math.*

enum class RagdollState {
    ACTIVE,
    STUMBLE,
    RAGDOLL,
    RECOVERING,
    DANCING,
    FINISHED,
    ELIMINATED
}

class ParticleEffect(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var size: Float,
    var colorHex: Long,
    var life: Float,
    var maxLife: Float,
    var gravity: Float = -14f
)

class RagdollCharacter(
    val index: Int,
    val name: String,
    val isLocalPlayer: Boolean,
    val isRemotePeer: Boolean = false,
    val peerId: String? = null,
    val archetype: CharacterArchetype,
    var customization: PlayerCustomization,
    val team: Int = 0, // 0 = red, 1 = blue
    val personality: BotPersonality = BotPersonality.SPEEDSTER
) {
    // World body transform
    var x = 0f
    var y = 2f
    var z = 0f
    var vx = 0f
    var vy = 0f
    var vz = 0f
    var yaw = 0f // radians, 0 faces +Z
    var grounded = false
    var currentSurface = SurfaceType.NORMAL

    // Respawn checkpoint
    var checkpointIndex = 0
    var checkpointX = 0f
    var checkpointY = 2.5f
    var checkpointZ = 0f

    // Ragdoll physics state
    var state = RagdollState.ACTIVE
    var stateTimer = 0f
    var ragdollBlend = 0f // 0 = animated upright, 1 = full ragdoll
    var bodyPitch = 0f    // degrees
    var bodyRoll = 0f     // degrees
    var bodySpin = 0f     // extra yaw spin degrees during hit
    var angVelPitch = 0f  // deg/sec
    var angVelRoll = 0f   // deg/sec
    var angVelYaw = 0f    // deg/sec

    // Secondary squash & stretch + walk cycle
    var squashY = 1f
    var squashXZ = 1f
    var walkPhase = 0f
    var diveCooldown = 0f
    var grabActive = false
    var grabCooldown = 0f
    var grabbedByIndex = -1
    var hitImmunity = 0f
    var lastHitterIndex = -1

    // Spring-driven articulated limbs (degrees) for natural animation + floppy ragdoll!
    var leftArmPitch = 0f
    var leftArmRoll = 18f
    var rightArmPitch = 0f
    var rightArmRoll = -18f
    var leftLegPitch = 0f
    var rightLegPitch = 0f
    var leftLegRoll = 0f
    var rightLegRoll = 0f

    var leftArmVelP = 0f
    var rightArmVelP = 0f
    var leftLegVelP = 0f
    var rightLegVelP = 0f
    var headBob = 0f
    var headTilt = 0f

    // Visual expression & Nepali comic speech bubble
    var expression: FaceExpression = archetype.defaultFace
    var speechText: String? = null
    var speechTimer = 0f

    // Match tracking
    var finishTimeSec = -1f
    var survivalTimeSec = 0f
    var knockdowns = 0
    var ragdollHits = 0
    var jumps = 0
    var crownHolder = false
    var progressScore = 0f

    // AI brain fields
    var aiTargetX = 0f
    var aiDecisionTimer = 0f
    var aiJumpTimer = 0f
    var aiStrafeBias = 0f

    // Remote network interpolation targets
    var netTargetX = 0f
    var netTargetY = 2f
    var netTargetZ = 0f
    var netTargetYaw = 0f
    var netAnimState = 0

    fun reset(spawnX: Float, spawnY: Float, spawnZ: Float) {
        x = spawnX; y = spawnY; z = spawnZ
        vx = 0f; vy = 0f; vz = 0f
        yaw = 0f
        grounded = false
        currentSurface = SurfaceType.NORMAL
        checkpointIndex = 0
        checkpointX = spawnX; checkpointY = spawnY + 1.5f; checkpointZ = spawnZ
        state = RagdollState.ACTIVE
        stateTimer = 0f
        ragdollBlend = 0f
        bodyPitch = 0f; bodyRoll = 0f; bodySpin = 0f
        angVelPitch = 0f; angVelRoll = 0f; angVelYaw = 0f
        squashY = 1f; squashXZ = 1f
        diveCooldown = 0f; grabActive = false; grabCooldown = 0f; grabbedByIndex = -1
        hitImmunity = 0f; lastHitterIndex = -1
        finishTimeSec = -1f
        survivalTimeSec = 0f
        knockdowns = 0
        ragdollHits = 0
        jumps = 0
        crownHolder = false
        speechText = null
        speechTimer = 0f
        expression = archetype.defaultFace
        aiStrafeBias = ((index % 5) - 2) * 1.15f
    }

    fun applyImpulse(ix: Float, iy: Float, iz: Float, isBigHit: Boolean, hitterIdx: Int = -1) {
        if (hitImmunity > 0f && !isBigHit) return
        vx += ix
        vy += iy
        vz += iz
        if (hitterIdx >= 0 && hitterIdx != index) lastHitterIndex = hitterIdx
        val speed = sqrt(ix * ix + iy * iy + iz * iz)
        if (isBigHit || speed > 10.5f) {
            state = RagdollState.RAGDOLL
            stateTimer = (0.75f + (speed / 28f)).coerceIn(0.85f, 1.85f)
            grounded = false
            hitImmunity = 0.42f
            ragdollHits++
            // Natural directional tumble based on hit vector!
            angVelPitch = (-iz * 26f).coerceIn(-560f, 560f)
            angVelRoll = (ix * 26f).coerceIn(-560f, 560f)
            angVelYaw = ((if (index % 2 == 0) 1f else -1f) * speed * 14f).coerceIn(-380f, 380f)
            // Kick limbs outward like a true cartoon ragdoll
            leftArmVelP = (Math.random().toFloat() - 0.5f) * 900f
            rightArmVelP = (Math.random().toFloat() - 0.5f) * 900f
            leftLegVelP = (Math.random().toFloat() - 0.5f) * 760f
            rightLegVelP = (Math.random().toFloat() - 0.5f) * 760f
            squashY = 0.72f
            squashXZ = 1.24f
            expression = FaceExpression.HURT
        } else if (speed > 4.2f && state == RagdollState.ACTIVE) {
            state = RagdollState.STUMBLE
            stateTimer = 0.42f
            angVelPitch = -iz * 14f
            angVelRoll = ix * 14f
            expression = FaceExpression.SURPRISED
        }
    }

    fun sayLine(text: String, duration: Float = 2.4f) {
        speechText = text
        speechTimer = duration
    }

    fun updateLimbsAndSquash(dt: Float, time: Float) {
        if (speechTimer > 0f) {
            speechTimer -= dt
            if (speechTimer <= 0f) speechText = null
        }
        if (diveCooldown > 0f) diveCooldown -= dt
        if (grabCooldown > 0f) grabCooldown -= dt
        if (hitImmunity > 0f) hitImmunity -= dt

        // Smooth squash recovery
        squashY += (1f - squashY) * min(1f, dt * 11f)
        squashXZ += (1f - squashXZ) * min(1f, dt * 11f)

        val horizSpeed = sqrt(vx * vx + vz * vz)

        when (state) {
            RagdollState.ACTIVE -> {
                ragdollBlend += (0f - ragdollBlend) * min(1f, dt * 12f)
                bodyPitch += ((horizSpeed * 1.45f).coerceIn(0f, 18f) - bodyPitch) * min(1f, dt * 10f)
                bodyRoll += (0f - bodyRoll) * min(1f, dt * 10f)
                bodySpin += (0f - bodySpin) * min(1f, dt * 10f)

                if (grounded && horizSpeed > 0.6f) {
                    walkPhase += dt * (4.2f + horizSpeed * 1.15f)
                    val s = sin(walkPhase)
                    leftLegPitch = s * 44f
                    rightLegPitch = -s * 44f
                    leftLegRoll = 0f
                    rightLegRoll = 0f
                    if (grabActive) {
                        leftArmPitch = -82f; rightArmPitch = -82f
                        leftArmRoll = 8f; rightArmRoll = -8f
                    } else {
                        leftArmPitch = -s * 48f
                        rightArmPitch = s * 48f
                        leftArmRoll = 20f + abs(s) * 14f
                        rightArmRoll = -20f - abs(s) * 14f
                    }
                    headBob = abs(s) * 0.09f
                    headTilt = sin(walkPhase * 0.5f) * 5f
                } else if (!grounded) {
                    // Funny jumping / falling arm flail
                    walkPhase += dt * 9f
                    val flail = sin(walkPhase) * 26f
                    if (vy < -3f) {
                        leftArmPitch = -138f + flail
                        rightArmPitch = -138f - flail
                        leftArmRoll = 36f
                        rightArmRoll = -36f
                        leftLegPitch = 28f + flail * 0.5f
                        rightLegPitch = -22f - flail * 0.5f
                        expression = FaceExpression.SURPRISED
                    } else {
                        leftArmPitch = -105f
                        rightArmPitch = -105f
                        leftArmRoll = 28f
                        rightArmRoll = -28f
                        leftLegPitch = -18f
                        rightLegPitch = 22f
                    }
                    headBob = 0f
                    headTilt = 0f
                } else {
                    // Cute breathing idle wave
                    walkPhase += dt * 3.0f
                    val b = sin(walkPhase)
                    leftLegPitch *= (1f - min(1f, dt * 10f))
                    rightLegPitch *= (1f - min(1f, dt * 10f))
                    leftLegRoll = 0f; rightLegRoll = 0f
                    if (grabActive) {
                        leftArmPitch = -82f; rightArmPitch = -82f
                        leftArmRoll = 6f; rightArmRoll = -6f
                    } else {
                        leftArmPitch = b * 8f
                        rightArmPitch = -b * 8f
                        leftArmRoll = 22f + b * 6f
                        rightArmRoll = -22f - b * 6f
                    }
                    headBob = b * 0.03f
                    headTilt = sin(time * 1.4f + index) * 4f
                    if (expression == FaceExpression.SURPRISED || expression == FaceExpression.HURT || expression == FaceExpression.DIZZY) {
                        expression = archetype.defaultFace
                    }
                }
            }
            RagdollState.STUMBLE -> {
                ragdollBlend += (0.45f - ragdollBlend) * min(1f, dt * 10f)
                bodyPitch = (bodyPitch + angVelPitch * dt).coerceIn(-46f, 46f)
                bodyRoll = (bodyRoll + angVelRoll * dt).coerceIn(-42f, 42f)
                val dampStumble = (1f - dt * 4f).coerceAtLeast(0f)
                angVelPitch *= dampStumble
                angVelRoll *= dampStumble
                walkPhase += dt * 18f
                leftArmPitch = -110f + sin(walkPhase) * 55f
                rightArmPitch = -110f - sin(walkPhase) * 55f
                leftArmRoll = 42f; rightArmRoll = -42f
                leftLegPitch = sin(walkPhase * 1.2f) * 38f
                rightLegPitch = -sin(walkPhase * 1.2f) * 38f
            }
            RagdollState.RAGDOLL -> {
                ragdollBlend += (1f - ragdollBlend) * min(1f, dt * 14f)
                // Full-body angular momentum tumble with air drag & ground damping
                bodyPitch += angVelPitch * dt
                bodyRoll += angVelRoll * dt
                bodySpin += angVelYaw * dt
                val drag = if (grounded) 0.90f else 0.98f
                angVelPitch *= drag.pow(dt * 60f)
                angVelRoll *= drag.pow(dt * 60f)
                angVelYaw *= drag.pow(dt * 60f)

                // Spring-pendulum floppy limbs reacting to gravity & body motion!
                val targetWave = sin(time * 15f + index * 2.1f)
                val springK = 28f
                val damp = 4.2f
                leftArmVelP += ((-leftArmPitch - 70f + targetWave * 95f) * springK - leftArmVelP * damp) * dt
                rightArmVelP += ((-rightArmPitch - 70f - targetWave * 95f) * springK - rightArmVelP * damp) * dt
                leftLegVelP += ((-leftLegPitch + targetWave * 70f) * springK - leftLegVelP * damp) * dt
                rightLegVelP += ((-rightLegPitch - targetWave * 70f) * springK - rightLegVelP * damp) * dt

                leftArmPitch = (leftArmPitch + leftArmVelP * dt).coerceIn(-165f, 120f)
                rightArmPitch = (rightArmPitch + rightArmVelP * dt).coerceIn(-165f, 120f)
                leftLegPitch = (leftLegPitch + leftLegVelP * dt).coerceIn(-110f, 110f)
                rightLegPitch = (rightLegPitch + rightLegVelP * dt).coerceIn(-110f, 110f)
                leftArmRoll = 48f + sin(time * 12f + index) * 30f
                rightArmRoll = -48f - sin(time * 12f + index) * 30f
                leftLegRoll = 18f + cos(time * 10f) * 16f
                rightLegRoll = -18f - cos(time * 10f) * 16f
                headTilt = sin(time * 22f + index) * 18f
            }
            RagdollState.RECOVERING -> {
                ragdollBlend += (0f - ragdollBlend) * min(1f, dt * 8f)
                bodyPitch += (0f - bodyPitch) * min(1f, dt * 9f)
                bodyRoll += (0f - bodyRoll) * min(1f, dt * 9f)
                bodySpin += (0f - bodySpin) * min(1f, dt * 9f)
                // Funny push-up wobble!
                val wobble = sin(stateTimer * 18f) * 18f
                leftArmPitch = -55f + wobble
                rightArmPitch = -55f - wobble
                leftArmRoll = 26f
                rightArmRoll = -26f
                leftLegPitch = 15f
                rightLegPitch = -15f
                expression = FaceExpression.DIZZY
            }
            RagdollState.DANCING, RagdollState.FINISHED -> {
                ragdollBlend += (0f - ragdollBlend) * min(1f, dt * 10f)
                walkPhase += dt * 10f
                bodyPitch = sin(walkPhase) * 10f
                bodyRoll = cos(walkPhase * 0.5f) * 12f
                bodySpin += dt * 95f
                leftArmPitch = -140f + sin(walkPhase * 2f) * 32f
                rightArmPitch = -140f - sin(walkPhase * 2f) * 32f
                leftArmRoll = 36f
                rightArmRoll = -36f
                leftLegPitch = sin(walkPhase) * 30f
                rightLegPitch = -sin(walkPhase) * 30f
                headBob = abs(sin(walkPhase)) * 0.14f
                expression = FaceExpression.LAUGH
            }
            RagdollState.ELIMINATED -> {
                // Hidden beneath water
            }
        }
        sanitize()
    }

    private fun sanitize() {
        if (!x.isFinite()) x = checkpointX
        if (!y.isFinite()) y = checkpointY
        if (!z.isFinite()) z = checkpointZ
        if (!vx.isFinite()) vx = 0f else vx = vx.coerceIn(-48f, 48f)
        if (!vy.isFinite()) vy = 0f else vy = vy.coerceIn(-48f, 42f)
        if (!vz.isFinite()) vz = 0f else vz = vz.coerceIn(-48f, 48f)
        if (!yaw.isFinite()) yaw = 0f
        if (!bodyPitch.isFinite()) bodyPitch = 0f
        if (!bodyRoll.isFinite()) bodyRoll = 0f
        if (!bodySpin.isFinite()) bodySpin = 0f
        if (!angVelPitch.isFinite()) angVelPitch = 0f
        if (!angVelRoll.isFinite()) angVelRoll = 0f
        if (!angVelYaw.isFinite()) angVelYaw = 0f
        if (!leftArmPitch.isFinite()) leftArmPitch = 0f
        if (!rightArmPitch.isFinite()) rightArmPitch = 0f
        if (!leftLegPitch.isFinite()) leftLegPitch = 0f
        if (!rightLegPitch.isFinite()) rightLegPitch = 0f
        if (!leftArmVelP.isFinite()) leftArmVelP = 0f
        if (!rightArmVelP.isFinite()) rightArmVelP = 0f
        if (!leftLegVelP.isFinite()) leftLegVelP = 0f
        if (!rightLegVelP.isFinite()) rightLegVelP = 0f
        squashY = if (squashY.isFinite()) squashY.coerceIn(0.55f, 1.65f) else 1f
        squashXZ = if (squashXZ.isFinite()) squashXZ.coerceIn(0.55f, 1.65f) else 1f
    }
}
