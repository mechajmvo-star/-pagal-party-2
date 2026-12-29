package com.example.game.data

import com.example.game.model.*

object GameCatalog {

    val characters: List<CharacterArchetype> = listOf(
        CharacterArchetype(
            id = "momo",
            name = "Momo",
            tagline = "The Bouncy Bean",
            bodyShape = BodyShape.BEAN,
            primaryColor = 0xFFFF7A29,
            accentColor = 0xFFFFD600,
            defaultFace = FaceExpression.HAPPY,
            unlockCost = 0,
            speedBonus = 1.0f,
            jumpBonus = 1.0f
        ),
        CharacterArchetype(
            id = "gunda",
            name = "Gunda",
            tagline = "Heavy Shover",
            bodyShape = BodyShape.CHUBBY,
            primaryColor = 0xFF2979FF,
            accentColor = 0xFF00E5FF,
            defaultFace = FaceExpression.DETERMINED,
            unlockCost = 0,
            speedBonus = 0.98f,
            jumpBonus = 1.02f
        ),
        CharacterArchetype(
            id = "chipling",
            name = "Chipling",
            tagline = "Pocket Rocket",
            bodyShape = BodyShape.TINY_EGG,
            primaryColor = 0xFFFFD600,
            accentColor = 0xFFFF2E93,
            defaultFace = FaceExpression.WINK,
            unlockCost = 0,
            speedBonus = 1.03f,
            jumpBonus = 1.03f
        ),
        CharacterArchetype(
            id = "dalle",
            name = "Dalle",
            tagline = "Spicy Chili Ball",
            bodyShape = BodyShape.ROUND_CHILI,
            primaryColor = 0xFFFF3D57,
            accentColor = 0xFFFFEB3B,
            defaultFace = FaceExpression.LAUGH,
            unlockCost = 200
        ),
        CharacterArchetype(
            id = "babu",
            name = "Babu",
            tagline = "Floppy Noodle",
            bodyShape = BodyShape.TALL_NOODLE,
            primaryColor = 0xFF00E676,
            accentColor = 0xFF69F0AE,
            defaultFace = FaceExpression.SURPRISED,
            unlockCost = 250
        ),
        CharacterArchetype(
            id = "kancha",
            name = "Kancha",
            tagline = "Hill Climber",
            bodyShape = BodyShape.PEAR,
            primaryColor = 0xFF00BFA5,
            accentColor = 0xFFFFAB00,
            defaultFace = FaceExpression.COOL,
            unlockCost = 300
        ),
        CharacterArchetype(
            id = "chhota",
            name = "Chhota",
            tagline = "Mini Dumpling",
            bodyShape = BodyShape.DUMPLING,
            primaryColor = 0xFFFF4081,
            accentColor = 0xFFFFF176,
            defaultFace = FaceExpression.HAPPY,
            unlockCost = 350
        ),
        CharacterArchetype(
            id = "raja",
            name = "Raja",
            tagline = "Party Monarch",
            bodyShape = BodyShape.BARREL_BOT,
            primaryColor = 0xFFFFB300,
            accentColor = 0xFFD50000,
            defaultFace = FaceExpression.COOL,
            unlockCost = 450
        ),
        CharacterArchetype(
            id = "jhyape",
            name = "Jhyape",
            tagline = "Snowy Yeti",
            bodyShape = BodyShape.YETI,
            primaryColor = 0xFF40C4FF,
            accentColor = 0xFFFFFFFF,
            defaultFace = FaceExpression.LAUGH,
            unlockCost = 500
        ),
        CharacterArchetype(
            id = "pappu",
            name = "Pappu",
            tagline = "Chaos Magnet",
            bodyShape = BodyShape.TEARDROP,
            primaryColor = 0xFF9CCC65,
            accentColor = 0xFFFF7043,
            defaultFace = FaceExpression.DIZZY,
            unlockCost = 550
        ),
        CharacterArchetype(
            id = "maya",
            name = "Maya",
            tagline = "Disco Comet",
            bodyShape = BodyShape.STAR_SLEEK,
            primaryColor = 0xFFAB47BC,
            accentColor = 0xFF00E5FF,
            defaultFace = FaceExpression.WINK,
            unlockCost = 650
        ),
        CharacterArchetype(
            id = "bhairab",
            name = "Bhairab",
            tagline = "Showdown Titan",
            bodyShape = BodyShape.TITAN,
            primaryColor = 0xFF37474F,
            accentColor = 0xFFFFC400,
            defaultFace = FaceExpression.DETERMINED,
            unlockCost = 850
        )
    )

    val colorSwatches: List<Long> = listOf(
        0xFFFF7A29, 0xFFFF2E93, 0xFF00D4FF, 0xFFFFD600,
        0xFF00E676, 0xFF7C4DFF, 0xFFFF3D57, 0xFF2979FF,
        0xFF00BFA5, 0xFFFF9100, 0xFFEC407A, 0xFF455A64
    )

    val botNames: List<String> = listOf(
        "SitaDon", "BiruBro", "MomoKing", "ChanaChaat", "HeroKaji",
        "GolBheda", "GaiJatra", "Sagarmatha", "TiharQueen", "LassiBoy",
        "DahiChura", "JholMomo", "KukurBhai", "BhattiStar", "PokharaPro",
        "TopiBabu", "SelRoti", "DalBhat", "ThakaliAce", "KanchaOG"
    )

    val nepaliVoiceLines: List<VoiceLine> = listOf(
        VoiceLine("fall_1", "ए आमा! म त खसेँ!", "E aama! Ma ta khase!", "Oh mom! I fell!", VoiceTrigger.FALLING),
        VoiceLine("fall_2", "हत्तेरी, फेरि लडेँ!", "Hatteri, pheri lade!", "Darn, fell again!", VoiceTrigger.FALLING),
        VoiceLine("hit_1", "यो के भयो!", "Yo ke bhayo!", "What just happened!", VoiceTrigger.HIT),
        VoiceLine("hit_2", "लौ न यार!", "Lau na yaar!", "Oh come on buddy!", VoiceTrigger.HIT),
        VoiceLine("push_1", "ओइ बाटो छोड!", "Oi baato chhod!", "Hey, clear the way!", VoiceTrigger.PUSH),
        VoiceLine("stumble_1", "लौ न यार!", "Lau na yaar!", "Whoa, careful!", VoiceTrigger.STUMBLE),
        VoiceLine("win_1", "म त जित्छु!", "Ma ta jitchhu!", "I'm going to win!", VoiceTrigger.WIN),
        VoiceLine("win_2", "वाह! च्याम्पियन!", "Wah! Champion!", "Awesome! Champion!", VoiceTrigger.WIN),
        VoiceLine("taunt_1", "ओइ बाटो छोड!", "Oi baato chhod!", "Move aside!", VoiceTrigger.TAUNT),
        VoiceLine("taunt_2", "म त जित्छु!", "Ma ta jitchhu!", "I'll win this!", VoiceTrigger.TAUNT),
        VoiceLine("taunt_3", "यो के भयो!", "Yo ke bhayo!", "What's happening?!", VoiceTrigger.TAUNT),
        VoiceLine("taunt_4", "हत्तेरी, फेरि लडेँ!", "Hatteri, pheri lade!", "Oops, tumbled again!", VoiceTrigger.TAUNT)
    )

    val dailyRewards: List<Pair<Int, String>> = listOf(
        50 to "Day 1",
        80 to "Day 2",
        120 to "Day 3",
        160 to "Day 4",
        220 to "Day 5",
        300 to "Day 6",
        500 to "Day 7 JACKPOT"
    )

    val defaultMissions: List<DailyMission> = listOf(
        DailyMission("play_2", "Play 2 Matches", 2, 0, 120, 80, false),
        DailyMission("win_1", "Win a Showdown", 1, 0, 200, 150, false),
        DailyMission("jump_20", "Jump 20 Times", 20, 0, 90, 60, false),
        DailyMission("knock_3", "Bump 3 Rivals", 3, 0, 150, 100, false)
    )

    val defaultAchievements: List<Achievement> = listOf(
        Achievement("first_win", "First Crown!", "Win your very first match.", 150, false),
        Achievement("survivor", "Ice Dancer", "Finish a level with slippery ice.", 120, false),
        Achievement("ragdoll_king", "Rubber Spine", "Survive 10 big ragdoll hits.", 100, false),
        Achievement("fashionista", "Party Stylist", "Unlock 2 costumes or hats.", 150, false),
        Achievement("marathon", "Course Master", "Complete 5 different levels.", 250, false),
        Achievement("streak_3", "Dedicated Bean", "Reach a 3-day login streak.", 200, false),
        Achievement("bully", "Oi Baato Chhod!", "Push or grab 10 opponents.", 180, false),
        Achievement("tournament_champ", "Cup Champion", "Win an Offline Tournament.", 400, false),
        Achievement("level_15", "Halfway Hero", "Unlock Level 15.", 220, false),
        Achievement("level_30", "Showdown Legend", "Beat Level 30 Extreme!", 600, false)
    )

    val seedLeaderboard: List<LeaderboardEntry> = listOf(
        LeaderboardEntry(1, "Sagarmatha", "bhairab", 42, 86, 18.4f),
        LeaderboardEntry(2, "TiharQueen", "maya", 35, 71, 19.2f),
        LeaderboardEntry(3, "MomoKing", "momo", 29, 64, 20.1f),
        LeaderboardEntry(4, "PokharaPro", "raja", 24, 52, 21.0f),
        LeaderboardEntry(5, "SitaDon", "dalle", 19, 44, 22.3f),
        LeaderboardEntry(6, "HeroKaji", "gunda", 14, 33, 23.5f),
        LeaderboardEntry(7, "JholMomo", "chipling", 10, 26, 24.8f),
        LeaderboardEntry(8, "LassiBoy", "babu", 7, 18, 26.2f)
    )

    fun characterById(id: String): CharacterArchetype {
        return characters.firstOrNull { it.id == id } ?: characters.first()
    }
}
