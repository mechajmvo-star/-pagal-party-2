package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.*
import com.example.game.viewmodel.GameViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GameHudOverlay(
    vm: GameViewModel,
    hud: HudSnapshot,
    settings: SettingsState,
    matchResult: MatchResult?
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val density = LocalDensity.current.density
        val minY = (68f * density).toInt()
        val maxY = (hPx - 48f * density).toInt().coerceAtLeast(minY)
        val maxX = (wPx - 110f * density).toInt().coerceAtLeast(0)

        // Smooth Right-Side Camera Drag Layer (behind interactive buttons!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        vm.rotateGameplayCamera(drag.x, drag.y)
                    }
                }
        )

        // Projected 3D Floating Player Names & Nepali Comic Speech Bubbles
        hud.bubbles.forEach { b ->
            val ox = (b.screenX * wPx - 56f * density).roundToInt().coerceIn(0, maxX)
            val oy = (b.screenY * hPx - 40f * density).roundToInt().coerceIn(minY, maxY)
            Column(
                modifier = Modifier.offset { IntOffset(ox, oy) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (b.speechText.isNotEmpty()) {
                    Text(
                        b.speechText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = PartyNavy,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .border(1.5.dp, PartyPink, RoundedCornerShape(10.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (b.isLocalPlayer) PartyYellow.copy(alpha = 0.92f)
                            else if (hud.mode == GameMode.TEAM_BATTLE) (if (b.team == 0) PartyRed.copy(alpha = 0.85f) else Color(0xCC2979FF))
                            else PartyNavy.copy(alpha = 0.72f)
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (b.crownHolder) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = PartyYellow, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(2.dp))
                    }
                    Text(
                        b.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (b.isLocalPlayer) PartyNavy else Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        // Top Safe-Area HUD Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Rank & Mode Pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(PartyNavy.copy(alpha = 0.82f))
                        .border(2.dp, PartyYellow, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${hud.rank}/${hud.totalPlayers}",
                        style = MaterialTheme.typography.titleLarge,
                        color = PartyYellow
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            if (hud.isPractice) "PRACTICE • Lv.${hud.levelNumber}" else "${hud.mode.title} • Lv.${hud.levelNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(hud.levelName, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PartyCyan, maxLines = 1)
                    }
                }

                // Center Timer / Team Score
                if (hud.mode == GameMode.TEAM_BATTLE) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(PartyNavy.copy(alpha = 0.85f))
                            .border(2.dp, Color.White, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("RED ${hud.redScore}", style = MaterialTheme.typography.titleMedium, color = PartyRed)
                        Spacer(Modifier.width(10.dp))
                        Text("${hud.remainingSec.toInt()}s", style = MaterialTheme.typography.titleLarge, color = PartyYellow)
                        Spacer(Modifier.width(10.dp))
                        Text("${hud.blueScore} BLUE", style = MaterialTheme.typography.titleMedium, color = PartyCyan)
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(PartyNavy.copy(alpha = 0.82f))
                            .border(2.dp, PartyCyan, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = PartyCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(String.format(Locale.US, "%.1fs", hud.elapsedSec), style = MaterialTheme.typography.titleLarge, color = Color.White)
                        if (hud.mode == GameMode.LAST_MAN_STANDING || hud.mode == GameMode.SURVIVAL_CHALLENGE) {
                            Spacer(Modifier.width(10.dp))
                            Text("ALIVE ${hud.aliveCount}", style = MaterialTheme.typography.labelLarge, color = PartyGreen)
                        }
                    }
                }

                // Right: FPS, Taunt, Pause
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (settings.showFps) {
                        Text(
                            "${hud.fps} FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.fps >= 45) PartyGreen else PartyYellow,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(PartyNavy.copy(alpha = 0.72f))
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = { vm.onTauntPressed() },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PartyOrange)
                            .border(2.dp, Color.White, CircleShape)
                            .testTag("taunt_button")
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = "Nepali Voice", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { vm.pauseGame() },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PartyPink)
                            .border(2.dp, Color.White, CircleShape)
                            .testTag("pause_button")
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }

            // Course Progress Bar for Race / Crown modes
            if (hud.mode == GameMode.CRAZY_RACE || hud.mode == GameMode.CROWN_CHALLENGE) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(10.dp)
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(5.dp))
                        .background(PartyNavy.copy(alpha = 0.72f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(hud.progressFraction.coerceIn(0.03f, 1f))
                            .background(Brush.horizontalGradient(listOf(PartyCyan, PartyGreen, PartyYellow)))
                    )
                }
            }
        }

        // Big Nepali Comedy Speech Banner (bottom-center-top)
        AnimatedVisibility(
            visible = hud.activeSpeechBanner != null && hud.phase == GamePhase.PLAYING,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 74.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.94f))
                    .border(2.5.dp, PartyPink, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(hud.activeSpeechBanner ?: "", style = MaterialTheme.typography.titleLarge, color = PartyNavy)
                Text(hud.speechBannerSub ?: "", style = MaterialTheme.typography.labelSmall, color = PartyPinkDark)
            }
        }

        // Big Countdown Overlay (3 - 2 - 1 - GO!)
        if (hud.phase == GamePhase.COUNTDOWN) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (hud.countdownValue > 0) "${hud.countdownValue}" else "GO!",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 96.sp),
                    color = PartyYellow,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PartyPink.copy(alpha = 0.85f))
                        .border(5.dp, Color.White, CircleShape)
                        .padding(horizontal = 40.dp, vertical = 14.dp)
                )
            }
        }

        // Mobile Touch Controls (Swap supported + button scaling!)
        if (hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.COUNTDOWN) {
            val joyAlign = if (settings.swapControls) Alignment.BottomEnd else Alignment.BottomStart
            val btnAlign = if (settings.swapControls) Alignment.BottomStart else Alignment.BottomEnd
            val scale = settings.buttonScale

            VirtualJoystick(
                size = (132 * scale).dp,
                modifier = Modifier
                    .align(joyAlign)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                onMove = { x, z -> vm.setJoystick(x, z) }
            )

            Box(
                modifier = Modifier
                    .align(btnAlign)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .size((186 * scale).dp)
            ) {
                // Big JUMP button
                ActionRoundButton(
                    label = "JUMP",
                    icon = Icons.Rounded.ArrowUpward,
                    topColor = PartyGreen,
                    bottomColor = PartyGreenDark,
                    size = (88 * scale).dp,
                    tag = "jump_button",
                    onPress = { vm.onJumpPressed() },
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
                // DIVE button
                ActionRoundButton(
                    label = "DIVE",
                    icon = Icons.Rounded.FlightTakeoff,
                    topColor = PartyCyan,
                    bottomColor = PartyCyanDark,
                    size = (64 * scale).dp,
                    tag = "dive_button",
                    onPress = { vm.onDivePressed() },
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 6.dp)
                )
                // GRAB / SHOVE button
                ActionRoundButton(
                    label = "PUSH",
                    icon = Icons.Rounded.FrontHand,
                    topColor = PartyOrange,
                    bottomColor = PartyOrangeDark,
                    size = (64 * scale).dp,
                    tag = "grab_button",
                    onPress = { vm.triggerGrabPulse() },
                    modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 8.dp, start = 6.dp)
                )
            }
        }

        // Pause Modal
        if (hud.phase == GamePhase.PAUSED) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xAA120E36)),
                contentAlignment = Alignment.Center
            ) {
                GlassPanel(modifier = Modifier.width(340.dp)) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("PAUSED", style = MaterialTheme.typography.headlineLarge, color = PartyYellow)
                        PartyButton("RESUME", { vm.resumeGame() }, topColor = PartyGreen, bottomColor = PartyGreenDark, modifier = Modifier.fillMaxWidth())
                        PartyButton("RESTART", { vm.restartMatch() }, topColor = PartyCyan, bottomColor = PartyCyanDark, modifier = Modifier.fillMaxWidth())
                        PartyButton("MAIN LOBBY", { vm.returnToLobby() }, topColor = PartyPink, bottomColor = PartyPinkDark, textColor = Color.White, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Victory / Match Results Modal
        if (matchResult != null) {
            MatchResultOverlay(vm, matchResult)
        }
    }
}

@Composable
private fun MatchResultOverlay(vm: GameViewModel, result: MatchResult) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB120E36))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassPanel(modifier = Modifier.fillMaxWidth(0.88f).fillMaxHeight(0.90f)) {
            Row(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                // Left: Victory banner & rewards
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        if (result.won) Icons.Rounded.EmojiEvents else Icons.Rounded.Celebration,
                        contentDescription = null,
                        tint = if (result.won) PartyYellow else PartyCyan,
                        modifier = Modifier.size(62.dp)
                    )
                    Text(
                        if (result.won) "CHAMPION!" else "SHOWDOWN OVER",
                        style = MaterialTheme.typography.displayMedium,
                        color = if (result.won) PartyYellow else Color.White
                    )
                    Text(
                        if (result.teamWinner.isNotEmpty()) "${result.teamWinner} WINS!"
                        else "Rank #${result.rank} of ${result.totalPlayers}  •  ${String.format(Locale.US, "%.2fs", result.timeSec)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = PartyCyan
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CurrencyBadge("+${result.coinsEarned}", Icons.Rounded.MonetizationOn, PartyYellow)
                        CurrencyBadge("+${result.xpEarned} XP", Icons.Rounded.Bolt, PartyGreen)
                        if (result.crownsEarned > 0) {
                            CurrencyBadge("+${result.crownsEarned}", Icons.Rounded.EmojiEvents, PartyOrange)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (result.isTournament) {
                        PartyButton(
                            "NEXT CUP ROUND (${result.tournamentRound + 1}/3)",
                            { vm.continueTournament() },
                            topColor = PartyYellow, bottomColor = PartyGoldDark,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (result.mode == GameMode.CRAZY_RACE && result.levelNumber < 30) {
                        PartyButton(
                            "NEXT LEVEL (#${result.levelNumber + 1})",
                            { vm.nextLevel() },
                            topColor = PartyGreen, bottomColor = PartyGreenDark,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PartyButton("RETRY", { vm.restartMatch() }, topColor = PartyCyan, bottomColor = PartyCyanDark, modifier = Modifier.weight(1f))
                        PartyButton("LOBBY", { vm.returnToLobby() }, topColor = PartyPink, bottomColor = PartyPinkDark, textColor = Color.White, modifier = Modifier.weight(1f))
                    }
                }

                // Right: Standings
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Text("STANDINGS", style = MaterialTheme.typography.titleLarge, color = PartyYellow)
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(result.standings) { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (row.isLocalPlayer) PartyPink else PartyNavy)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("#${row.rank}", style = MaterialTheme.typography.titleMedium, color = PartyYellow, modifier = Modifier.width(34.dp))
                                Box(Modifier.size(16.dp).clip(CircleShape).background(Color(row.colorHex)))
                                Spacer(Modifier.width(8.dp))
                                Text(row.name, style = MaterialTheme.typography.bodyLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(row.scoreOrTime, style = MaterialTheme.typography.labelLarge, color = PartyCyan)
                            }
                        }
                    }
                }
            }
        }
    }
}
