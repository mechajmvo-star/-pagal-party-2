package com.example.game.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.AudioEngine
import com.example.game.data.GameCatalog
import com.example.game.data.GameRepository
import com.example.game.data.PlayerProfileData
import com.example.game.level.LevelGenerator
import com.example.game.model.*
import com.example.game.network.LanMultiplayerEngine
import com.example.game.physics.PhysicsEngine
import com.example.game.physics.PhysicsEventListener
import com.example.game.physics.RagdollCharacter
import com.example.game.physics.SoundEvent
import com.example.game.render.GameRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class GameViewModel(application: Application) : AndroidViewModel(application), PhysicsEventListener {

    private val repo = GameRepository(application)
    val audio = AudioEngine(application)
    val physics = PhysicsEngine(this)

    private val _profile = MutableStateFlow(repo.load())
    val profile: StateFlow<PlayerProfileData> = _profile.asStateFlow()

    private val _screen = MutableStateFlow(ScreenRoute.LOBBY)
    val screen: StateFlow<ScreenRoute> = _screen.asStateFlow()

    private val _selectedMode = MutableStateFlow(GameMode.CRAZY_RACE)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    private val _selectedLevel = MutableStateFlow(1)
    val selectedLevel: StateFlow<Int> = _selectedLevel.asStateFlow()

    private val _selectedDifficulty = MutableStateFlow(AiDifficulty.MEDIUM)
    val selectedDifficulty: StateFlow<AiDifficulty> = _selectedDifficulty.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _matchResult = MutableStateFlow<MatchResult?>(null)
    val matchResult: StateFlow<MatchResult?> = _matchResult.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _speechBanner = MutableStateFlow<Pair<String, String>?>(null)
    val speechBanner: StateFlow<Pair<String, String>?> = _speechBanner.asStateFlow()

    private val _localIp = MutableStateFlow("Scanning...")
    val localIp: StateFlow<String> = _localIp.asStateFlow()

    @Volatile private var tournamentActive = false
    @Volatile private var tournamentRound = 0
    @Volatile private var matchJumps = 0
    @Volatile private var matchKnockdowns = 0
    @Volatile private var matchRagdolls = 0

    val lanEngine: LanMultiplayerEngine = LanMultiplayerEngine(
        onMatchStartFromHost = { lvl, mode, peers, offset ->
            viewModelScope.launch {
                launchMatch(
                    levelNumber = lvl,
                    mode = mode,
                    practice = false,
                    tournament = false,
                    peers = peers,
                    syncOffset = offset
                )
            }
        },
        onPeerStateUpdate = { peer ->
            physics.applyRemotePeerState(peer)
        }
    )

    val renderer: GameRenderer = GameRenderer(physics) { snap ->
        _hud.value = snap.copy(
            activeSpeechBanner = _speechBanner.value?.first,
            speechBannerSub = _speechBanner.value?.second
        )
    }.also { r ->
        r.onSendNetState = { x, y, z, yaw, vx, vy, vz, anim ->
            lanEngine.sendLocalState(x, y, z, yaw, vx, vy, vz, anim)
        }
    }

    init {
        syncRendererWithProfile(_profile.value)
        audio.updateSettings(_profile.value.settings, startBgmIfEnabled = false)
    }

    private fun syncRendererWithProfile(p: PlayerProfileData) {
        renderer.lobbyCustom = p.customization
        renderer.lobbyPlayerName = p.playerName
        renderer.graphicsQuality = p.settings.graphicsQuality
    }

    fun navigateTo(route: ScreenRoute) {
        _screen.value = route
        renderer.isLobbyMode = (route != ScreenRoute.PLAYING)
        if (route == ScreenRoute.MULTIPLAYER) {
            refreshLocalIp()
            lanEngine.startDiscovery()
        } else if (route != ScreenRoute.PLAYING) {
            lanEngine.stopDiscovery()
        }
    }

    private fun refreshLocalIp() {
        viewModelScope.launch {
            val ip = withContext(Dispatchers.IO) { lanEngine.getLocalIpAddress() }
            _localIp.value = ip
        }
    }

    fun goBack(): Boolean {
        return when (_screen.value) {
            ScreenRoute.LOBBY -> false
            ScreenRoute.PLAYING -> {
                if (physics.phase == GamePhase.PLAYING || physics.phase == GamePhase.COUNTDOWN) {
                    pauseGame()
                } else {
                    returnToLobby()
                }
                true
            }
            else -> {
                navigateTo(ScreenRoute.LOBBY)
                true
            }
        }
    }

    fun selectMode(mode: GameMode) { _selectedMode.value = mode }
    fun selectLevel(lvl: Int) { _selectedLevel.value = lvl.coerceIn(1, 30) }
    fun selectDifficulty(diff: AiDifficulty) { _selectedDifficulty.value = diff }

    fun rotateLobbyCharacter(deltaDeg: Float) {
        renderer.lobbyYawOffsetDeg += deltaDeg
    }

    fun rotateGameplayCamera(deltaX: Float, deltaY: Float) {
        val sens = _profile.value.settings.cameraSensitivity
        renderer.cameraYawDeg += deltaX * 0.28f * sens
        renderer.cameraPitchDeg = (renderer.cameraPitchDeg + deltaY * 0.18f * sens).coerceIn(8f, 44f)
    }

    fun setJoystick(nx: Float, nz: Float) {
        physics.inputMoveX = nx.coerceIn(-1f, 1f)
        physics.inputMoveZ = nz.coerceIn(-1f, 1f)
    }

    fun onJumpPressed() { physics.queueJump() }
    fun onDivePressed() { physics.queueDive() }
    fun onGrabChanged(held: Boolean) { physics.grabHeld = held }
    fun triggerGrabPulse() {
        physics.grabHeld = true
        viewModelScope.launch {
            delay(450L)
            physics.grabHeld = false
        }
    }
    fun onTauntPressed() { physics.triggerLocalTaunt() }

    fun startQuickPlay(practice: Boolean = false) {
        tournamentActive = false
        tournamentRound = 0
        launchMatch(_selectedLevel.value, _selectedMode.value, practice = practice, tournament = false)
    }

    fun startTournament() {
        tournamentActive = true
        tournamentRound = 1
        launchMatch(8, GameMode.CRAZY_RACE, practice = false, tournament = true)
    }

    fun continueTournament() {
        if (!tournamentActive) {
            returnToLobby()
            return
        }
        tournamentRound++
        val next = when (tournamentRound) {
            2 -> 15 to GameMode.SURVIVAL_CHALLENGE
            else -> 30 to GameMode.CROWN_CHALLENGE
        }
        launchMatch(next.first, next.second, practice = false, tournament = true)
    }

    fun launchMatch(
        levelNumber: Int,
        mode: GameMode,
        practice: Boolean,
        tournament: Boolean,
        peers: List<LanPeerState> = emptyList(),
        syncOffset: Float = 0f
    ) {
        _matchResult.value = null
        _speechBanner.value = null
        matchJumps = 0
        matchKnockdowns = 0
        matchRagdolls = 0
        _selectedLevel.value = levelNumber
        _selectedMode.value = mode
        val lvl = LevelGenerator.generate(levelNumber, mode)
        val p = _profile.value
        renderer.cameraYawDeg = 0f
        renderer.cameraPitchDeg = 22f
        renderer.resetCameraToSpawn()
        physics.obstacleSyncOffset = syncOffset
        physics.setupMatch(
            levelDef = lvl,
            localName = p.playerName,
            localCustom = p.customization,
            difficulty = _selectedDifficulty.value,
            practice = practice,
            multiplayerPeers = peers,
            localPeerId = lanEngine.localPeerId
        )
        renderer.isLobbyMode = false
        _screen.value = ScreenRoute.PLAYING
    }

    fun restartMatch() {
        val lvl = physics.level ?: return
        launchMatch(lvl.number, lvl.mode, physics.isPractice, tournamentActive)
    }

    fun nextLevel() {
        val cur = physics.level?.number ?: _selectedLevel.value
        val next = (cur + 1).coerceAtMost(30)
        launchMatch(next, GameMode.CRAZY_RACE, false, false)
    }

    fun pauseGame() {
        if (physics.phase == GamePhase.PLAYING || physics.phase == GamePhase.COUNTDOWN) {
            physics.phase = GamePhase.PAUSED
            _hud.value = _hud.value.copy(phase = GamePhase.PAUSED)
        }
    }

    fun resumeGame() {
        if (physics.phase == GamePhase.PAUSED) {
            physics.phase = GamePhase.PLAYING
            _hud.value = _hud.value.copy(phase = GamePhase.PLAYING)
        }
    }

    fun returnToLobby() {
        physics.phase = GamePhase.IDLE
        _matchResult.value = null
        _speechBanner.value = null
        tournamentActive = false
        navigateTo(ScreenRoute.LOBBY)
    }

    // PhysicsEventListener callbacks
    override fun onSound(event: SoundEvent) { audio.playSound(event) }
    override fun onPlayerJump() { matchJumps++ }
    override fun onPlayerKnockdown() { matchKnockdowns++ }
    override fun onPlayerRagdollHit() { matchRagdolls++ }
    override fun onCheckpointReached(index: Int) {
        viewModelScope.launch(Dispatchers.Main) { showToast("Checkpoint $index reached!") }
    }

    override fun onVoiceTrigger(trigger: VoiceTrigger, isLocalPlayer: Boolean, character: RagdollCharacter) {
        val line = audio.speakNepaliLine(trigger, force = isLocalPlayer && trigger == VoiceTrigger.TAUNT)
        character.sayLine(line.nepaliText, 2.3f)
        if (isLocalPlayer) {
            viewModelScope.launch(Dispatchers.Main) {
                _speechBanner.value = line.nepaliText to line.englishMeaning
                delay(2400L)
                if (_speechBanner.value?.first == line.nepaliText) {
                    _speechBanner.value = null
                }
            }
        }
    }

    override fun onMatchFinished(winner: RagdollCharacter?, timedOut: Boolean) {
        val lvl: LevelDef
        val rank: Int
        val totalPlayers: Int
        val won: Boolean
        val elapsed: Float
        val isPrac: Boolean
        val isMulti: Boolean
        val localFinishTime: Float
        val teamWinner: String
        val standings: List<StandingRow>

        synchronized(physics.lock) {
            lvl = physics.level ?: return
            val local = physics.characters.firstOrNull() ?: return
            rank = physics.getLocalRank()
            totalPlayers = physics.characters.size
            won = when (lvl.mode) {
                GameMode.TEAM_BATTLE -> (physics.redScore >= physics.blueScore && local.team == 0) ||
                    (physics.blueScore > physics.redScore && local.team == 1)
                else -> rank == 1 && local.state != com.example.game.physics.RagdollState.ELIMINATED
            }
            elapsed = if (local.finishTimeSec > 0f) local.finishTimeSec else physics.matchTime
            isPrac = physics.isPractice
            isMulti = physics.isMultiplayer
            localFinishTime = local.finishTimeSec
            teamWinner = if (lvl.mode == GameMode.TEAM_BATTLE) {
                if (physics.redScore >= physics.blueScore) "RED TEAM" else "BLUE TEAM"
            } else ""
            standings = physics.characters
                .sortedWith(
                    compareBy<RagdollCharacter> { if (it.finishTimeSec > 0f) 0 else 1 }
                        .thenBy { if (it.finishTimeSec > 0f) it.finishTimeSec else -it.progressScore }
                )
                .take(8)
                .mapIndexed { idx, c ->
                    StandingRow(
                        rank = idx + 1,
                        name = c.name,
                        characterId = c.archetype.id,
                        colorHex = c.customization.bodyColorHex,
                        team = c.team,
                        scoreOrTime = when {
                            c.finishTimeSec > 0f -> String.format(Locale.US, "%.2fs", c.finishTimeSec)
                            lvl.mode == GameMode.TEAM_BATTLE -> "${c.knockdowns} KO"
                            else -> "${c.survivalTimeSec.toInt()}s"
                        },
                        isLocalPlayer = c.isLocalPlayer
                    )
                }
        }

        if (isMulti && localFinishTime > 0f) {
            lanEngine.sendFinish(localFinishTime)
        }

        val capturedJumps = matchJumps
        val capturedKnockdowns = matchKnockdowns
        val capturedRagdolls = matchRagdolls

        viewModelScope.launch(Dispatchers.Main) {
            val coinsEarned = if (isPrac) 15 else (if (won) 120 else 45) + (16 - rank).coerceAtLeast(0) * 4 + capturedKnockdowns * 8
            val xpEarned = if (isPrac) 20 else (if (won) 110 else 55) + capturedKnockdowns * 6
            val crownsEarned = if (!isPrac && won) 1 else 0

            val result = MatchResult(
                mode = lvl.mode,
                levelNumber = lvl.number,
                levelName = lvl.name,
                rank = rank,
                totalPlayers = totalPlayers,
                timeSec = elapsed,
                won = won,
                teamWinner = teamWinner,
                coinsEarned = coinsEarned,
                xpEarned = xpEarned,
                crownsEarned = crownsEarned,
                knockdowns = capturedKnockdowns,
                standings = standings,
                isTournament = tournamentActive && won && tournamentRound < 3,
                tournamentRound = tournamentRound
            )

            if (tournamentActive && !won) {
                tournamentActive = false
            }

            val cur = _profile.value
            val newLp = cur.levelProgress.toMutableMap()
            if (!isPrac && lvl.mode == GameMode.CRAZY_RACE && rank <= 6) {
                val prev = newLp[lvl.number]
                val stars = when {
                    rank == 1 -> 3
                    rank <= 3 -> 2
                    else -> 1
                }
                val best = if (prev != null && prev.bestTimeSec > 0f) minOf(prev.bestTimeSec, elapsed) else elapsed
                newLp[lvl.number] = LevelProgress(completed = true, stars = maxOf(prev?.stars ?: 0, stars), bestTimeSec = best)
            }
            val nextUnlocked = if (!isPrac && rank <= 6) maxOf(cur.highestUnlockedLevel, (lvl.number + 1).coerceAtMost(30)) else cur.highestUnlockedLevel
            val newBestTime = if (lvl.mode == GameMode.CRAZY_RACE && elapsed > 2f && (cur.bestRaceTimeSec <= 0f || elapsed < cur.bestRaceTimeSec)) elapsed else cur.bestRaceTimeSec

            val updatedMissions = cur.missions.map { m ->
                when (m.id) {
                    "play_2" -> m.copy(progress = (m.progress + 1).coerceAtMost(m.target))
                    "win_1" -> m.copy(progress = (m.progress + if (won) 1 else 0).coerceAtMost(m.target))
                    "jump_20" -> m.copy(progress = (m.progress + capturedJumps).coerceAtMost(m.target))
                    "knock_3" -> m.copy(progress = (m.progress + capturedKnockdowns).coerceAtMost(m.target))
                    else -> m
                }
            }

            val updated = cur.copy(
                coins = cur.coins + coinsEarned,
                xp = cur.xp + xpEarned,
                crowns = cur.crowns + crownsEarned,
                totalWins = cur.totalWins + if (won && !isPrac) 1 else 0,
                totalMatches = cur.totalMatches + 1,
                totalKnockdowns = cur.totalKnockdowns + capturedKnockdowns,
                totalRagdollHits = cur.totalRagdollHits + capturedRagdolls,
                totalJumps = cur.totalJumps + capturedJumps,
                highestUnlockedLevel = nextUnlocked,
                levelProgress = newLp,
                missions = updatedMissions,
                bestRaceTimeSec = newBestTime
            )
            val withAch = evaluateAchievements(
                updated,
                finishedTournament = tournamentActive && tournamentRound >= 3 && won,
                completedLevel30 = lvl.number == 30 && won
            )
            _profile.value = withAch
            repo.save(withAch)
            _matchResult.value = result
        }
    }

    private fun evaluateAchievements(p: PlayerProfileData, finishedTournament: Boolean = false, completedLevel30: Boolean = false): PlayerProfileData {
        val unlockedCount = p.unlockedOutfits.size + p.unlockedHats.size - 2
        val newAch = p.achievements.map { a ->
            if (a.unlocked) a else {
                val met = when (a.id) {
                    "first_win" -> p.totalWins >= 1
                    "survivor" -> p.levelProgress[13]?.completed == true
                    "ragdoll_king" -> p.totalRagdollHits >= 10
                    "fashionista" -> unlockedCount >= 2
                    "marathon" -> p.levelProgress.count { it.value.completed } >= 5
                    "streak_3" -> p.loginStreak >= 3
                    "bully" -> p.totalKnockdowns >= 10
                    "tournament_champ" -> finishedTournament
                    "level_15" -> p.highestUnlockedLevel >= 15
                    "level_30" -> completedLevel30
                    else -> false
                }
                if (met) a.copy(unlocked = true) else a
            }
        }
        val bonusCoins = newAch.zip(p.achievements).sumOf { (after, before) -> if (after.unlocked && !before.unlocked) after.rewardCoins else 0 }
        if (bonusCoins > 0) showToast("Achievement Unlocked! +$bonusCoins coins")
        return p.copy(achievements = newAch, coins = p.coins + bonusCoins)
    }

    // Customization & Shop actions
    fun updatePlayerName(name: String) {
        val clean = name.trim().take(14).ifBlank { "MomoHero" }
        saveProfile(_profile.value.copy(playerName = clean))
    }

    fun selectOrBuyCharacter(c: CharacterArchetype) {
        val p = _profile.value
        if (p.unlockedCharacters.contains(c.id)) {
            val next = p.copy(customization = p.customization.copy(characterId = c.id, bodyColorHex = c.primaryColor))
            saveProfile(next)
            audio.playSound(SoundEvent.COIN)
        } else if (p.coins >= c.unlockCost) {
            val next = p.copy(
                coins = p.coins - c.unlockCost,
                unlockedCharacters = p.unlockedCharacters + c.id,
                customization = p.customization.copy(characterId = c.id, bodyColorHex = c.primaryColor)
            )
            saveProfile(next)
            audio.playSound(SoundEvent.VICTORY)
            showToast("Unlocked ${c.name}!")
        } else {
            showToast("Need ${c.unlockCost - p.coins} more coins!")
        }
    }

    fun setBodyColor(hex: Long) {
        saveProfile(_profile.value.copy(customization = _profile.value.customization.copy(bodyColorHex = hex)))
    }

    fun selectOrBuyOutfit(item: OutfitType) {
        val p = _profile.value
        if (p.unlockedOutfits.contains(item.id)) {
            saveProfile(p.copy(customization = p.customization.copy(outfit = item)))
        } else if (p.coins >= item.price) {
            saveProfile(evaluateAchievements(p.copy(coins = p.coins - item.price, unlockedOutfits = p.unlockedOutfits + item.id, customization = p.customization.copy(outfit = item))))
            audio.playSound(SoundEvent.COIN)
            showToast("Bought ${item.displayName}!")
        } else showToast("Need ${item.price - p.coins} more coins!")
    }

    fun selectOrBuyHat(item: HatType) {
        val p = _profile.value
        if (p.unlockedHats.contains(item.id)) {
            saveProfile(p.copy(customization = p.customization.copy(hat = item)))
        } else if (p.coins >= item.price) {
            saveProfile(evaluateAchievements(p.copy(coins = p.coins - item.price, unlockedHats = p.unlockedHats + item.id, customization = p.customization.copy(hat = item))))
            audio.playSound(SoundEvent.COIN)
            showToast("Bought ${item.displayName}!")
        } else showToast("Need ${item.price - p.coins} more coins!")
    }

    fun selectOrBuyGlasses(item: GlassesType) {
        val p = _profile.value
        if (p.unlockedGlasses.contains(item.id)) {
            saveProfile(p.copy(customization = p.customization.copy(glasses = item)))
        } else if (p.coins >= item.price) {
            saveProfile(p.copy(coins = p.coins - item.price, unlockedGlasses = p.unlockedGlasses + item.id, customization = p.customization.copy(glasses = item)))
            audio.playSound(SoundEvent.COIN)
            showToast("Bought ${item.displayName}!")
        } else showToast("Need ${item.price - p.coins} more coins!")
    }

    fun selectOrBuyAccessory(item: AccessoryType) {
        val p = _profile.value
        if (p.unlockedAccessories.contains(item.id)) {
            saveProfile(p.copy(customization = p.customization.copy(accessory = item)))
        } else if (p.coins >= item.price) {
            saveProfile(p.copy(coins = p.coins - item.price, unlockedAccessories = p.unlockedAccessories + item.id, customization = p.customization.copy(accessory = item)))
            audio.playSound(SoundEvent.COIN)
            showToast("Bought ${item.displayName}!")
        } else showToast("Need ${item.price - p.coins} more coins!")
    }

    fun claimDailyReward() {
        val p = _profile.value
        if (p.dailyClaimedToday) return
        val reward = GameCatalog.dailyRewards[(p.loginStreak - 1).coerceIn(0, 6)].first
        saveProfile(evaluateAchievements(p.copy(coins = p.coins + reward, dailyClaimedToday = true)))
        audio.playSound(SoundEvent.VICTORY)
        showToast("Daily reward claimed! +$reward coins")
    }

    fun claimMission(missionId: String) {
        val p = _profile.value
        val m = p.missions.firstOrNull { it.id == missionId } ?: return
        if (m.claimed || m.progress < m.target) return
        val next = p.copy(
            coins = p.coins + m.rewardCoins,
            xp = p.xp + m.rewardXp,
            missions = p.missions.map { if (it.id == missionId) it.copy(claimed = true) else it }
        )
        saveProfile(next)
        audio.playSound(SoundEvent.COIN)
        showToast("+${m.rewardCoins} coins & +${m.rewardXp} XP!")
    }

    fun updateSettings(settings: SettingsState) {
        audio.updateSettings(settings)
        saveProfile(_profile.value.copy(settings = settings))
    }

    fun getLeaderboard(): List<LeaderboardEntry> {
        val p = _profile.value
        val combined = GameCatalog.seedLeaderboard.toMutableList()
        combined.add(
            LeaderboardEntry(
                rank = 0,
                name = p.playerName,
                characterId = p.customization.characterId,
                crowns = p.crowns,
                wins = p.totalWins,
                bestTimeSec = if (p.bestRaceTimeSec > 0f) p.bestRaceTimeSec else 99.9f,
                isPlayer = true
            )
        )
        return combined.sortedWith(compareByDescending<LeaderboardEntry> { it.crowns }.thenByDescending { it.wins }.thenBy { it.bestTimeSec })
            .mapIndexed { idx, e -> e.copy(rank = idx + 1) }
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
        viewModelScope.launch {
            delay(2200L)
            if (_toastMessage.value == msg) _toastMessage.value = null
        }
    }

    private fun saveProfile(p: PlayerProfileData) {
        _profile.value = p
        syncRendererWithProfile(p)
        repo.save(p)
    }

    override fun onCleared() {
        super.onCleared()
        audio.release()
        lanEngine.shutdown()
    }
}
