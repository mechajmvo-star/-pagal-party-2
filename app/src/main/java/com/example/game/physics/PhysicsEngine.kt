package com.example.game.physics

import com.example.game.data.GameCatalog
import com.example.game.model.*
import kotlin.math.*
import kotlin.random.Random

class PlatformRuntime(val def: PlatformDef) {
    var x = def.x
    var y = def.y
    var z = def.z
    var prevX = def.x
    var prevY = def.y
    var prevZ = def.z
    var vy = 0f
    var triggered = false
    var timer = 0f
    var active = true
    var bounceCompress = 0f
}

interface PhysicsEventListener {
    fun onSound(event: SoundEvent)
    fun onVoiceTrigger(trigger: VoiceTrigger, isLocalPlayer: Boolean, character: RagdollCharacter)
    fun onCheckpointReached(index: Int)
    fun onMatchFinished(winner: RagdollCharacter?, timedOut: Boolean)
    fun onPlayerJump()
    fun onPlayerKnockdown()
    fun onPlayerRagdollHit()
}

enum class SoundEvent {
    JUMP, DIVE, BOUNCE, HAMMER_HIT, BUMP, FALL, SPLASH, FOOTSTEP, CHECKPOINT, COUNTDOWN, GO, VICTORY, COIN, GRAB
}

class PhysicsEngine(private val listener: PhysicsEventListener) {

    val lock = Any()

    @Volatile var level: LevelDef? = null
        private set
    val platforms = mutableListOf<PlatformRuntime>()
    val characters = mutableListOf<RagdollCharacter>()
    val particles = mutableListOf<ParticleEffect>()

    @Volatile var phase = GamePhase.IDLE
    var worldTime = 0f
    var matchTime = 0f
    var countdownTimer = 3.2f
    var lastCountdownInt = 4
    private var matchFinishedFired = false

    var redScore = 0
    var blueScore = 0
    var crownCaptured = false
    @Volatile var aiDifficulty = AiDifficulty.MEDIUM
    @Volatile var isPractice = false
    @Volatile var isMultiplayer = false
    @Volatile var obstacleSyncOffset = 0f
    var checkpointFlashTimer = 0f
    var screenShake = 0f

    // Player input
    @Volatile var inputMoveX = 0f
    @Volatile var inputMoveZ = 0f
    @Volatile var cameraYawRad = 0f
    @Volatile private var jumpQueued = false
    @Volatile private var diveQueued = false
    @Volatile var grabHeld = false
    private var coyoteTimer = 0f
    private var footstepTimer = 0f

    fun setupMatch(
        levelDef: LevelDef,
        localName: String,
        localCustom: PlayerCustomization,
        difficulty: AiDifficulty,
        practice: Boolean,
        multiplayerPeers: List<LanPeerState> = emptyList(),
        localPeerId: String? = null
    ) = synchronized(lock) {
        level = levelDef
        aiDifficulty = difficulty
        isPractice = practice
        isMultiplayer = multiplayerPeers.isNotEmpty()
        worldTime = 0f
        matchTime = 0f
        countdownTimer = 3.1f
        lastCountdownInt = 4
        matchFinishedFired = false
        jumpQueued = false
        diveQueued = false
        grabHeld = false
        inputMoveX = 0f
        inputMoveZ = 0f
        coyoteTimer = 0f
        footstepTimer = 0f
        redScore = 0
        blueScore = 0
        crownCaptured = false
        checkpointFlashTimer = 0f
        screenShake = 0f
        particles.clear()

        platforms.clear()
        levelDef.platforms.forEach { platforms.add(PlatformRuntime(it)) }

        characters.clear()
        val localArch = GameCatalog.characterById(localCustom.characterId)
        val localChar = RagdollCharacter(
            index = 0,
            name = localName,
            isLocalPlayer = true,
            isRemotePeer = false,
            peerId = localPeerId,
            archetype = localArch,
            customization = localCustom,
            team = 0
        )
        localChar.reset(levelDef.spawnX, levelDef.spawnY, levelDef.spawnZ)
        characters.add(localChar)

        if (isMultiplayer) {
            multiplayerPeers.filter { it.id != localPeerId }.take(15).forEachIndexed { idx, peer ->
                val arch = GameCatalog.characterById(peer.characterId)
                val pc = PlayerCustomization(
                    characterId = peer.characterId,
                    bodyColorHex = peer.colorHex
                )
                val rc = RagdollCharacter(
                    index = idx + 1,
                    name = peer.name,
                    isLocalPlayer = false,
                    isRemotePeer = true,
                    peerId = peer.id,
                    archetype = arch,
                    customization = pc,
                    team = (idx + 1) % 2
                )
                val sx = if (levelDef.mode == GameMode.LAST_MAN_STANDING) {
                    val ang = ((idx + 1).toFloat() / 16f) * Math.PI.toFloat() * 2f
                    cos(ang) * 5.2f
                } else {
                    levelDef.spawnX + (((idx + 1) % 4) - 1.5f) * 2.2f
                }
                val sz = if (levelDef.mode == GameMode.LAST_MAN_STANDING) {
                    val ang = ((idx + 1).toFloat() / 16f) * Math.PI.toFloat() * 2f
                    sin(ang) * 5.2f
                } else {
                    levelDef.spawnZ - ((idx + 1) / 4) * 2.2f
                }
                rc.reset(sx, levelDef.spawnY, sz)
                characters.add(rc)
            }
        } else if (!practice) {
            val botCount = if (levelDef.mode == GameMode.TEAM_BATTLE) 15 else 11
            val shuffledNames = GameCatalog.botNames.shuffled()
            for (i in 0 until botCount) {
                val arch = GameCatalog.characters[(i + 1) % GameCatalog.characters.size]
                val botColor = GameCatalog.colorSwatches[(i * 3 + 2) % GameCatalog.colorSwatches.size]
                val hat = if (i % 3 == 0) HatType.entries[(i % (HatType.entries.size - 1)) + 1] else HatType.NONE
                val glasses = if (i % 4 == 0) GlassesType.entries[(i % (GlassesType.entries.size - 1)) + 1] else GlassesType.NONE
                val custom = PlayerCustomization(arch.id, botColor, OutfitType.entries[i % OutfitType.entries.size], hat, glasses, AccessoryType.NONE)
                val personality = BotPersonality.entries[i % BotPersonality.entries.size]
                val bot = RagdollCharacter(
                    index = i + 1,
                    name = shuffledNames[i % shuffledNames.size],
                    isLocalPlayer = false,
                    archetype = arch,
                    customization = custom,
                    team = if (levelDef.mode == GameMode.TEAM_BATTLE) (if (i < 7) 0 else 1) else (i % 2),
                    personality = personality
                )
                val col = ((i + 1) % 4) - 1.5f
                val row = ((i + 1) / 4)
                val sx = when (levelDef.mode) {
                    GameMode.TEAM_BATTLE -> if (bot.team == 0) -8.5f + (i % 3) * 2.0f else 8.5f - (i % 3) * 2.0f
                    GameMode.LAST_MAN_STANDING -> cos(((i + 1).toFloat() / (botCount + 1)) * Math.PI.toFloat() * 2f) * 5.2f
                    else -> levelDef.spawnX + col * 2.3f
                }
                val sz = when (levelDef.mode) {
                    GameMode.TEAM_BATTLE -> ((i % 4) - 1.5f) * 3.0f
                    GameMode.LAST_MAN_STANDING -> sin(((i + 1).toFloat() / (botCount + 1)) * Math.PI.toFloat() * 2f) * 5.2f
                    else -> levelDef.spawnZ - row * 2.2f
                }
                bot.reset(sx, levelDef.spawnY, sz)
                characters.add(bot)
            }
        }
        phase = GamePhase.COUNTDOWN
    }

    fun queueJump() { jumpQueued = true }
    fun queueDive() { diveQueued = true }

    fun triggerLocalTaunt() = synchronized(lock) {
        val p = characters.firstOrNull() ?: return@synchronized
        listener.onVoiceTrigger(VoiceTrigger.TAUNT, true, p)
        spawnBurst(p.x, p.y + 1.8f, p.z, 0xFFFFD600, 10)
    }

    fun applyRemotePeerState(peer: LanPeerState) = synchronized(lock) {
        val c = characters.firstOrNull { it.peerId == peer.id } ?: return@synchronized
        c.netTargetX = peer.x
        c.netTargetY = peer.y
        c.netTargetZ = peer.z
        c.netTargetYaw = peer.yaw
        c.vx = peer.vx
        c.vy = peer.vy
        c.vz = peer.vz
        c.netAnimState = peer.animState
        if (peer.finishTime > 0f && c.finishTimeSec < 0f) {
            c.finishTimeSec = peer.finishTime
            c.state = RagdollState.FINISHED
        }
    }

    fun step(dt: Float) = synchronized(lock) {
        val lvl = level ?: return@synchronized
        val clampedDt = dt.coerceIn(0f, 0.05f)
        worldTime += clampedDt
        if (checkpointFlashTimer > 0f) checkpointFlashTimer -= clampedDt
        if (screenShake > 0f) screenShake = (screenShake - clampedDt * 4f).coerceAtLeast(0f)

        updateParticles(clampedDt)

        if (phase == GamePhase.PAUSED || phase == GamePhase.IDLE) return

        // Update moving platforms & disappearing timers
        updatePlatforms(clampedDt)

        if (phase == GamePhase.COUNTDOWN) {
            countdownTimer -= clampedDt
            val cInt = ceil(countdownTimer).toInt().coerceAtLeast(0)
            if (cInt != lastCountdownInt && cInt > 0) {
                lastCountdownInt = cInt
                listener.onSound(SoundEvent.COUNTDOWN)
            }
            characters.forEach { it.updateLimbsAndSquash(clampedDt, worldTime) }
            if (countdownTimer <= 0f) {
                phase = GamePhase.PLAYING
                listener.onSound(SoundEvent.GO)
            }
            return
        }

        if (phase == GamePhase.FINISHED) {
            characters.forEach { it.updateLimbsAndSquash(clampedDt, worldTime) }
            return
        }

        matchTime += clampedDt

        // Update each character
        for (c in characters) {
            if (c.state == RagdollState.ELIMINATED) continue
            if (c.isRemotePeer) {
                c.x += (c.netTargetX - c.x) * min(1f, clampedDt * 14f)
                c.y += (c.netTargetY - c.y) * min(1f, clampedDt * 14f)
                c.z += (c.netTargetZ - c.z) * min(1f, clampedDt * 14f)
                c.yaw = c.netTargetYaw
                c.state = when (c.netAnimState) {
                    3 -> RagdollState.RAGDOLL
                    4 -> RagdollState.FINISHED
                    else -> RagdollState.ACTIVE
                }
                c.grounded = c.netAnimState == 0
                c.updateLimbsAndSquash(clampedDt, worldTime)
                continue
            }

            if (c.state == RagdollState.FINISHED || c.state == RagdollState.DANCING) {
                c.updateLimbsAndSquash(clampedDt, worldTime)
                continue
            }

            c.survivalTimeSec = matchTime
            stepCharacterPhysics(c, lvl, clampedDt)
            stepObstacleCollisions(c, lvl, clampedDt)
            stepCheckpointsAndGoal(c, lvl)
            c.updateLimbsAndSquash(clampedDt, worldTime)
        }

        // Player-to-player pushing & grabbing!
        stepCharacterVsCharacter(lvl, clampedDt)

        // Check match end conditions
        evaluateMatchEnd(lvl)
    }

    private fun updatePlatforms(dt: Float) {
        val syncT = worldTime + obstacleSyncOffset
        for (p in platforms) {
            p.prevX = p.x; p.prevY = p.y; p.prevZ = p.z
            if (p.bounceCompress > 0f) p.bounceCompress = (p.bounceCompress - dt * 5f).coerceAtLeast(0f)

            val d = p.def
            if (d.moveAmpX != 0f || d.moveAmpY != 0f || d.moveAmpZ != 0f) {
                val s = sin(syncT * d.moveSpeed + d.movePhase)
                p.x = d.x + d.moveAmpX * s
                p.y = d.y + d.moveAmpY * s
                p.z = d.z + d.moveAmpZ * s
            }
            if (d.surface == SurfaceType.DISAPPEARING) {
                if (p.triggered) {
                    p.timer += dt
                    if (p.timer > 0.72f && p.active) {
                        p.active = false
                        spawnBurst(p.x, p.y + 0.3f, p.z, d.color, 7)
                    }
                    if (p.timer > 4.2f && level?.mode != GameMode.LAST_MAN_STANDING) {
                        p.active = true
                        p.triggered = false
                        p.timer = 0f
                    }
                }
            } else if (d.surface == SurfaceType.FALLING) {
                if (p.triggered) {
                    p.timer += dt
                    if (p.timer > 0.6f) {
                        p.vy -= 18f * dt
                        p.y += p.vy * dt
                    }
                    if (p.timer > 4.8f) {
                        p.y = d.y
                        p.vy = 0f
                        p.triggered = false
                        p.timer = 0f
                    }
                }
            }
        }
    }

    private fun stepCharacterPhysics(c: RagdollCharacter, lvl: LevelDef, dt: Float) {
        // State timers
        if (c.state == RagdollState.STUMBLE) {
            c.stateTimer -= dt
            if (c.stateTimer <= 0f) c.state = RagdollState.ACTIVE
        } else if (c.state == RagdollState.RAGDOLL) {
            c.stateTimer -= dt
            if (c.stateTimer <= 0f && c.grounded) {
                c.state = RagdollState.RECOVERING
                c.stateTimer = 0.42f
                c.bodySpin = 0f
            }
        } else if (c.state == RagdollState.RECOVERING) {
            c.stateTimer -= dt
            if (c.stateTimer <= 0f) {
                c.state = RagdollState.ACTIVE
                c.expression = c.archetype.defaultFace
                spawnBurst(c.x, c.y, c.z, 0xFFFFFFFF, 5)
            }
        }

        // Control input (local player or AI)
        var moveX = 0f
        var moveZ = 0f
        var wantsJump = false
        var wantsDive = false
        c.grabActive = false

        if (c.isLocalPlayer) {
            if (c.grounded) coyoteTimer = 0.14f else coyoteTimer -= dt
            val mag = sqrt(inputMoveX * inputMoveX + inputMoveZ * inputMoveZ).coerceAtMost(1f)
            if (mag > 0.08f) {
                val sinC = sin(cameraYawRad)
                val cosC = cos(cameraYawRad)
                // Screen right = (cosC, -sinC), forward = (sinC, cosC)
                moveX = (inputMoveX * cosC + inputMoveZ * sinC)
                moveZ = (-inputMoveX * sinC + inputMoveZ * cosC)
            }
            wantsJump = jumpQueued
            jumpQueued = false
            wantsDive = diveQueued
            diveQueued = false
            c.grabActive = grabHeld
        } else {
            val ai = computeAiInput(c, lvl, dt)
            moveX = ai.first
            moveZ = ai.second
            wantsJump = ai.third
        }

        // Surface friction & movement
        val isIce = c.currentSurface == SurfaceType.ICE || c.currentSurface == SurfaceType.SLIDE
        val accel = when {
            c.state == RagdollState.RAGDOLL -> 3.0f
            c.state == RagdollState.RECOVERING -> 0f
            isIce -> 12f
            !c.grounded -> 22f
            else -> 44f
        }
        val maxSpeed = (if (c.isLocalPlayer) 10.6f else 10.0f * aiDifficulty.speedMul) * c.archetype.speedBonus
        val friction = when {
            c.state == RagdollState.RAGDOLL && c.grounded -> if (isIce) 0.985f else 0.91f
            isIce -> 0.982f
            !c.grounded -> 0.985f
            else -> 0.84f
        }

        if (c.state == RagdollState.ACTIVE || c.state == RagdollState.STUMBLE) {
            c.vx += moveX * accel * dt
            c.vz += moveZ * accel * dt
            val hs = sqrt(c.vx * c.vx + c.vz * c.vz)
            if (hs > maxSpeed && c.state == RagdollState.ACTIVE && c.grounded && !isIce) {
                val scale = maxSpeed / hs
                c.vx = c.vx * 0.85f + c.vx * scale * 0.15f
                c.vz = c.vz * 0.85f + c.vz * scale * 0.15f
            }
            if (abs(moveX) > 0.08f || abs(moveZ) > 0.08f) {
                val targetYaw = atan2(moveX, moveZ)
                var diff = (targetYaw - c.yaw) % (Math.PI.toFloat() * 2f)
                if (diff > Math.PI.toFloat()) diff -= Math.PI.toFloat() * 2f
                if (diff < -Math.PI.toFloat()) diff += Math.PI.toFloat() * 2f
                c.yaw += diff * min(1f, dt * 13f)
            }
        }

        // Jump
        val canJump = if (c.isLocalPlayer) coyoteTimer > 0f else c.grounded
        if (wantsJump && canJump && c.state == RagdollState.ACTIVE) {
            c.vy = 11.8f * c.archetype.jumpBonus
            c.grounded = false
            coyoteTimer = 0f
            c.squashY = 1.28f
            c.squashXZ = 0.80f
            c.jumps++
            spawnBurst(c.x, c.y, c.z, 0xFFFFFFFF, 5)
            if (c.isLocalPlayer) {
                listener.onSound(SoundEvent.JUMP)
                listener.onPlayerJump()
            }
        }

        // Dive lunge!
        if (wantsDive && c.diveCooldown <= 0f && c.state == RagdollState.ACTIVE) {
            val dx = sin(c.yaw)
            val dz = cos(c.yaw)
            c.vx += dx * 9.5f
            c.vz += dz * 9.5f
            c.vy = max(c.vy, 5.4f)
            c.grounded = false
            c.diveCooldown = 1.0f
            c.state = RagdollState.RAGDOLL
            c.stateTimer = 0.55f
            c.angVelPitch = 280f
            c.squashY = 0.78f
            c.squashXZ = 1.22f
            spawnBurst(c.x, c.y + 0.5f, c.z, 0xFF00E5FF, 8)
            if (c.isLocalPlayer) listener.onSound(SoundEvent.DIVE)
        }

        // Footstep sound
        if (c.isLocalPlayer && c.grounded && c.state == RagdollState.ACTIVE) {
            val sp = sqrt(c.vx * c.vx + c.vz * c.vz)
            if (sp > 2.2f) {
                footstepTimer -= dt
                if (footstepTimer <= 0f) {
                    footstepTimer = (0.42f - sp * 0.015f).coerceAtLeast(0.20f)
                    listener.onSound(SoundEvent.FOOTSTEP)
                }
            }
        }

        // Conveyor / slide push
        when (c.currentSurface) {
            SurfaceType.CONVEYOR_FORWARD -> c.vz += 11.5f * dt
            SurfaceType.CONVEYOR_LEFT -> c.vx -= 11.5f * dt
            SurfaceType.CONVEYOR_RIGHT -> c.vx += 11.5f * dt
            SurfaceType.SLIDE -> c.vz -= 2.2f * dt // fun downhill slope feel
            else -> {}
        }

        // Apply horizontal drag
        val damp = friction.pow(dt * 60f)
        c.vx *= damp
        c.vz *= damp

        // Gravity
        c.vy -= 28f * dt

        // Integrate
        val prevY = c.y
        c.x += c.vx * dt
        c.y += c.vy * dt
        c.z += c.vz * dt

        // Platform collisions
        val wasGrounded = c.grounded
        c.grounded = false
        val charRadius = 0.52f * c.archetype.bodyShape.scaleX

        for (p in platforms) {
            if (!p.active) continue
            val halfW = p.def.w * 0.5f + charRadius * 0.6f
            val halfD = p.def.d * 0.5f + charRadius * 0.6f
            val topY = p.y + p.def.h * 0.5f
            val botY = p.y - p.def.h * 0.5f

            if (c.x in (p.x - halfW)..(p.x + halfW) && c.z in (p.z - halfD)..(p.z + halfD)) {
                if (c.vy <= 0f && prevY >= topY - 0.8f && c.y <= topY + 0.06f) {
                    val impactVy = abs(c.vy)
                    c.y = topY
                    // Carry character with moving platform
                    c.x += (p.x - p.prevX)
                    c.z += (p.z - p.prevZ)
                    c.currentSurface = p.def.surface

                    if (p.def.surface == SurfaceType.BOUNCY) {
                        c.vy = 18.8f
                        c.grounded = false
                        p.bounceCompress = 1f
                        c.squashY = 1.42f
                        c.squashXZ = 0.72f
                        spawnBurst(c.x, topY, c.z, 0xFF8BE834, 10)
                        if (c.isLocalPlayer) listener.onSound(SoundEvent.BOUNCE)
                    } else {
                        if (c.state == RagdollState.RAGDOLL && impactVy > 8f) {
                            // Bouncy ragdoll floor impact!
                            c.vy = impactVy * 0.36f
                            c.squashY = 0.70f
                            c.squashXZ = 1.28f
                            spawnBurst(c.x, topY, c.z, 0xFFFFFFFF, 8)
                            if (c.isLocalPlayer) {
                                listener.onSound(SoundEvent.BUMP)
                                screenShake = 0.4f
                            }
                        } else {
                            if (!wasGrounded && impactVy > 6f) {
                                c.squashY = 0.78f
                                c.squashXZ = 1.18f
                                spawnBurst(c.x, topY, c.z, 0xFFFFFFFF, 4)
                            }
                            c.vy = 0f
                            c.grounded = true
                        }
                    }

                    if (p.def.surface == SurfaceType.DISAPPEARING || p.def.surface == SurfaceType.FALLING) {
                        p.triggered = true
                    }
                    break
                } else if (c.y > botY && c.y < topY - 0.6f) {
                    // Side push out softly
                    val dx = c.x - p.x
                    val dz = c.z - p.z
                    if (abs(dx) / halfW > abs(dz) / halfD) {
                        c.x = p.x + (if (dx >= 0) halfW else -halfW)
                        c.vx = -c.vx * 0.25f
                    } else {
                        c.z = p.z + (if (dz >= 0) halfD else -halfD)
                        c.vz = -c.vz * 0.25f
                    }
                }
            }
        }

        // Fall into water / void!
        if (c.y < -6.5f) {
            spawnBurst(c.x, -4.5f, c.z, 0xFFB3E5FC, 14)
            if (lvl.mode == GameMode.TEAM_BATTLE && c.lastHitterIndex >= 0) {
                characters.firstOrNull { it.index == c.lastHitterIndex }?.let { hitter ->
                    if (hitter.team != c.team) {
                        if (hitter.team == 0) redScore += 15 else blueScore += 15
                    }
                }
                c.lastHitterIndex = -1
            }
            if (lvl.mode == GameMode.LAST_MAN_STANDING || lvl.mode == GameMode.SURVIVAL_CHALLENGE) {
                c.state = RagdollState.ELIMINATED
                if (c.isLocalPlayer) {
                    listener.onSound(SoundEvent.SPLASH)
                    listener.onVoiceTrigger(VoiceTrigger.FALLING, true, c)
                }
            } else {
                // Respawn at last checkpoint with funny Nepali voice line!
                c.x = c.checkpointX + (Random.nextFloat() - 0.5f) * 2.5f
                c.y = c.checkpointY + 2.5f
                c.z = c.checkpointZ + (Random.nextFloat() - 0.5f) * 1.5f
                c.vx = 0f; c.vy = 0f; c.vz = 0f
                c.state = RagdollState.RECOVERING
                c.stateTimer = 0.5f
                c.bodyPitch = 0f; c.bodyRoll = 0f; c.bodySpin = 0f
                if (c.isLocalPlayer) {
                    listener.onSound(SoundEvent.FALL)
                    listener.onVoiceTrigger(VoiceTrigger.FALLING, true, c)
                } else if (Random.nextFloat() < 0.25f) {
                    listener.onVoiceTrigger(VoiceTrigger.FALLING, false, c)
                }
            }
        }
    }

    private fun stepObstacleCollisions(c: RagdollCharacter, lvl: LevelDef, dt: Float) {
        val t = worldTime + obstacleSyncOffset
        val charCenterY = c.y + 0.9f

        for (o in lvl.obstacles) {
            when (o.type) {
                ObstacleType.ROTATING_HAMMER -> {
                    val angle = t * o.speed + o.phase
                    val hx = o.x + sin(angle) * o.radius * 0.72f
                    val hy = o.y + cos(angle) * o.radius * 0.72f
                    val dx = c.x - hx; val dy = charCenterY - hy; val dz = c.z - o.z
                    if (dx * dx + dy * dy + dz * dz < 1.85f * 1.85f) {
                        val tx = cos(angle) * sign(o.speed)
                        val ty = -sin(angle) * sign(o.speed)
                        val ix = tx * o.force
                        val iy = max(9.5f, abs(ty) * o.force * 0.65f)
                        val iz = (c.z - o.z).coerceIn(-1f, 1f) * 6f
                        c.applyImpulse(ix, iy, iz, isBigHit = true)
                        triggerBigHitFx(c, o.color)
                    }
                }
                ObstacleType.SWINGING_BALL -> {
                    val swing = sin(t * o.speed + o.phase) * 1.15f
                    val bx = o.x + sin(swing) * o.length
                    val by = o.y - cos(swing) * o.length
                    val dx = c.x - bx; val dy = charCenterY - by; val dz = c.z - o.z
                    val hitR = o.radius + 0.72f
                    if (dx * dx + dy * dy + dz * dz < hitR * hitR) {
                        val velDir = cos(t * o.speed + o.phase)
                        val ix = (if (velDir >= 0) 1f else -1f) * o.force
                        c.applyImpulse(ix, 10.5f, (c.z - o.z) * 3f, isBigHit = true)
                        triggerBigHitFx(c, o.accentColor)
                    }
                }
                ObstacleType.SPINNING_PLATFORM -> {
                    val dx = c.x - o.x; val dz = c.z - o.z
                    if (dx * dx + dz * dz < o.radius * o.radius && abs(c.y - o.y) < 1.0f && c.grounded) {
                        val tangX = -(c.z - o.z) * o.speed * dt
                        val tangZ = (c.x - o.x) * o.speed * dt
                        c.x += tangX
                        c.z += tangZ
                    }
                }
                ObstacleType.ROTATING_SWEEPER, ObstacleType.SCARECROW_SPINNER -> {
                    val angle = t * o.speed + o.phase
                    val ax = cos(angle)
                    val az = sin(angle)
                    val rx = c.x - o.x
                    val rz = c.z - o.z
                    val proj = rx * ax + rz * az
                    if (abs(proj) < o.radius && abs(charCenterY - o.y) < 1.55f) {
                        val perp = abs(-rx * az + rz * ax)
                        if (perp < 0.92f) {
                            val dir = if (proj >= 0f) sign(o.speed) else -sign(o.speed)
                            val ix = -az * dir * o.force
                            val iz = ax * dir * o.force
                            c.applyImpulse(ix, 9.2f, iz, isBigHit = true)
                            triggerBigHitFx(c, o.color)
                        }
                    }
                }
                ObstacleType.MOVING_WALL -> {
                    val mx = o.x + sin(t * o.speed + o.phase) * o.dirX
                    val halfW = o.radius
                    if (abs(c.z - o.z) < 1.25f && abs(c.x - mx) < halfW + 0.5f && abs(charCenterY - o.y) < 2.2f) {
                        val pushDir = if (c.x >= mx) 1f else -1f
                        c.x = mx + pushDir * (halfW + 0.6f)
                        c.applyImpulse(pushDir * o.force * 0.7f, 4.5f, 0f, isBigHit = false)
                        if (c.isLocalPlayer) listener.onSound(SoundEvent.BUMP)
                    }
                }
                ObstacleType.ROLLING_BALL -> {
                    val cycle = ((t * o.speed * 0.08f + o.phase * 0.2f) % 1f + 1f) % 1f
                    val bz = o.z + o.dirZ * cycle * o.length
                    val dx = c.x - o.x; val dy = charCenterY - o.y; val dz = c.z - bz
                    val hitR = o.radius + 0.72f
                    if (dx * dx + dy * dy + dz * dz < hitR * hitR) {
                        val pushX = dx.let { if (abs(it) < 0.1f) 1f else sign(it) }
                        c.applyImpulse(pushX * o.force * 0.75f, 10f, o.dirZ * o.force * 0.8f, isBigHit = true)
                        triggerBigHitFx(c, o.color)
                    }
                }
                ObstacleType.BOXING_GLOVE -> {
                    val punch = max(0f, sin(t * o.speed + o.phase))
                    val reach = punch * punch * punch * 6.8f
                    val gx = o.x + o.dirX * reach
                    val dx = c.x - gx; val dy = charCenterY - o.y; val dz = c.z - o.z
                    val hitR = o.radius + 0.65f
                    if (dx * dx + dy * dy + dz * dz < hitR * hitR) {
                        c.applyImpulse(o.dirX * o.force, 11.5f, (c.z - o.z) * 4f, isBigHit = true)
                        triggerBigHitFx(c, o.color)
                    }
                }
                else -> {}
            }
        }
    }

    private fun triggerBigHitFx(c: RagdollCharacter, color: Long) {
        spawnBurst(c.x, c.y + 1.0f, c.z, color, 14)
        spawnBurst(c.x, c.y + 1.2f, c.z, 0xFFFFD600, 8)
        if (c.isLocalPlayer) {
            listener.onSound(SoundEvent.HAMMER_HIT)
            listener.onPlayerRagdollHit()
            screenShake = 0.85f
            listener.onVoiceTrigger(VoiceTrigger.HIT, true, c)
        } else if (Random.nextFloat() < 0.18f) {
            listener.onVoiceTrigger(VoiceTrigger.HIT, false, c)
        }
    }

    private fun stepCharacterVsCharacter(lvl: LevelDef, dt: Float) {
        for (i in 0 until characters.size) {
            val a = characters[i]
            if (a.state == RagdollState.ELIMINATED || a.state == RagdollState.FINISHED) continue
            for (j in i + 1 until characters.size) {
                val b = characters[j]
                if (b.state == RagdollState.ELIMINATED || b.state == RagdollState.FINISHED) continue
                val dy = abs(a.y - b.y)
                if (dy > 1.7f) continue
                val dx = b.x - a.x
                val dz = b.z - a.z
                val d = sqrt(dx * dx + dz * dz)
                val minD = 1.08f
                if (d <= minD) {
                    val nx: Float
                    val nz: Float
                    if (d < 0.001f) {
                        val ang = (i * 1.3f + j * 0.7f)
                        nx = cos(ang)
                        nz = sin(ang)
                    } else {
                        nx = dx / d
                        nz = dz / d
                    }
                    val overlap = (minD - d) * 0.5f
                    a.x -= nx * overlap; a.z -= nz * overlap
                    b.x += nx * overlap; b.z += nz * overlap

                    // Push & grab logic!
                    if (a.grabActive && a.grabCooldown <= 0f) {
                        b.applyImpulse(nx * 15f, 6.5f, nz * 15f, isBigHit = true, hitterIdx = a.index)
                        a.grabCooldown = 0.9f
                        a.knockdowns++
                        if (a.isLocalPlayer) {
                            listener.onSound(SoundEvent.GRAB)
                            listener.onPlayerKnockdown()
                            listener.onVoiceTrigger(VoiceTrigger.PUSH, true, a)
                        }
                        if (lvl.mode == GameMode.TEAM_BATTLE) {
                            if (a.team == 0) redScore += 10 else blueScore += 10
                        }
                    } else if (b.grabActive && b.grabCooldown <= 0f) {
                        a.applyImpulse(-nx * 15f, 6.5f, -nz * 15f, isBigHit = true, hitterIdx = b.index)
                        b.grabCooldown = 0.9f
                        b.knockdowns++
                        if (b.isLocalPlayer) {
                            listener.onSound(SoundEvent.GRAB)
                            listener.onPlayerKnockdown()
                            listener.onVoiceTrigger(VoiceTrigger.PUSH, true, b)
                        }
                        if (lvl.mode == GameMode.TEAM_BATTLE) {
                            if (b.team == 0) redScore += 10 else blueScore += 10
                        }
                    } else {
                        // Natural funny bump bounce
                        val rvx = a.vx - b.vx
                        val rvz = a.vz - b.vz
                        val relSpeed = sqrt(rvx * rvx + rvz * rvz)
                        val impulse = (relSpeed * 0.45f + 2.2f).coerceAtMost(9.5f)
                        a.vx -= nx * impulse * dt * 16f
                        a.vz -= nz * impulse * dt * 16f
                        b.vx += nx * impulse * dt * 16f
                        b.vz += nz * impulse * dt * 16f
                        if (relSpeed > 6.5f && (a.isLocalPlayer || b.isLocalPlayer)) {
                            listener.onSound(SoundEvent.BUMP)
                        }
                    }
                }
            }
        }
    }

    private fun stepCheckpointsAndGoal(c: RagdollCharacter, lvl: LevelDef) {
        // Checkpoints
        for (cp in lvl.checkpoints) {
            if (cp.index > c.checkpointIndex && abs(c.z - cp.z) < 4.0f && abs(c.x - cp.x) < cp.width * 0.7f && c.y > cp.y - 2f) {
                c.checkpointIndex = cp.index
                c.checkpointX = cp.x
                c.checkpointY = cp.y + 1.2f
                c.checkpointZ = cp.z
                if (c.isLocalPlayer) {
                    checkpointFlashTimer = 1.4f
                    listener.onSound(SoundEvent.CHECKPOINT)
                    listener.onCheckpointReached(cp.index)
                    spawnBurst(c.x, c.y + 1.2f, c.z, 0xFF00E676, 16)
                }
            }
        }

        // Progress score for live ranking
        c.progressScore = when (lvl.mode) {
            GameMode.CRAZY_RACE, GameMode.CROWN_CHALLENGE -> c.z
            GameMode.LAST_MAN_STANDING, GameMode.SURVIVAL_CHALLENGE -> c.survivalTimeSec * 10f + c.y
            GameMode.TEAM_BATTLE -> (if (c.team == 0) redScore else blueScore).toFloat() + c.knockdowns * 5f
        }

        // Goal / Crown Finish!
        if (lvl.mode == GameMode.CRAZY_RACE || lvl.mode == GameMode.CROWN_CHALLENGE) {
            val reached = c.z >= lvl.finishZ - 2.5f && c.y >= lvl.finishY - 2.5f
            if (reached && c.finishTimeSec < 0f) {
                c.finishTimeSec = matchTime
                c.state = RagdollState.FINISHED
                if (lvl.mode == GameMode.CROWN_CHALLENGE && !crownCaptured) {
                    crownCaptured = true
                    c.crownHolder = true
                }
                spawnBurst(c.x, c.y + 2f, c.z, 0xFFFFD600, 28)
                spawnBurst(c.x, c.y + 2f, c.z, 0xFFFF2E93, 24)
                if (c.isLocalPlayer) {
                    listener.onVoiceTrigger(VoiceTrigger.WIN, true, c)
                    listener.onSound(SoundEvent.VICTORY)
                    finishMatch(c, false)
                } else if (lvl.mode == GameMode.CROWN_CHALLENGE) {
                    finishMatch(c, false)
                }
            }
        }
    }

    private fun finishMatch(winner: RagdollCharacter?, timedOut: Boolean) {
        if (matchFinishedFired) return
        matchFinishedFired = true
        phase = GamePhase.FINISHED
        listener.onMatchFinished(winner, timedOut)
    }

    private fun evaluateMatchEnd(lvl: LevelDef) {
        if (matchFinishedFired) return
        val local = characters.firstOrNull() ?: return
        val alive = characters.filter { it.state != RagdollState.ELIMINATED }

        if (matchTime >= lvl.timeLimitSec) {
            val winner = when (lvl.mode) {
                GameMode.TEAM_BATTLE -> alive.maxByOrNull { if (it.team == 0) redScore else blueScore }
                else -> alive.maxByOrNull { it.progressScore }
            }
            finishMatch(winner, true)
            return
        }

        if (lvl.mode == GameMode.LAST_MAN_STANDING || lvl.mode == GameMode.SURVIVAL_CHALLENGE) {
            if (!isPractice && (alive.size <= 1 || local.state == RagdollState.ELIMINATED)) {
                val winner = alive.firstOrNull()
                if (winner?.isLocalPlayer == true) listener.onSound(SoundEvent.VICTORY)
                finishMatch(winner, false)
            } else if (isPractice && local.state == RagdollState.ELIMINATED) {
                finishMatch(null, false)
            }
        }
    }

    private fun computeAiInput(c: RagdollCharacter, lvl: LevelDef, dt: Float): Triple<Float, Float, Boolean> {
        c.aiDecisionTimer -= dt
        c.aiJumpTimer -= dt
        if (c.state != RagdollState.ACTIVE) return Triple(0f, 0f, false)

        var tx = 0f
        var tz = 1f
        var jump = false

        when (lvl.mode) {
            GameMode.CRAZY_RACE, GameMode.CROWN_CHALLENGE -> {
                if (c.aiDecisionTimer <= 0f) {
                    c.aiDecisionTimer = 0.55f + Random.nextFloat() * 0.5f
                    c.aiTargetX = c.aiStrafeBias + sin(worldTime * 0.8f + c.index) * 2.2f
                }
                val dx = (c.aiTargetX - c.x).coerceIn(-1f, 1f)
                tx = dx * 0.65f
                tz = 1f
                // Jump over gaps or sweepers
                if (c.grounded && c.aiJumpTimer <= 0f) {
                    val hasAhead = platforms.any { p ->
                        p.active && abs(c.x - p.x) < p.def.w * 0.5f && (c.z + 2.4f) in (p.z - p.def.d * 0.5f)..(p.z + p.def.d * 0.5f)
                    }
                    if (!hasAhead || (c.personality == BotPersonality.JUMPER && Random.nextFloat() < 0.08f)) {
                        jump = true
                        c.aiJumpTimer = 0.7f
                    }
                }
            }
            GameMode.LAST_MAN_STANDING, GameMode.SURVIVAL_CHALLENGE, GameMode.TEAM_BATTLE -> {
                // Seek nearest safe platform or rival to bump
                val target = if (lvl.mode == GameMode.TEAM_BATTLE) {
                    characters.firstOrNull { it.team != c.team && it.state == RagdollState.ACTIVE }?.let { it.x to it.z }
                } else {
                    platforms.filter { it.active && it.y <= c.y + 1.0f && it.y >= c.y - 3.0f }
                        .minByOrNull {
                            val px = it.x - c.x
                            val pz = it.z - c.z
                            px * px + pz * pz
                        }?.let { it.x to it.z }
                }
                val dx = (target?.first ?: 0f) - c.x
                val dz = (target?.second ?: 0f) - c.z
                val len = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
                tx = dx / len
                tz = dz / len
                if (len < 2.2f && Random.nextFloat() < aiDifficulty.pushChance * (if (c.personality == BotPersonality.PUSHER) 0.14f else 0.06f)) {
                    c.grabActive = true
                }
                if (c.grounded && c.aiJumpTimer <= 0f && Random.nextFloat() < 0.05f) {
                    jump = true
                    c.aiJumpTimer = 1.0f
                }
            }
        }
        val mag = sqrt(tx * tx + tz * tz).coerceAtLeast(1f)
        return Triple(tx / mag, tz / mag, jump)
    }

    fun spawnBurst(x: Float, y: Float, z: Float, colorHex: Long, count: Int) = synchronized(lock) {
        if (particles.size > 140) return@synchronized
        for (i in 0 until count) {
            val ang = Random.nextFloat() * Math.PI.toFloat() * 2f
            val spd = 2.5f + Random.nextFloat() * 6.5f
            particles.add(
                ParticleEffect(
                    x = x,
                    y = y,
                    z = z,
                    vx = cos(ang) * spd,
                    vy = 3.0f + Random.nextFloat() * 6.0f,
                    vz = sin(ang) * spd,
                    size = 0.22f + Random.nextFloat() * 0.22f,
                    colorHex = colorHex,
                    life = 0.55f + Random.nextFloat() * 0.45f,
                    maxLife = 1.0f
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) {
                it.remove()
                continue
            }
            p.vy += p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
        }
    }

    fun getLocalRank(): Int = synchronized(lock) {
        val local = characters.firstOrNull() ?: return@synchronized 1
        characters.count {
            (it.finishTimeSec > 0f && (local.finishTimeSec < 0f || it.finishTimeSec < local.finishTimeSec)) ||
                (it.finishTimeSec < 0f && local.finishTimeSec < 0f && it.progressScore > local.progressScore)
        } + 1
    }
}
