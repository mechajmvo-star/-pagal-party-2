package com.example.game.level

import com.example.game.model.*
import kotlin.math.cos
import kotlin.math.sin

object LevelGenerator {

    private val skyCarnival = LevelTheme(
        name = "Sky Carnival",
        skyTop = 0xFF159CF7, skyHorizon = 0xFFA2EEFF, waterColor = 0xFF00B8FF,
        primaryPlatform = 0xFF34E0FF, secondaryPlatform = 0xFFFF59B0, accent = 0xFFFFD600, mountainColor = 0xFF7B8DF2
    )
    private val candyPeaks = LevelTheme(
        name = "Candy Peaks",
        skyTop = 0xFF4285F4, skyHorizon = 0xFFFFC1E3, waterColor = 0xFF29B6F6,
        primaryPlatform = 0xFFFF66B8, secondaryPlatform = 0xFFFFB74D, accent = 0xFF7C4DFF, mountainColor = 0xFFF48FB1
    )
    private val tropicalSplash = LevelTheme(
        name = "Tropical Splash",
        skyTop = 0xFF00B4D8, skyHorizon = 0xFFCAF0F8, waterColor = 0xFF0096C7,
        primaryPlatform = 0xFF8BE834, secondaryPlatform = 0xFFFFD22B, accent = 0xFFFF4081, mountainColor = 0xFF48CAE4
    )
    private val himalayanFreeze = LevelTheme(
        name = "Himalayan Freeze",
        skyTop = 0xFF2875C7, skyHorizon = 0xFFE1F5FE, waterColor = 0xFF00A8E8,
        primaryPlatform = 0xFFB3E5FC, secondaryPlatform = 0xFF7C4DFF, accent = 0xFFFF7A29, mountainColor = 0xFFCFD8DC
    )
    private val sunsetToybox = LevelTheme(
        name = "Sunset Toybox",
        skyTop = 0xFF6A1B9A, skyHorizon = 0xFFFFAB91, waterColor = 0xFF0288D1,
        primaryPlatform = 0xFFFF9100, secondaryPlatform = 0xFF00E5FF, accent = 0xFFFF2E93, mountainColor = 0xFF8E24AA
    )
    private val goldenSummit = LevelTheme(
        name = "Golden Summit",
        skyTop = 0xFF1A237E, skyHorizon = 0xFFFFE082, waterColor = 0xFF0097A7,
        primaryPlatform = 0xFFFFC400, secondaryPlatform = 0xFFFF2E93, accent = 0xFF00E676, mountainColor = 0xFF5C6BC0
    )

    private val themes = listOf(skyCarnival, candyPeaks, tropicalSplash, himalayanFreeze, sunsetToybox, goldenSummit)

    private val levelNames = listOf(
        "Sunny Steps", "Cloudy Hop", "Rainbow Run",
        "Bouncy Meadow", "Glider Decks", "Sliding Planks", "Bridge Sprint",
        "Hammer Time", "Wrecking Way", "Pendulum Pier", "Swing Carnival", "Candy Smash",
        "Ice Glide", "Blink Bridges", "Spinner Alley", "Frosty Tiles", "Vanish Bay", "Slip & Flip",
        "Glove Gauntlet", "Conveyor Chaos", "Scarecrow Ridge", "Triple Trouble", "Turbo Splash", "Boxer Bounce",
        "Sky Fortress", "Extreme Twister", "Himalayan Rush", "Inferno Toybox", "Final Gauntlet", "Pagal Crown Summit"
    )

    fun generate(levelNumber: Int, overrideMode: GameMode? = null): LevelDef {
        val lvl = levelNumber.coerceIn(1, 30)
        val mode = overrideMode ?: GameMode.CRAZY_RACE
        return when (mode) {
            GameMode.LAST_MAN_STANDING -> buildLastManStanding(lvl)
            GameMode.SURVIVAL_CHALLENGE -> buildSurvivalArena(lvl)
            GameMode.TEAM_BATTLE -> buildTeamBattleArena(lvl)
            GameMode.CROWN_CHALLENGE -> buildCrownChallenge(lvl)
            GameMode.CRAZY_RACE -> buildRaceLevel(lvl)
        }
    }

    private fun tierFor(lvl: Int): Pair<String, Int> = when (lvl) {
        in 1..3 -> "Beginner" to 1
        in 4..7 -> "Warmup" to 2
        in 8..12 -> "Hammers" to 3
        in 13..18 -> "Slippery" to 4
        in 19..24 -> "Gauntlet" to 4
        else -> "Extreme" to 5
    }

    private fun buildRaceLevel(lvl: Int): LevelDef {
        val theme = themes[(lvl - 1) / 5]
        val (tierName, rating) = tierFor(lvl)
        val platforms = mutableListOf<PlatformDef>()
        val obstacles = mutableListOf<ObstacleDef>()
        val checkpoints = mutableListOf<CheckpointDef>()
        var pid = 1
        var oid = 1
        val diff = (lvl - 1) / 29f // 0f..1f

        // Start Deck
        platforms.add(
            PlatformDef(pid++, 0f, 0f, 0f, 16f, 1.4f, 14f, SurfaceType.START, theme.primaryPlatform, theme.accent)
        )
        var curZ = 10f
        var curY = 0f

        val segments = 4 + (lvl / 5).coerceAtMost(5)
        for (seg in 0 until segments) {
            val segType = pickSegmentType(lvl, seg)
            when (segType) {
                "SIMPLE_RUN" -> {
                    platforms.add(PlatformDef(pid++, 0f, curY, curZ + 11f, 11f, 1.2f, 20f, SurfaceType.NORMAL, theme.primaryPlatform, theme.secondaryPlatform))
                    curZ += 22f
                }
                "EASY_JUMPS" -> {
                    val count = 3 + if (lvl >= 6) 1 else 0
                    for (i in 0 until count) {
                        val offX = if (i % 2 == 0) -2.2f else 2.2f
                        platforms.add(PlatformDef(pid++, offX * diff.coerceAtLeast(0.4f), curY + i * 0.45f, curZ + 4.5f, 8.2f, 1.2f, 7.2f, SurfaceType.NORMAL, if (i % 2 == 0) theme.primaryPlatform else theme.secondaryPlatform, theme.accent))
                        curZ += 9.8f
                        curY += 0.4f
                    }
                }
                "MOVING_PLATFORMS" -> {
                    val count = 2 + (lvl / 12)
                    for (i in 0 until count) {
                        platforms.add(
                            PlatformDef(
                                pid++, 0f, curY, curZ + 5.5f, 7.5f, 1.1f, 7.5f, SurfaceType.NORMAL,
                                theme.secondaryPlatform, theme.accent,
                                moveAmpX = 3.8f + diff * 2.2f,
                                moveSpeed = 1.0f + diff * 0.9f,
                                movePhase = i * 1.8f
                            )
                        )
                        curZ += 11.2f
                    }
                }
                "HAMMERS" -> {
                    platforms.add(PlatformDef(pid++, 0f, curY, curZ + 14f, 12f, 1.3f, 26f, SurfaceType.NORMAL, theme.primaryPlatform, theme.secondaryPlatform))
                    val count = 2 + (lvl / 10)
                    for (i in 0 until count) {
                        val hz = curZ + 6f + i * (20f / count)
                        obstacles.add(
                            ObstacleDef(
                                oid++, ObstacleType.ROTATING_HAMMER,
                                x = if (i % 2 == 0) -3.4f else 3.4f,
                                y = curY + 2.8f,
                                z = hz,
                                radius = 4.2f,
                                speed = (1.4f + diff * 1.1f) * (if (i % 2 == 0) 1f else -1f),
                                phase = i * 1.2f,
                                force = 22f + diff * 7f,
                                color = 0xFFFF2E93,
                                accentColor = 0xFFFFA726
                            )
                        )
                    }
                    curZ += 28f
                }
                "SWINGING_BALLS" -> {
                    platforms.add(PlatformDef(pid++, 0f, curY, curZ + 12f, 10.5f, 1.3f, 22f, SurfaceType.NORMAL, 0xFFE6AC6C, 0xFF8D5524))
                    for (i in 0..1 + (lvl / 15)) {
                        obstacles.add(
                            ObstacleDef(
                                oid++, ObstacleType.SWINGING_BALL,
                                x = 0f, y = curY + 8.5f, z = curZ + 6f + i * 7.2f,
                                radius = 1.85f,
                                speed = 1.6f + diff * 0.9f,
                                phase = i * 1.9f,
                                force = 21f + diff * 6f,
                                color = 0xFF546E7A,
                                accentColor = 0xFFFF3D57,
                                length = 6.5f
                            )
                        )
                    }
                    curZ += 24f
                }
                "ICE_SLIDE" -> {
                    platforms.add(PlatformDef(pid++, 0f, curY, curZ + 13f, 12f, 1.2f, 24f, SurfaceType.ICE, 0xFFB3F0FF, 0xFFFFFFFF))
                    obstacles.add(
                        ObstacleDef(
                            oid++, ObstacleType.MOVING_WALL,
                            x = 0f, y = curY + 2.0f, z = curZ + 10f,
                            radius = 3.2f, speed = 1.5f + diff * 1.0f, phase = 0f,
                            force = 15f, dirX = 4.2f, color = 0xFFFF4081, accentColor = 0xFFFFD600
                        )
                    )
                    obstacles.add(
                        ObstacleDef(
                            oid++, ObstacleType.MOVING_WALL,
                            x = 0f, y = curY + 2.0f, z = curZ + 18f,
                            radius = 3.2f, speed = 1.7f + diff * 1.0f, phase = 2.6f,
                            force = 15f, dirX = 4.2f, color = 0xFF7C4DFF, accentColor = 0xFF00E5FF
                        )
                    )
                    curZ += 26f
                }
                "DISAPPEARING_BRIDGE" -> {
                    for (r in 0..3) {
                        for (c in -1..1) {
                            platforms.add(
                                PlatformDef(
                                    pid++, c * 4.0f, curY, curZ + 3.2f + r * 4.5f,
                                    3.6f, 0.8f, 4.0f, SurfaceType.DISAPPEARING,
                                    if ((r + c) % 2 == 0) 0xFFFFEB3B else 0xFF76FF03,
                                    0xFFFF2E93
                                )
                            )
                        }
                    }
                    curZ += 20f
                }
                "BOUNCY_PADS" -> {
                    platforms.add(PlatformDef(pid++, 0f, curY, curZ + 4f, 11f, 1.2f, 6f, SurfaceType.BOUNCY, 0xFF8BE834, 0xFFFF52A2))
                    platforms.add(PlatformDef(pid++, -3.2f, curY + 2.4f, curZ + 12f, 6.2f, 1.1f, 6.2f, SurfaceType.BOUNCY, 0xFF8BE834, 0xFFFF52A2))
                    platforms.add(PlatformDef(pid++, 3.2f, curY + 4.4f, curZ + 20f, 6.2f, 1.1f, 6.2f, SurfaceType.BOUNCY, 0xFF8BE834, 0xFFFF52A2))
                    curZ += 26f
                    curY += 4.2f
                }
                "SPINNING_SWEEPERS" -> {
                    platforms.add(PlatformDef(pid++, 0f, curY, curZ + 11f, 13f, 1.2f, 20f, SurfaceType.NORMAL, 0xFF2196F3, 0xFFFF2E93))
                    obstacles.add(
                        ObstacleDef(
                            oid++, ObstacleType.SPINNING_PLATFORM,
                            x = 0f, y = curY + 0.15f, z = curZ + 11f,
                            radius = 5.4f, speed = 1.2f + diff * 0.9f, force = 6f, color = 0xFFFF66B8
                        )
                    )
                    obstacles.add(
                        ObstacleDef(
                            oid++, ObstacleType.ROTATING_SWEEPER,
                            x = 0f, y = curY + 1.35f, z = curZ + 11f,
                            radius = 5.6f, speed = -(1.4f + diff * 1.1f), force = 19f, color = 0xFFD500F9, accentColor = 0xFFFFFFFF
                        )
                    )
                    curZ += 22f
                }
                "ROLLING_BALLS" -> {
                    platforms.add(PlatformDef(pid++, 0f, curY + 0.5f, curZ + 13f, 13f, 1.2f, 24f, SurfaceType.SLIDE, 0xFF00E5FF, 0xFFFF4081))
                    for (i in 0..2) {
                        obstacles.add(
                            ObstacleDef(
                                oid++, ObstacleType.ROLLING_BALL,
                                x = (i - 1) * 3.8f, y = curY + 2.4f, z = curZ + 22f,
                                radius = 1.75f, speed = 6.5f + diff * 4.5f, phase = i * 2.1f,
                                force = 20f, dirZ = -1f, color = 0xFFFF4081, accentColor = 0xFFFFFFFF, length = 22f
                            )
                        )
                    }
                    curZ += 26f
                }
                "BOXING_GLOVES" -> {
                    platforms.add(PlatformDef(pid++, 0f, curY, curZ + 12f, 9.5f, 1.2f, 22f, SurfaceType.NORMAL, 0xFF7C4DFF, 0xFFFFD600))
                    for (i in 0..2) {
                        obstacles.add(
                            ObstacleDef(
                                oid++, ObstacleType.BOXING_GLOVE,
                                x = if (i % 2 == 0) -6.2f else 6.2f,
                                y = curY + 1.9f,
                                z = curZ + 5f + i * 6.5f,
                                radius = 1.8f, speed = 2.4f + diff * 1.2f, phase = i * 1.4f,
                                force = 24f + diff * 5f,
                                dirX = if (i % 2 == 0) 1f else -1f,
                                color = 0xFFFF1744, accentColor = 0xFFFFD600
                            )
                        )
                    }
                    curZ += 24f
                }
                "CONVEYOR_SCARECROW" -> {
                    platforms.add(PlatformDef(pid++, 0f, curY, curZ + 12f, 12f, 1.2f, 22f, SurfaceType.CONVEYOR_FORWARD, 0xFF455A64, 0xFFFFD600))
                    obstacles.add(
                        ObstacleDef(
                            oid++, ObstacleType.SCARECROW_SPINNER,
                            x = -2.6f, y = curY + 2.2f, z = curZ + 8f,
                            radius = 3.3f, speed = 1.9f + diff * 1.0f, phase = 0f,
                            force = 19f, color = 0xFFFF9100, accentColor = 0xFFFFEB3B
                        )
                    )
                    obstacles.add(
                        ObstacleDef(
                            oid++, ObstacleType.SCARECROW_SPINNER,
                            x = 2.6f, y = curY + 2.2f, z = curZ + 16f,
                            radius = 3.3f, speed = -(2.0f + diff * 1.0f), phase = 1.5f,
                            force = 19f, color = 0xFF9C27B0, accentColor = 0xFF00E5FF
                        )
                    )
                    curZ += 24f
                }
                else -> {
                    platforms.add(PlatformDef(pid++, 0f, curY, curZ + 11f, 11f, 1.2f, 20f, SurfaceType.FALLING, theme.secondaryPlatform, theme.accent))
                    curZ += 22f
                }
            }

            // Checkpoint pad every 2 segments
            if (seg == 1 || seg == 3 || seg == 5) {
                platforms.add(PlatformDef(pid++, 0f, curY, curZ + 4f, 13f, 1.3f, 8f, SurfaceType.NORMAL, 0xFF00E676, 0xFFFFD600))
                checkpoints.add(CheckpointDef(checkpoints.size + 1, 0f, curY + 0.8f, curZ + 4f, 12f))
                curZ += 9f
            }
        }

        // Finish platform
        platforms.add(PlatformDef(pid++, 0f, curY, curZ + 9f, 18f, 1.6f, 16f, SurfaceType.FINISH, 0xFFFFD600, 0xFFFF2E93))
        val finishZ = curZ + 11f

        return LevelDef(
            number = lvl,
            name = levelNames[lvl - 1],
            tierName = tierName,
            difficultyRating = rating,
            mode = GameMode.CRAZY_RACE,
            theme = theme,
            spawnX = 0f, spawnY = 2.0f, spawnZ = -2f,
            finishZ = finishZ, finishY = curY,
            platforms = platforms,
            obstacles = obstacles,
            checkpoints = checkpoints,
            hasCrown = lvl == 30,
            timeLimitSec = 95 + lvl * 2
        )
    }

    private fun pickSegmentType(lvl: Int, seg: Int): String {
        return when (lvl) {
            in 1..3 -> listOf("SIMPLE_RUN", "EASY_JUMPS", "SIMPLE_RUN", "EASY_JUMPS")[seg % 4]
            in 4..7 -> listOf("EASY_JUMPS", "MOVING_PLATFORMS", "BOUNCY_PADS", "SIMPLE_RUN")[seg % 4]
            in 8..12 -> listOf("HAMMERS", "SWINGING_BALLS", "MOVING_PLATFORMS", "SPINNING_SWEEPERS")[seg % 4]
            in 13..18 -> listOf("ICE_SLIDE", "DISAPPEARING_BRIDGE", "SPINNING_SWEEPERS", "HAMMERS", "BOUNCY_PADS")[seg % 5]
            in 19..24 -> listOf("BOXING_GLOVES", "CONVEYOR_SCARECROW", "ROLLING_BALLS", "DISAPPEARING_BRIDGE", "SWINGING_BALLS", "BOUNCY_PADS")[seg % 6]
            else -> listOf("HAMMERS", "BOXING_GLOVES", "ROLLING_BALLS", "ICE_SLIDE", "SPINNING_SWEEPERS", "CONVEYOR_SCARECROW", "DISAPPEARING_BRIDGE", "SWINGING_BALLS")[seg % 8]
        }
    }

    private fun buildLastManStanding(lvl: Int): LevelDef {
        val theme = tropicalSplash
        val platforms = mutableListOf<PlatformDef>()
        var pid = 1
        // 3 stacked shrinking hexagonal falling arenas!
        val layers = listOf(12f to 0xFFFFEB3B, 6f to 0xFFFF7A29, 0f to 0xFFFF2E93)
        layers.forEach { (ly, col) ->
            for (q in -2..2) {
                for (r in -2..2) {
                    if (kotlin.math.abs(q + r) <= 2) {
                        val hx = (q * 4.5f + r * 2.25f)
                        val hz = (r * 3.9f)
                        platforms.add(
                            PlatformDef(
                                pid++, hx, ly, hz, 4.4f, 0.9f, 4.4f,
                                SurfaceType.DISAPPEARING, col, 0xFF00E5FF, isHex = true
                            )
                        )
                    }
                }
            }
        }
        return LevelDef(
            number = lvl,
            name = "Hex-a-Drop Showdown",
            tierName = "Elimination",
            difficultyRating = 3,
            mode = GameMode.LAST_MAN_STANDING,
            theme = theme,
            spawnX = 0f, spawnY = 14.5f, spawnZ = 0f,
            finishZ = 100f, finishY = 12f,
            platforms = platforms,
            obstacles = emptyList(),
            checkpoints = emptyList(),
            timeLimitSec = 90
        )
    }

    private fun buildSurvivalArena(lvl: Int): LevelDef {
        val theme = sunsetToybox
        val platforms = listOf(
            PlatformDef(1, 0f, 0f, 0f, 24f, 1.5f, 24f, SurfaceType.NORMAL, 0xFF29B6F6, 0xFFFFD600)
        )
        val obstacles = listOf(
            ObstacleDef(1, ObstacleType.ROTATING_SWEEPER, 0f, 1.3f, 0f, radius = 11.2f, speed = 1.6f, force = 22f, color = 0xFFFF2E93, accentColor = 0xFFFFFFFF),
            ObstacleDef(2, ObstacleType.ROTATING_HAMMER, -5.5f, 2.5f, -5.5f, radius = 4.6f, speed = 2.0f, force = 24f, color = 0xFFFF9100),
            ObstacleDef(3, ObstacleType.ROTATING_HAMMER, 5.5f, 2.5f, 5.5f, radius = 4.6f, speed = -2.2f, force = 24f, color = 0xFF7C4DFF),
            ObstacleDef(4, ObstacleType.ROLLING_BALL, -7f, 2.2f, 10f, radius = 1.7f, speed = 7f, force = 22f, dirZ = -1f, length = 20f, color = 0xFFFF3D57),
            ObstacleDef(5, ObstacleType.ROLLING_BALL, 7f, 2.2f, -10f, radius = 1.7f, speed = 7f, phase = 1.5f, force = 22f, dirZ = 1f, length = 20f, color = 0xFF00E676)
        )
        return LevelDef(
            number = lvl,
            name = "Chaos Ring",
            tierName = "Survival",
            difficultyRating = 4,
            mode = GameMode.SURVIVAL_CHALLENGE,
            theme = theme,
            spawnX = 0f, spawnY = 2.4f, spawnZ = 0f,
            finishZ = 100f, finishY = 0f,
            platforms = platforms,
            obstacles = obstacles,
            checkpoints = emptyList(),
            timeLimitSec = 60
        )
    }

    private fun buildTeamBattleArena(lvl: Int): LevelDef {
        val theme = candyPeaks
        val platforms = listOf(
            PlatformDef(1, 0f, 0f, 0f, 28f, 1.5f, 26f, SurfaceType.NORMAL, 0xFFE3F2FD, 0xFFFF4081),
            PlatformDef(2, -9f, 0.25f, 0f, 7f, 0.7f, 7f, SurfaceType.BOUNCY, 0xFFFF3D57, 0xFFFFD600),
            PlatformDef(3, 9f, 0.25f, 0f, 7f, 0.7f, 7f, SurfaceType.BOUNCY, 0xFF2979FF, 0xFF00E5FF)
        )
        val obstacles = listOf(
            ObstacleDef(1, ObstacleType.ROTATING_HAMMER, 0f, 2.8f, 0f, radius = 5.4f, speed = 1.8f, force = 24f, color = 0xFFFFD600, accentColor = 0xFFFF2E93),
            ObstacleDef(2, ObstacleType.BOXING_GLOVE, -13.5f, 1.9f, -6f, radius = 1.8f, speed = 2.2f, force = 22f, dirX = 1f, color = 0xFFFF3D57),
            ObstacleDef(3, ObstacleType.BOXING_GLOVE, 13.5f, 1.9f, 6f, radius = 1.8f, speed = 2.2f, phase = 1.4f, force = 22f, dirX = -1f, color = 0xFF2979FF)
        )
        return LevelDef(
            number = lvl,
            name = "Red vs Blue Brawl",
            tierName = "Team 8v8",
            difficultyRating = 3,
            mode = GameMode.TEAM_BATTLE,
            theme = theme,
            spawnX = -6f, spawnY = 2.4f, spawnZ = 0f,
            finishZ = 100f, finishY = 0f,
            platforms = platforms,
            obstacles = obstacles,
            checkpoints = emptyList(),
            timeLimitSec = 60
        )
    }

    private fun buildCrownChallenge(lvl: Int): LevelDef {
        val theme = goldenSummit
        val platforms = mutableListOf<PlatformDef>()
        val obstacles = mutableListOf<ObstacleDef>()
        val checkpoints = mutableListOf<CheckpointDef>()
        var pid = 1
        var oid = 1
        // Climbing golden gauntlet up to floating Crown pedestal!
        platforms.add(PlatformDef(pid++, 0f, 0f, 0f, 16f, 1.4f, 12f, SurfaceType.START, 0xFFFFC400, 0xFFFF2E93))
        platforms.add(PlatformDef(pid++, 0f, 1.5f, 16f, 12f, 1.2f, 18f, SurfaceType.CONVEYOR_FORWARD, 0xFF455A64, 0xFFFFD600))
        obstacles.add(ObstacleDef(oid++, ObstacleType.ROLLING_BALL, -3.5f, 3.6f, 24f, radius = 1.7f, speed = 7f, force = 22f, dirZ = -1f, length = 18f, color = 0xFFFF2E93))
        obstacles.add(ObstacleDef(oid++, ObstacleType.ROLLING_BALL, 3.5f, 3.6f, 24f, radius = 1.7f, speed = 7f, phase = 1.6f, force = 22f, dirZ = -1f, length = 18f, color = 0xFF00E5FF))

        platforms.add(PlatformDef(pid++, 0f, 2.5f, 31f, 12f, 1.2f, 8f, SurfaceType.NORMAL, 0xFF00E676, 0xFFFFD600))
        checkpoints.add(CheckpointDef(1, 0f, 3.5f, 31f, 12f))

        platforms.add(PlatformDef(pid++, 0f, 4.0f, 46f, 12f, 1.2f, 20f, SurfaceType.NORMAL, 0xFFFF7A29, 0xFFFFD600))
        obstacles.add(ObstacleDef(oid++, ObstacleType.ROTATING_HAMMER, -3.4f, 6.8f, 41f, radius = 4.2f, speed = 2.1f, force = 25f, color = 0xFFFF2E93))
        obstacles.add(ObstacleDef(oid++, ObstacleType.ROTATING_HAMMER, 3.4f, 6.8f, 51f, radius = 4.2f, speed = -2.1f, force = 25f, color = 0xFF7C4DFF))

        platforms.add(PlatformDef(pid++, 0f, 5.2f, 62f, 10f, 1.1f, 9f, SurfaceType.BOUNCY, 0xFF8BE834, 0xFFFF52A2))
        // Floating Golden Crown Peak!
        platforms.add(PlatformDef(pid++, 0f, 9.2f, 76f, 14f, 1.8f, 14f, SurfaceType.FINISH, 0xFFFFD600, 0xFFFFFFFF))

        return LevelDef(
            number = lvl,
            name = "Crown Peak Mountain",
            tierName = "Crown Finale",
            difficultyRating = 5,
            mode = GameMode.CROWN_CHALLENGE,
            theme = theme,
            spawnX = 0f, spawnY = 2.2f, spawnZ = -2f,
            finishZ = 76f, finishY = 9.2f,
            platforms = platforms,
            obstacles = obstacles,
            checkpoints = checkpoints,
            hasCrown = true,
            timeLimitSec = 100
        )
    }
}
