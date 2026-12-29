package com.example.game.model

enum class ScreenRoute {
    LOBBY,
    PLAYING,
    GAME_MODES,
    LEVEL_SELECT,
    CUSTOMIZE,
    SHOP,
    DAILY_REWARDS,
    PROFILE,
    LEADERBOARD,
    SETTINGS,
    MULTIPLAYER
}

enum class GameMode(val title: String, val subtitle: String, val iconName: String) {
    CRAZY_RACE("Crazy Race", "Race through wild obstacle courses!", "run"),
    LAST_MAN_STANDING("Last Man Standing", "Survive shrinking falling arenas!", "shield"),
    SURVIVAL_CHALLENGE("Survival Challenge", "Dodge sweeping chaos the longest!", "timer"),
    TEAM_BATTLE("Team Battle", "Red vs Blue 8v8 showdown!", "groups"),
    CROWN_CHALLENGE("Crown Challenge", "Reach & grab the Golden Crown first!", "crown")
}

enum class GamePhase {
    IDLE,
    COUNTDOWN,
    PLAYING,
    PAUSED,
    FINISHED
}

enum class AiDifficulty(val title: String, val speedMul: Float, val reactRate: Float, val pushChance: Float) {
    EASY("Easy", 0.72f, 0.45f, 0.15f),
    MEDIUM("Medium", 0.88f, 0.68f, 0.35f),
    HARD("Hard", 1.00f, 0.84f, 0.55f),
    CRAZY("Crazy", 1.10f, 0.95f, 0.75f)
}

enum class GraphicsQuality(val title: String, val cloudCount: Int, val particleMul: Float, val sphereStacks: Int, val drawDistantProps: Boolean) {
    LOW("Low (Fast)", 4, 0.4f, 8, false),
    MEDIUM("Medium", 8, 0.75f, 12, true),
    HIGH("High (Ultra)", 14, 1.0f, 16, true)
}

enum class BodyShape(
    val scaleX: Float,
    val scaleY: Float,
    val scaleZ: Float,
    val armScale: Float,
    val legScale: Float,
    val headScale: Float
) {
    BEAN(1.00f, 1.00f, 0.94f, 1.00f, 1.00f, 1.00f),
    CHUBBY(1.22f, 0.92f, 1.16f, 0.92f, 0.86f, 1.05f),
    TINY_EGG(0.84f, 0.84f, 0.84f, 0.85f, 0.82f, 1.12f),
    ROUND_CHILI(1.16f, 0.88f, 1.16f, 0.88f, 0.82f, 0.98f),
    TALL_NOODLE(0.82f, 1.24f, 0.80f, 1.18f, 1.22f, 0.94f),
    PEAR(1.08f, 1.04f, 1.04f, 1.00f, 1.00f, 0.92f),
    DUMPLING(1.20f, 0.76f, 1.18f, 0.80f, 0.72f, 1.08f),
    BARREL_BOT(1.14f, 1.08f, 1.08f, 1.05f, 0.92f, 1.00f),
    YETI(1.28f, 1.10f, 1.16f, 1.16f, 0.96f, 0.96f),
    TEARDROP(0.95f, 1.16f, 0.95f, 0.96f, 1.08f, 0.92f),
    STAR_SLEEK(0.92f, 1.05f, 0.88f, 1.04f, 1.08f, 1.02f),
    TITAN(1.34f, 1.20f, 1.22f, 1.22f, 1.05f, 0.98f)
}

enum class FaceExpression {
    HAPPY, WINK, SURPRISED, DIZZY, DETERMINED, LAUGH, HURT, COOL
}

enum class OutfitType(val id: String, val displayName: String, val price: Int, val colorHex: Long) {
    DEFAULT("default", "Classic Suit", 0, 0xFFFF7A29),
    BUILDER("builder", "Tool Jacket", 180, 0xFF00BCD4),
    DAURA("daura", "Daura Suruwal", 240, 0xFFFFF8E1),
    HERO("hero", "Super Cape", 320, 0xFFE53935),
    CHEF("chef", "Chef Apron", 220, 0xFFFFFFFF),
    SPACE("space", "Astro Suit", 400, 0xFFE0F7FA),
    NINJA("ninja", "Shadow Ninja", 360, 0xFF263238),
    TRACKSUIT("track", "Neon Runner", 260, 0xFF76FF03)
}

enum class HatType(val id: String, val displayName: String, val price: Int) {
    NONE("none", "No Hat", 0),
    HARD_HAT("hard_hat", "Hard Hat", 120),
    DHAKA_TOPI("dhaka_topi", "Dhaka Topi", 160),
    CROWN("crown", "Gold Crown", 500),
    PROPELLER("propeller", "Propeller Cap", 200),
    VIKING("viking", "Viking Horns", 280),
    CHEF_HAT("chef_hat", "Chef Toque", 180),
    WIZARD("wizard", "Party Wizard", 300)
}

enum class GlassesType(val id: String, val displayName: String, val price: Int) {
    NONE("none", "No Glasses", 0),
    SHADES("shades", "Cool Shades", 100),
    NERD("nerd", "Round Specs", 110),
    VR_VISOR("vr", "Cyber Visor", 240),
    STAR("star", "Star Shades", 190),
    MONOCLE("monocle", "Royal Monocle", 210)
}

enum class AccessoryType(val id: String, val displayName: String, val price: Int) {
    NONE("none", "None", 0),
    TOOL_BELT("tool_belt", "Tool Belt", 150),
    BACKPACK("backpack", "Hiker Pack", 180),
    WINGS("wings", "Angel Wings", 380),
    SCARF("scarf", "Turbo Scarf", 140),
    JETPACK("jetpack", "Jet Pack", 420)
}

data class CharacterArchetype(
    val id: String,
    val name: String,
    val tagline: String,
    val bodyShape: BodyShape,
    val primaryColor: Long,
    val accentColor: Long,
    val defaultFace: FaceExpression,
    val unlockCost: Int,
    val speedBonus: Float = 1.0f,
    val jumpBonus: Float = 1.0f
)

data class PlayerCustomization(
    val characterId: String = "momo",
    val bodyColorHex: Long = 0xFFFF7A29,
    val outfit: OutfitType = OutfitType.DEFAULT,
    val hat: HatType = HatType.NONE,
    val glasses: GlassesType = GlassesType.NONE,
    val accessory: AccessoryType = AccessoryType.NONE
)

enum class SurfaceType {
    NORMAL,
    ICE,
    BOUNCY,
    CONVEYOR_FORWARD,
    CONVEYOR_LEFT,
    CONVEYOR_RIGHT,
    DISAPPEARING,
    FALLING,
    FINISH,
    START,
    SLIDE
}

enum class ObstacleType {
    ROTATING_HAMMER,
    SWINGING_BALL,
    SPINNING_PLATFORM,
    ROLLING_BALL,
    MOVING_WALL,
    BOUNCE_PAD,
    DISAPPEARING_BRIDGE,
    ROTATING_SWEEPER,
    FALLING_PLATFORM,
    BOXING_GLOVE,
    CONVEYOR_BELT,
    SCARECROW_SPINNER
}

data class PlatformDef(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val w: Float,
    val h: Float,
    val d: Float,
    val surface: SurfaceType = SurfaceType.NORMAL,
    val color: Long = 0xFF3FD8FF,
    val accentColor: Long = 0xFFFF59B0,
    val moveAmpX: Float = 0f,
    val moveAmpY: Float = 0f,
    val moveAmpZ: Float = 0f,
    val moveSpeed: Float = 1f,
    val movePhase: Float = 0f,
    val isHex: Boolean = false
)

data class ObstacleDef(
    val id: Int,
    val type: ObstacleType,
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 3.5f,
    val speed: Float = 1.6f,
    val phase: Float = 0f,
    val force: Float = 18f,
    val dirX: Float = 1f,
    val dirZ: Float = 0f,
    val color: Long = 0xFFFF2E93,
    val accentColor: Long = 0xFFFFD600,
    val length: Float = 6.0f
)

data class CheckpointDef(
    val index: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val width: Float = 10f
)

data class LevelTheme(
    val name: String,
    val skyTop: Long,
    val skyHorizon: Long,
    val waterColor: Long,
    val primaryPlatform: Long,
    val secondaryPlatform: Long,
    val accent: Long,
    val mountainColor: Long
)

data class LevelDef(
    val number: Int,
    val name: String,
    val tierName: String,
    val difficultyRating: Int, // 1..5
    val mode: GameMode,
    val theme: LevelTheme,
    val spawnX: Float,
    val spawnY: Float,
    val spawnZ: Float,
    val finishZ: Float,
    val finishY: Float,
    val platforms: List<PlatformDef>,
    val obstacles: List<ObstacleDef>,
    val checkpoints: List<CheckpointDef>,
    val hasCrown: Boolean = false,
    val timeLimitSec: Int = 120
)

enum class BotPersonality(val title: String) {
    SPEEDSTER("Speedster"),
    PUSHER("Bully"),
    JUMPER("Hopper"),
    CLUMSY("Clumsy")
}

data class VoiceLine(
    val id: String,
    val nepaliText: String,
    val romanized: String,
    val englishMeaning: String,
    val trigger: VoiceTrigger
)

enum class VoiceTrigger {
    FALLING, HIT, PUSH, STUMBLE, WIN, TAUNT
}

data class DailyMission(
    val id: String,
    val title: String,
    val target: Int,
    val progress: Int,
    val rewardCoins: Int,
    val rewardXp: Int,
    val claimed: Boolean
)

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val rewardCoins: Int,
    val unlocked: Boolean
)

data class LeaderboardEntry(
    val rank: Int,
    val name: String,
    val characterId: String,
    val crowns: Int,
    val wins: Int,
    val bestTimeSec: Float,
    val isPlayer: Boolean = false
)

data class LevelProgress(
    val completed: Boolean = false,
    val stars: Int = 0,
    val bestTimeSec: Float = 0f
)

data class MatchResult(
    val mode: GameMode,
    val levelNumber: Int,
    val levelName: String,
    val rank: Int,
    val totalPlayers: Int,
    val timeSec: Float,
    val won: Boolean,
    val teamWinner: String = "",
    val coinsEarned: Int,
    val xpEarned: Int,
    val crownsEarned: Int,
    val knockdowns: Int,
    val standings: List<StandingRow>,
    val isTournament: Boolean = false,
    val tournamentRound: Int = 0
)

data class StandingRow(
    val rank: Int,
    val name: String,
    val characterId: String,
    val colorHex: Long,
    val team: Int,
    val scoreOrTime: String,
    val isLocalPlayer: Boolean
)

data class SettingsState(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.85f,
    val voiceVolume: Float = 0.90f,
    val cameraSensitivity: Float = 1.0f,
    val showFps: Boolean = true,
    val swapControls: Boolean = false,
    val buttonScale: Float = 1.0f,
    val vibrationEnabled: Boolean = true,
    val nepaliVoiceEnabled: Boolean = true
)

data class LanRoomInfo(
    val roomCode: String,
    val hostIp: String,
    val hostName: String,
    val levelNumber: Int,
    val mode: GameMode,
    val playerCount: Int,
    val maxPlayers: Int = 16
)

data class LanPeerState(
    val id: String,
    val name: String,
    val characterId: String,
    val colorHex: Long,
    val isHost: Boolean,
    val ready: Boolean = true,
    val x: Float = 0f,
    val y: Float = 2f,
    val z: Float = 0f,
    val yaw: Float = 0f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val vz: Float = 0f,
    val animState: Int = 0, // 0 idle/run, 1 jump, 2 dive, 3 ragdoll, 4 finish
    val finishTime: Float = -1f
)

data class FloatingBubble(
    val id: Int,
    val screenX: Float, // 0..1 normalized
    val screenY: Float, // 0..1 normalized
    val name: String,
    val speechText: String,
    val isLocalPlayer: Boolean,
    val team: Int,
    val crownHolder: Boolean,
    val distMeters: Float
)

data class HudSnapshot(
    val phase: GamePhase = GamePhase.IDLE,
    val mode: GameMode = GameMode.CRAZY_RACE,
    val levelNumber: Int = 1,
    val levelName: String = "",
    val countdownValue: Int = 3,
    val elapsedSec: Float = 0f,
    val remainingSec: Float = 120f,
    val rank: Int = 1,
    val totalPlayers: Int = 16,
    val aliveCount: Int = 16,
    val progressFraction: Float = 0f,
    val checkpointIndex: Int = 0,
    val totalCheckpoints: Int = 0,
    val redScore: Int = 0,
    val blueScore: Int = 0,
    val fps: Int = 60,
    val isRagdoll: Boolean = false,
    val grabActive: Boolean = false,
    val speedKmh: Int = 0,
    val activeSpeechBanner: String? = null,
    val speechBannerSub: String? = null,
    val bubbles: List<FloatingBubble> = emptyList(),
    val checkpointFlash: Boolean = false,
    val isPractice: Boolean = false,
    val isMultiplayer: Boolean = false
)
