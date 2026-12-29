package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.GameCatalog
import com.example.game.data.PlayerProfileData
import com.example.game.level.LevelGenerator
import com.example.game.model.*
import com.example.game.viewmodel.GameViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun LobbyOverlay(
    vm: GameViewModel,
    profile: PlayerProfileData,
    selectedMode: GameMode,
    selectedLevel: Int,
    selectedDifficulty: AiDifficulty
) {
    val arch = GameCatalog.characterById(profile.customization.characterId)
    val pulse = rememberInfiniteTransition(label = "playPulse")
    val playScale by pulse.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount ->
                    vm.rotateLobbyCharacter(dragAmount * 0.65f)
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // TOP BAR: Profile, Title, Currencies, Quick Action Icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(PartyNavy.copy(alpha = 0.85f))
                    .border(2.dp, PartyCyan, RoundedCornerShape(50))
                    .clickable { vm.navigateTo(ScreenRoute.PROFILE) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("profile_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(profile.customization.bodyColorHex))
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("L${profile.playerLevel}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(profile.playerName, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                    LinearProgressIndicator(
                        progress = { profile.xpInCurrentLevel.toFloat() / profile.xpPerLevel },
                        modifier = Modifier.width(68.dp).height(5.dp).clip(RoundedCornerShape(3.dp)),
                        color = PartyYellow,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            // Coins & Crowns
            CurrencyBadge(profile.coins.toString(), Icons.Rounded.MonetizationOn, PartyYellow)
            Spacer(Modifier.width(8.dp))
            CurrencyBadge(profile.crowns.toString(), Icons.Rounded.EmojiEvents, PartyOrange)

            Spacer(Modifier.weight(1f))

            // Top-right Icon Actions
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LobbyIconChip(Icons.Rounded.CardGiftcard, "Daily", !profile.dailyClaimedToday, PartyPink, "daily_button") {
                    vm.navigateTo(ScreenRoute.DAILY_REWARDS)
                }
                LobbyIconChip(Icons.Rounded.Leaderboard, "Ranks", false, PartyCyan, "leaderboard_button") {
                    vm.navigateTo(ScreenRoute.LEADERBOARD)
                }
                LobbyIconChip(Icons.Rounded.Settings, "Settings", false, PartyPurple, "settings_button") {
                    vm.navigateTo(ScreenRoute.SETTINGS)
                }
            }
        }

        // CENTER-LEFT: Game Logo + Character Nameplate (drag anywhere to spin!)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 14.dp)
        ) {
            Text(
                "PAGAL PARTY 2",
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp),
                color = PartyYellow,
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(PartyPink, PartyPurple)))
                    .border(2.5.dp, Color.White, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "CRAZY RAGDOLL SHOWDOWN  •  Drag Hero to Spin",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(PartyNavy.copy(alpha = 0.72f))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartyButton(
                    text = "Customize (${arch.name})",
                    icon = Icons.Rounded.Checkroom,
                    topColor = PartyCyan,
                    bottomColor = PartyCyanDark,
                    textColor = Color.White,
                    height = 48.dp,
                    tag = "customize_button",
                    onClick = { vm.navigateTo(ScreenRoute.CUSTOMIZE) }
                )
                PartyButton(
                    text = "Shop",
                    icon = Icons.Rounded.Storefront,
                    topColor = PartyPink,
                    bottomColor = PartyPinkDark,
                    textColor = Color.White,
                    height = 48.dp,
                    tag = "shop_button",
                    onClick = { vm.navigateTo(ScreenRoute.SHOP) }
                )
            }
        }

        // RIGHT SIDE: Main Action Stack (Play, Modes, Levels, Multiplayer, Tournament)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .widthIn(min = 215.dp, max = 250.dp)
                .padding(top = 42.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Active mode/level summary chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PartyNavy.copy(alpha = 0.85f))
                    .border(1.8.dp, PartyYellow, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(selectedMode.title, style = MaterialTheme.typography.titleMedium, color = PartyYellow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Level $selectedLevel • ${selectedDifficulty.title} AI", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                }
                Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = PartyCyan, modifier = Modifier.size(20.dp))
            }

            // Huge PLAY button!
            PartyButton(
                text = "PLAY NOW",
                icon = Icons.Rounded.PlayArrow,
                topColor = PartyGreen,
                bottomColor = PartyGreenDark,
                textColor = PartyNavy,
                height = 58.dp,
                tag = "play_button",
                modifier = Modifier.fillMaxWidth().scale(playScale),
                onClick = { vm.startQuickPlay(practice = false) }
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartyButton(
                    text = "Modes",
                    icon = Icons.Rounded.Dashboard,
                    topColor = PartyPurple,
                    bottomColor = PartyPurpleDark,
                    textColor = Color.White,
                    height = 48.dp,
                    tag = "modes_button",
                    modifier = Modifier.weight(1f),
                    onClick = { vm.navigateTo(ScreenRoute.GAME_MODES) }
                )
                PartyButton(
                    text = "Levels",
                    icon = Icons.Rounded.Map,
                    topColor = PartyOrange,
                    bottomColor = PartyOrangeDark,
                    textColor = Color.White,
                    height = 48.dp,
                    tag = "levels_button",
                    modifier = Modifier.weight(1f),
                    onClick = { vm.navigateTo(ScreenRoute.LEVEL_SELECT) }
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartyButton(
                    text = "LAN Multi",
                    icon = Icons.Rounded.Wifi,
                    topColor = PartyCyan,
                    bottomColor = PartyCyanDark,
                    textColor = PartyNavy,
                    height = 48.dp,
                    tag = "multiplayer_button",
                    modifier = Modifier.weight(1f),
                    onClick = { vm.navigateTo(ScreenRoute.MULTIPLAYER) }
                )
                PartyButton(
                    text = "Cup",
                    icon = Icons.Rounded.EmojiEvents,
                    topColor = PartyYellow,
                    bottomColor = PartyGoldDark,
                    textColor = PartyNavy,
                    height = 48.dp,
                    tag = "tournament_button",
                    modifier = Modifier.weight(1f),
                    onClick = { vm.startTournament() }
                )
            }
        }
    }
}

@Composable
private fun LobbyIconChip(
    icon: ImageVector,
    label: String,
    badge: Boolean,
    color: Color,
    tag: String,
    onClick: () -> Unit
) {
    Box(modifier = Modifier.testTag(tag)) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .clip(CircleShape)
                .background(color)
                .border(2.dp, Color.White, CircleShape)
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        if (badge) {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(PartyYellow)
                    .border(1.5.dp, PartyNavy, CircleShape)
            )
        }
    }
}

@Composable
fun GameModesScreen(
    vm: GameViewModel,
    selectedMode: GameMode,
    selectedDifficulty: AiDifficulty
) {
    ModalScreenShell(
        title = "GAME MODES",
        subtitle = "Pick a showdown mode & AI difficulty",
        onBack = { vm.navigateTo(ScreenRoute.LOBBY) }
    ) {
        // AI difficulty selector strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("AI Bots:", style = MaterialTheme.typography.titleMedium, color = Color.White)
            AiDifficulty.entries.forEach { d ->
                val active = d == selectedDifficulty
                FilterChip(
                    selected = active,
                    onClick = { vm.selectDifficulty(d) },
                    label = { Text(d.title, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PartyYellow,
                        selectedLabelColor = PartyNavy,
                        containerColor = PartyNavyLight,
                        labelColor = Color.White
                    )
                )
            }
            Spacer(Modifier.weight(1f))
            PartyButton(
                text = "Practice Solo",
                icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                topColor = PartyCyan,
                bottomColor = PartyCyanDark,
                height = 48.dp,
                tag = "practice_button",
                onClick = { vm.startQuickPlay(practice = true) }
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 210.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(GameMode.entries) { mode ->
                val active = mode == selectedMode
                val grad = when (mode) {
                    GameMode.CRAZY_RACE -> listOf(Color(0xFF00D4FF), Color(0xFF0077B6))
                    GameMode.LAST_MAN_STANDING -> listOf(Color(0xFFFF59B0), Color(0xFFC2185B))
                    GameMode.SURVIVAL_CHALLENGE -> listOf(Color(0xFFFF9100), Color(0xFFD84315))
                    GameMode.TEAM_BATTLE -> listOf(Color(0xFF7C4DFF), Color(0xFF4A148C))
                    GameMode.CROWN_CHALLENGE -> listOf(Color(0xFFFFD600), Color(0xFFFF8F00))
                }
                val icon = when (mode) {
                    GameMode.CRAZY_RACE -> Icons.AutoMirrored.Rounded.DirectionsRun
                    GameMode.LAST_MAN_STANDING -> Icons.Rounded.Shield
                    GameMode.SURVIVAL_CHALLENGE -> Icons.Rounded.Timer
                    GameMode.TEAM_BATTLE -> Icons.Rounded.Groups
                    GameMode.CROWN_CHALLENGE -> Icons.Rounded.EmojiEvents
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.verticalGradient(grad))
                        .border(if (active) 3.5.dp else 1.5.dp, if (active) PartyYellow else Color.White.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                        .clickable {
                            vm.selectMode(mode)
                            vm.launchMatch(
                                levelNumber = if (mode == GameMode.CRAZY_RACE) vm.selectedLevel.value else 1,
                                mode = mode,
                                practice = false,
                                tournament = false
                            )
                        }
                        .padding(14.dp)
                ) {
                    Column {
                        Icon(icon, contentDescription = mode.title, tint = Color.White, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(mode.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(mode.subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f), maxLines = 2)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (active) "TAP TO LAUNCH" else "PLAY MODE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = PartyNavy,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.92f))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LevelSelectScreen(
    vm: GameViewModel,
    profile: PlayerProfileData
) {
    ModalScreenShell(
        title = "30 OBSTACLE LEVELS",
        subtitle = "Unlocked ${profile.highestUnlockedLevel}/30  •  Tap any unlocked level to play!",
        onBack = { vm.navigateTo(ScreenRoute.LOBBY) }
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 118.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items((1..30).toList()) { lvl ->
                val def = remember(lvl) { LevelGenerator.generate(lvl, GameMode.CRAZY_RACE) }
                val unlocked = lvl <= profile.highestUnlockedLevel
                val prog = profile.levelProgress[lvl]
                val tierColor = when (lvl) {
                    in 1..3 -> PartyGreen
                    in 4..7 -> PartyCyan
                    in 8..12 -> PartyOrange
                    in 13..18 -> PartyPurple
                    in 19..24 -> PartyPink
                    else -> PartyYellow
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (unlocked) Color(0xCC241C5C) else Color(0x88141033))
                        .border(2.dp, if (unlocked) tierColor else Color.Gray.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .clickable(enabled = unlocked) {
                            vm.launchMatch(lvl, GameMode.CRAZY_RACE, practice = false, tournament = false)
                        }
                        .padding(10.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!unlocked) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = Color.LightGray, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                "#$lvl",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (unlocked) tierColor else Color.LightGray
                            )
                        }
                        Text(
                            def.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(def.tierName, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = Color.White.copy(alpha = 0.65f))
                        Spacer(Modifier.height(4.dp))
                        Row {
                            val stars = prog?.stars ?: 0
                            for (s in 1..3) {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (s <= stars) PartyYellow else Color.White.copy(alpha = 0.2f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        if (prog != null && prog.bestTimeSec > 0f) {
                            Text(String.format(Locale.US, "%.1fs", prog.bestTimeSec), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PartyCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MultiplayerLanScreen(
    vm: GameViewModel,
    profile: PlayerProfileData
) {
    val rooms by vm.lanEngine.discoveredRooms.collectAsState()
    val currentRoom by vm.lanEngine.currentRoom.collectAsState()
    val peers by vm.lanEngine.peers.collectAsState()
    val status by vm.lanEngine.statusMessage.collectAsState()
    val isHost by vm.lanEngine.isHost.collectAsState()
    val localIp by vm.localIp.collectAsState()

    var joinIp by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var hostMode by remember { mutableStateOf(GameMode.CRAZY_RACE) }
    var hostLevel by remember { mutableIntStateOf(1) }

    ModalScreenShell(
        title = "LAN MULTIPLAYER (UP TO 16 PLAYERS)",
        subtitle = "Real Wi-Fi / Hotspot UDP+TCP networking  •  IP: $localIp",
        onBack = { vm.navigateTo(ScreenRoute.LOBBY) }
    ) {
        val room = currentRoom
        if (room != null) {
            // Inside room lobby!
            GlassPanel(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("ROOM CODE: ${room.roomCode}", style = MaterialTheme.typography.headlineMedium, color = PartyYellow)
                        Text("${room.mode.title} • Level ${room.levelNumber} • ${peers.size}/16 Players", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                        Text(status, style = MaterialTheme.typography.labelSmall, color = PartyCyan)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isHost) {
                            PartyButton(
                                text = "START MATCH",
                                icon = Icons.Rounded.PlayArrow,
                                topColor = PartyGreen,
                                bottomColor = PartyGreenDark,
                                onClick = { vm.lanEngine.startHostedMatch() }
                            )
                        }
                        PartyButton(
                            text = "Leave",
                            topColor = PartyRed,
                            bottomColor = PartyPinkDark,
                            textColor = Color.White,
                            onClick = { vm.lanEngine.leaveRoom() }
                        )
                    }
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 140.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(peers) { peer ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(PartyNavyLight)
                            .border(2.dp, Color(peer.colorHex), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(26.dp).clip(CircleShape).background(Color(peer.colorHex)))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(peer.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                            Text(if (peer.isHost) "HOST" else "READY", style = MaterialTheme.typography.labelSmall, color = PartyYellow)
                        }
                    }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Host a Room
                GlassPanel(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("HOST ROOM", style = MaterialTheme.typography.titleLarge, color = PartyYellow)
                        Text("Creates a private 5-char room code & broadcasts on LAN.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(GameMode.CRAZY_RACE, GameMode.LAST_MAN_STANDING, GameMode.CROWN_CHALLENGE).forEach { m ->
                                FilterChip(
                                    selected = hostMode == m,
                                    onClick = { hostMode = m },
                                    label = { Text(m.title.split(" ").first()) }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Level: $hostLevel", color = Color.White, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(8.dp))
                            Slider(value = hostLevel.toFloat(), onValueChange = { hostLevel = it.toInt() }, valueRange = 1f..30f, steps = 28, modifier = Modifier.weight(1f))
                        }
                        PartyButton(
                            text = "CREATE ROOM",
                            icon = Icons.Rounded.AddCircle,
                            topColor = PartyGreen,
                            bottomColor = PartyGreenDark,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { vm.lanEngine.hostRoom(profile.playerName, profile.customization, hostLevel, hostMode) }
                        )
                        Text(status, style = MaterialTheme.typography.labelSmall, color = PartyCyan)
                    }
                }

                // Join Room by Code/IP or Discovered List
                GlassPanel(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("JOIN ROOM", style = MaterialTheme.typography.titleLarge, color = PartyCyan)
                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = PartyCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                            focusedLabelColor = PartyCyan,
                            unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
                            cursorColor = PartyYellow
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = joinIp,
                                onValueChange = { joinIp = it },
                                label = { Text("Host IP") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = joinCode,
                                onValueChange = { joinCode = it.uppercase().take(5) },
                                label = { Text("Code") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                        PartyButton(
                            text = "CONNECT",
                            icon = Icons.AutoMirrored.Rounded.Login,
                            topColor = PartyCyan,
                            bottomColor = PartyCyanDark,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { vm.lanEngine.joinRoomByIp(joinIp, joinCode, profile.playerName, profile.customization) }
                        )
                        Text("Nearby LAN Rooms (${rooms.size})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (rooms.isEmpty()) {
                                item {
                                    Text(
                                        "Scanning Wi-Fi hotspot... Start a host on another device or enter Host IP above.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.65f)
                                    )
                                }
                            } else {
                                items(rooms) { r ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(PartyNavy)
                                            .clickable { vm.lanEngine.joinRoomByIp(r.hostIp, r.roomCode, profile.playerName, profile.customization) }
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("${r.hostName}'s Room (${r.roomCode})", color = Color.White, style = MaterialTheme.typography.titleMedium)
                                            Text("${r.mode.title} • Lv.${r.levelNumber}", color = PartyCyan, style = MaterialTheme.typography.labelSmall)
                                        }
                                        Text("${r.playerCount}/16", color = PartyYellow, style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
