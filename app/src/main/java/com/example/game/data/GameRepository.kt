package com.example.game.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.game.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PlayerProfileData(
    val playerName: String = "MomoHero",
    val coins: Int = 600,
    val crowns: Int = 0,
    val xp: Int = 0,
    val totalWins: Int = 0,
    val totalMatches: Int = 0,
    val totalKnockdowns: Int = 0,
    val totalRagdollHits: Int = 0,
    val totalJumps: Int = 0,
    val highestUnlockedLevel: Int = 30, // All levels selectable or progressed; let's allow unlocking progressively starting from 30? Actually let's start at 3 and unlock as you play, plus allow quick play!
    val loginStreak: Int = 1,
    val lastLoginDay: String = "",
    val dailyClaimedToday: Boolean = false,
    val customization: PlayerCustomization = PlayerCustomization(),
    val unlockedCharacters: Set<String> = setOf("momo", "gunda", "chipling"),
    val unlockedOutfits: Set<String> = setOf("default"),
    val unlockedHats: Set<String> = setOf("none"),
    val unlockedGlasses: Set<String> = setOf("none"),
    val unlockedAccessories: Set<String> = setOf("none"),
    val levelProgress: Map<Int, LevelProgress> = emptyMap(),
    val missions: List<DailyMission> = GameCatalog.defaultMissions,
    val achievements: List<Achievement> = GameCatalog.defaultAchievements,
    val bestRaceTimeSec: Float = 0f,
    val settings: SettingsState = SettingsState()
) {
    val playerLevel: Int get() = (xp / 250) + 1
    val xpInCurrentLevel: Int get() = xp % 250
    val xpPerLevel: Int get() = 250
}

class GameRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pagal_party_2_save", Context.MODE_PRIVATE)

    private val todayKey: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun load(): PlayerProfileData {
        val raw = prefs.getString("profile_json", null)
        if (raw.isNullOrBlank()) {
            val initial = PlayerProfileData(
                lastLoginDay = todayKey,
                loginStreak = 1,
                dailyClaimedToday = false,
                highestUnlockedLevel = 5
            )
            save(initial)
            return initial
        }
        return try {
            val o = JSONObject(raw)
            val customObj = o.optJSONObject("customization")
            val customization = if (customObj != null) {
                PlayerCustomization(
                    characterId = customObj.optString("characterId", "momo"),
                    bodyColorHex = customObj.optLong("bodyColorHex", 0xFFFF7A29),
                    outfit = OutfitType.entries.firstOrNull { it.id == customObj.optString("outfit") } ?: OutfitType.DEFAULT,
                    hat = HatType.entries.firstOrNull { it.id == customObj.optString("hat") } ?: HatType.NONE,
                    glasses = GlassesType.entries.firstOrNull { it.id == customObj.optString("glasses") } ?: GlassesType.NONE,
                    accessory = AccessoryType.entries.firstOrNull { it.id == customObj.optString("accessory") } ?: AccessoryType.NONE
                )
            } else PlayerCustomization()

            val setObj = o.optJSONObject("settings")
            val settings = if (setObj != null) {
                SettingsState(
                    graphicsQuality = GraphicsQuality.entries.firstOrNull { it.name == setObj.optString("graphics") } ?: GraphicsQuality.HIGH,
                    musicVolume = setObj.optDouble("music", 0.55).toFloat(),
                    sfxVolume = setObj.optDouble("sfx", 0.85).toFloat(),
                    voiceVolume = setObj.optDouble("voice", 0.90).toFloat(),
                    cameraSensitivity = setObj.optDouble("camSens", 1.0).toFloat(),
                    showFps = setObj.optBoolean("showFps", true),
                    swapControls = setObj.optBoolean("swapControls", false),
                    buttonScale = setObj.optDouble("btnScale", 1.0).toFloat(),
                    vibrationEnabled = setObj.optBoolean("vibrate", true),
                    nepaliVoiceEnabled = setObj.optBoolean("nepaliVoice", true)
                )
            } else SettingsState()

            val lpMap = mutableMapOf<Int, LevelProgress>()
            o.optJSONObject("levelProgress")?.let { lpObj ->
                val keys = lpObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val lvlNum = k.toIntOrNull() ?: continue
                    val v = lpObj.optJSONObject(k) ?: continue
                    lpMap[lvlNum] = LevelProgress(
                        completed = v.optBoolean("c", false),
                        stars = v.optInt("s", 0),
                        bestTimeSec = v.optDouble("t", 0.0).toFloat()
                    )
                }
            }

            val missions = parseMissions(o.optJSONArray("missions"))
            val achievements = parseAchievements(o.optJSONArray("achievements"))

            val savedDay = o.optString("lastLoginDay", todayKey)
            val savedStreak = o.optInt("loginStreak", 1)
            val isNewDay = savedDay != todayKey
            val nextStreak = if (isNewDay) ((savedStreak % 7) + 1) else savedStreak
            val claimed = if (isNewDay) false else o.optBoolean("dailyClaimedToday", false)

            val data = PlayerProfileData(
                playerName = o.optString("playerName", "MomoHero"),
                coins = o.optInt("coins", 600),
                crowns = o.optInt("crowns", 0),
                xp = o.optInt("xp", 0),
                totalWins = o.optInt("totalWins", 0),
                totalMatches = o.optInt("totalMatches", 0),
                totalKnockdowns = o.optInt("totalKnockdowns", 0),
                totalRagdollHits = o.optInt("totalRagdollHits", 0),
                totalJumps = o.optInt("totalJumps", 0),
                highestUnlockedLevel = o.optInt("highestUnlockedLevel", 5).coerceIn(5, 30),
                loginStreak = nextStreak,
                lastLoginDay = todayKey,
                dailyClaimedToday = claimed,
                customization = customization,
                unlockedCharacters = jsonArrayToSet(o.optJSONArray("unlockedChars"), setOf("momo", "gunda", "chipling")),
                unlockedOutfits = jsonArrayToSet(o.optJSONArray("unlockedOutfits"), setOf("default")),
                unlockedHats = jsonArrayToSet(o.optJSONArray("unlockedHats"), setOf("none")),
                unlockedGlasses = jsonArrayToSet(o.optJSONArray("unlockedGlasses"), setOf("none")),
                unlockedAccessories = jsonArrayToSet(o.optJSONArray("unlockedAccessories"), setOf("none")),
                levelProgress = lpMap,
                missions = if (isNewDay) GameCatalog.defaultMissions else missions,
                achievements = achievements,
                bestRaceTimeSec = o.optDouble("bestRaceTimeSec", 0.0).toFloat(),
                settings = settings
            )
            if (isNewDay) save(data)
            data
        } catch (_: Exception) {
            PlayerProfileData(lastLoginDay = todayKey, highestUnlockedLevel = 5)
        }
    }

    fun save(data: PlayerProfileData) {
        val o = JSONObject().apply {
            put("playerName", data.playerName)
            put("coins", data.coins)
            put("crowns", data.crowns)
            put("xp", data.xp)
            put("totalWins", data.totalWins)
            put("totalMatches", data.totalMatches)
            put("totalKnockdowns", data.totalKnockdowns)
            put("totalRagdollHits", data.totalRagdollHits)
            put("totalJumps", data.totalJumps)
            put("highestUnlockedLevel", data.highestUnlockedLevel)
            put("loginStreak", data.loginStreak)
            put("lastLoginDay", data.lastLoginDay)
            put("dailyClaimedToday", data.dailyClaimedToday)
            put("bestRaceTimeSec", data.bestRaceTimeSec.toDouble())

            put("customization", JSONObject().apply {
                put("characterId", data.customization.characterId)
                put("bodyColorHex", data.customization.bodyColorHex)
                put("outfit", data.customization.outfit.id)
                put("hat", data.customization.hat.id)
                put("glasses", data.customization.glasses.id)
                put("accessory", data.customization.accessory.id)
            })

            put("settings", JSONObject().apply {
                put("graphics", data.settings.graphicsQuality.name)
                put("music", data.settings.musicVolume.toDouble())
                put("sfx", data.settings.sfxVolume.toDouble())
                put("voice", data.settings.voiceVolume.toDouble())
                put("camSens", data.settings.cameraSensitivity.toDouble())
                put("showFps", data.settings.showFps)
                put("swapControls", data.settings.swapControls)
                put("btnScale", data.settings.buttonScale.toDouble())
                put("vibrate", data.settings.vibrationEnabled)
                put("nepaliVoice", data.settings.nepaliVoiceEnabled)
            })

            put("unlockedChars", JSONArray(data.unlockedCharacters.toList()))
            put("unlockedOutfits", JSONArray(data.unlockedOutfits.toList()))
            put("unlockedHats", JSONArray(data.unlockedHats.toList()))
            put("unlockedGlasses", JSONArray(data.unlockedGlasses.toList()))
            put("unlockedAccessories", JSONArray(data.unlockedAccessories.toList()))

            put("levelProgress", JSONObject().apply {
                data.levelProgress.forEach { (lvl, p) ->
                    put(lvl.toString(), JSONObject().apply {
                        put("c", p.completed)
                        put("s", p.stars)
                        put("t", p.bestTimeSec.toDouble())
                    })
                }
            })

            put("missions", JSONArray().apply {
                data.missions.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("p", m.progress)
                        put("cl", m.claimed)
                    })
                }
            })

            put("achievements", JSONArray().apply {
                data.achievements.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("u", a.unlocked)
                    })
                }
            })
        }
        prefs.edit { putString("profile_json", o.toString()) }
    }

    private fun jsonArrayToSet(arr: JSONArray?, fallback: Set<String>): Set<String> {
        if (arr == null) return fallback
        val set = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            if (s.isNotEmpty()) set.add(s)
        }
        return if (set.isEmpty()) fallback else set
    }

    private fun parseMissions(arr: JSONArray?): List<DailyMission> {
        if (arr == null) return GameCatalog.defaultMissions
        val map = mutableMapOf<String, Pair<Int, Boolean>>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "")
            if (id.isNotEmpty()) map[id] = o.optInt("p", 0) to o.optBoolean("cl", false)
        }
        return GameCatalog.defaultMissions.map { def ->
            val st = map[def.id]
            if (st != null) def.copy(progress = st.first, claimed = st.second) else def
        }
    }

    private fun parseAchievements(arr: JSONArray?): List<Achievement> {
        if (arr == null) return GameCatalog.defaultAchievements
        val map = mutableMapOf<String, Boolean>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "")
            if (id.isNotEmpty()) map[id] = o.optBoolean("u", false)
        }
        return GameCatalog.defaultAchievements.map { def ->
            def.copy(unlocked = map[def.id] ?: def.unlocked)
        }
    }
}
