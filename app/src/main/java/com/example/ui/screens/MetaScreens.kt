package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.data.GameCatalog
import com.example.game.data.PlayerProfileData
import com.example.game.model.*
import com.example.game.viewmodel.GameViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun CustomizeScreen(vm: GameViewModel, profile: PlayerProfileData) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Heroes", "Colors", "Outfits", "Hats", "Glasses", "Gear")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, drag -> vm.rotateLobbyCharacter(drag * 0.7f) }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        // Left side stays transparent so live spinning 3D hero stands in full view!
        Row(modifier = Modifier.align(Alignment.TopStart), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { vm.navigateTo(ScreenRoute.LOBBY) },
                modifier = Modifier.clip(CircleShape).background(PartyPink).border(2.dp, Color.White, CircleShape)
            ) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.width(10.dp))
            CurrencyBadge(profile.coins.toString(), Icons.Rounded.MonetizationOn, PartyYellow)
        }
        Text(
            "Drag to Rotate Hero",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .clip(RoundedCornerShape(8.dp))
                .background(PartyNavy.copy(alpha = 0.72f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )

        // Right-side wardrobe drawer
        GlassPanel(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.56f)
                .fillMaxHeight()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("CHARACTER STUDIO", style = MaterialTheme.typography.titleLarge, color = PartyYellow)
                Spacer(Modifier.height(6.dp))
                ScrollableTabRow(
                    selectedTabIndex = tab,
                    containerColor = Color.Transparent,
                    contentColor = PartyYellow,
                    edgePadding = 0.dp
                ) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = tab == idx,
                            onClick = { tab = idx },
                            text = { Text(label, style = MaterialTheme.typography.labelLarge) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (tab) {
                    0 -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(GameCatalog.characters) { ch ->
                            val owned = profile.unlockedCharacters.contains(ch.id)
                            val equipped = profile.customization.characterId == ch.id
                            ItemTile(
                                title = ch.name,
                                subtitle = if (equipped) "EQUIPPED" else if (owned) ch.tagline else "${ch.unlockCost} coins",
                                swatch = Color(ch.primaryColor),
                                active = equipped,
                                locked = !owned
                            ) { vm.selectOrBuyCharacter(ch) }
                        }
                    }
                    1 -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 68.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(GameCatalog.colorSwatches) { hex ->
                            val active = profile.customization.bodyColorHex == hex
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(if (active) 4.dp else 2.dp, if (active) Color.White else Color.White.copy(alpha = 0.35f), CircleShape)
                                    .clickable { vm.setBodyColor(hex) }
                            )
                        }
                    }
                    2 -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(OutfitType.entries) { item ->
                            val owned = profile.unlockedOutfits.contains(item.id)
                            val equipped = profile.customization.outfit == item
                            ItemTile(item.displayName, if (equipped) "EQUIPPED" else if (owned) "OWNED" else "${item.price} coins", Color(item.colorHex), equipped, !owned) {
                                vm.selectOrBuyOutfit(item)
                            }
                        }
                    }
                    3 -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(HatType.entries) { item ->
                            val owned = profile.unlockedHats.contains(item.id)
                            val equipped = profile.customization.hat == item
                            ItemTile(item.displayName, if (equipped) "EQUIPPED" else if (owned) "OWNED" else "${item.price} coins", PartyYellow, equipped, !owned) {
                                vm.selectOrBuyHat(item)
                            }
                        }
                    }
                    4 -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(GlassesType.entries) { item ->
                            val owned = profile.unlockedGlasses.contains(item.id)
                            val equipped = profile.customization.glasses == item
                            ItemTile(item.displayName, if (equipped) "EQUIPPED" else if (owned) "OWNED" else "${item.price} coins", PartyCyan, equipped, !owned) {
                                vm.selectOrBuyGlasses(item)
                            }
                        }
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(AccessoryType.entries) { item ->
                            val owned = profile.unlockedAccessories.contains(item.id)
                            val equipped = profile.customization.accessory == item
                            ItemTile(item.displayName, if (equipped) "EQUIPPED" else if (owned) "OWNED" else "${item.price} coins", PartyPink, equipped, !owned) {
                                vm.selectOrBuyAccessory(item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemTile(
    title: String,
    subtitle: String,
    swatch: Color,
    active: Boolean,
    locked: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) PartyPurple.copy(alpha = 0.85f) else PartyNavy.copy(alpha = 0.85f))
            .border(if (active) 2.5.dp else 1.dp, if (active) PartyYellow else Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(swatch)
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (locked) Icon(Icons.Rounded.Lock, contentDescription = null, tint = PartyNavy, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = if (active) PartyYellow else if (locked) PartyOrange else PartyGreen, maxLines = 1)
    }
}

@Composable
fun ShopScreen(vm: GameViewModel, profile: PlayerProfileData) {
    ModalScreenShell(
        title = "PARTY SHOP",
        subtitle = "Fair play cosmetics • No pay-to-win!",
        onBack = { vm.navigateTo(ScreenRoute.LOBBY) },
        trailing = { CurrencyBadge(profile.coins.toString(), Icons.Rounded.MonetizationOn, PartyYellow) }
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(GameCatalog.characters.filter { it.unlockCost > 0 }) { ch ->
                val owned = profile.unlockedCharacters.contains(ch.id)
                ShopCard(ch.name, "Character • ${ch.tagline}", Color(ch.primaryColor), ch.unlockCost, owned) {
                    vm.selectOrBuyCharacter(ch)
                }
            }
            items(OutfitType.entries.filter { it.price > 0 }) { item ->
                val owned = profile.unlockedOutfits.contains(item.id)
                ShopCard(item.displayName, "Outfit Costume", Color(item.colorHex), item.price, owned) {
                    vm.selectOrBuyOutfit(item)
                }
            }
            items(HatType.entries.filter { it.price > 0 }) { item ->
                val owned = profile.unlockedHats.contains(item.id)
                ShopCard(item.displayName, "3D Hat", PartyYellow, item.price, owned) {
                    vm.selectOrBuyHat(item)
                }
            }
            items(AccessoryType.entries.filter { it.price > 0 }) { item ->
                val owned = profile.unlockedAccessories.contains(item.id)
                ShopCard(item.displayName, "Back / Belt Gear", PartyPink, item.price, owned) {
                    vm.selectOrBuyAccessory(item)
                }
            }
        }
    }
}

@Composable
private fun ShopCard(title: String, tag: String, color: Color, price: Int, owned: Boolean, onClick: () -> Unit) {
    GlassPanel(modifier = Modifier.clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(color).border(2.dp, Color.White, CircleShape))
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
            Text(tag, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
            Spacer(Modifier.height(6.dp))
            Text(
                if (owned) "OWNED" else "$price Coins",
                style = MaterialTheme.typography.labelLarge,
                color = PartyNavy,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (owned) PartyGreen else PartyYellow)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun DailyRewardsScreen(vm: GameViewModel, profile: PlayerProfileData) {
    ModalScreenShell(
        title = "DAILY REWARDS & MISSIONS",
        subtitle = "Login Streak: Day ${profile.loginStreak}/7",
        onBack = { vm.navigateTo(ScreenRoute.LOBBY) },
        trailing = { CurrencyBadge(profile.coins.toString(), Icons.Rounded.MonetizationOn, PartyYellow) }
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GameCatalog.dailyRewards.forEachIndexed { idx, (coins, label) ->
                val day = idx + 1
                val isToday = day == profile.loginStreak
                val done = day < profile.loginStreak || (isToday && profile.dailyClaimedToday)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isToday && !done) PartyPink else if (done) PartyGreenDark.copy(alpha = 0.65f) else PartyNavyLight)
                        .border(2.dp, if (isToday) PartyYellow else Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
                    Spacer(Modifier.height(4.dp))
                    Icon(if (done) Icons.Rounded.CheckCircle else Icons.Rounded.MonetizationOn, contentDescription = null, tint = PartyYellow, modifier = Modifier.size(22.dp))
                    Text("+$coins", style = MaterialTheme.typography.titleMedium, color = PartyYellow)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        PartyButton(
            text = if (profile.dailyClaimedToday) "TODAY'S REWARD CLAIMED" else "CLAIM DAY ${profile.loginStreak} REWARD",
            enabled = !profile.dailyClaimedToday,
            topColor = PartyGreen,
            bottomColor = PartyGreenDark,
            modifier = Modifier.fillMaxWidth(),
            onClick = { vm.claimDailyReward() }
        )
        Spacer(Modifier.height(12.dp))
        Text("DAILY MISSIONS", style = MaterialTheme.typography.titleLarge, color = PartyCyan)
        Spacer(Modifier.height(6.dp))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(profile.missions) { m ->
                val ready = m.progress >= m.target && !m.claimed
                GlassPanel {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                            LinearProgressIndicator(
                                progress = { (m.progress.toFloat() / m.target).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(0.75f).height(8.dp).padding(top = 4.dp).clip(RoundedCornerShape(4.dp)),
                                color = PartyYellow,
                                trackColor = Color.White.copy(alpha = 0.2f)
                            )
                            Text("${m.progress}/${m.target} • +${m.rewardCoins} coins +${m.rewardXp} XP", style = MaterialTheme.typography.labelSmall, color = PartyCyan)
                        }
                        PartyButton(
                            text = if (m.claimed) "DONE" else if (ready) "CLAIM" else "PLAY",
                            enabled = !m.claimed,
                            topColor = if (ready) PartyGreen else PartyPurple,
                            bottomColor = if (ready) PartyGreenDark else PartyPurpleDark,
                            textColor = if (ready) PartyNavy else Color.White,
                            height = 48.dp,
                            onClick = {
                                if (ready) vm.claimMission(m.id) else vm.startQuickPlay()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(vm: GameViewModel, profile: PlayerProfileData) {
    var nameInput by remember { mutableStateOf(profile.playerName) }
    ModalScreenShell(
        title = "PLAYER PROFILE",
        subtitle = "Level ${profile.playerLevel}  •  ${profile.xp} Total XP",
        onBack = { vm.navigateTo(ScreenRoute.LOBBY) }
    ) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassPanel(modifier = Modifier.weight(0.95f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(14) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = PartyCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                            focusedLabelColor = PartyCyan,
                            unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
                            cursorColor = PartyYellow
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    PartyButton(
                        text = "Save Name",
                        topColor = PartyCyan,
                        bottomColor = PartyCyanDark,
                        height = 48.dp,
                        onClick = { vm.updatePlayerName(nameInput); vm.showToast("Name updated!") }
                    )
                    Spacer(Modifier.height(4.dp))
                    StatRow("Wins / Matches", "${profile.totalWins} / ${profile.totalMatches}")
                    StatRow("Crowns", "${profile.crowns}")
                    StatRow("Knockdowns", "${profile.totalKnockdowns}")
                    StatRow("Ragdoll Hits Survived", "${profile.totalRagdollHits}")
                    StatRow("Best Race Time", if (profile.bestRaceTimeSec > 0f) String.format(Locale.US, "%.2fs", profile.bestRaceTimeSec) else "--")
                }
            }
            GlassPanel(modifier = Modifier.weight(1.25f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("ACHIEVEMENTS", style = MaterialTheme.typography.titleLarge, color = PartyYellow)
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(profile.achievements) { a ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (a.unlocked) PartyGreenDark.copy(alpha = 0.55f) else PartyNavy)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (a.unlocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (a.unlocked) PartyYellow else Color.Gray
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(a.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(a.description, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                                }
                                Text("+${a.rewardCoins}", style = MaterialTheme.typography.titleMedium, color = PartyYellow)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.78f))
        Text(value, style = MaterialTheme.typography.titleMedium, color = PartyYellow)
    }
}

@Composable
fun LeaderboardScreen(vm: GameViewModel, profile: PlayerProfileData) {
    val entries = remember(profile) { vm.getLeaderboard() }
    ModalScreenShell(
        title = "LEADERBOARD",
        subtitle = "Top Ragdoll Champions by Crowns & Wins",
        onBack = { vm.navigateTo(ScreenRoute.LOBBY) }
    ) {
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(entries) { e ->
                val bg = if (e.isPlayer) Brush.horizontalGradient(listOf(PartyPink, PartyPurple)) else Brush.horizontalGradient(listOf(PartyNavyLight, PartyNavy))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .border(if (e.isPlayer) 2.dp else 1.dp, if (e.isPlayer) PartyYellow else Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("#${e.rank}", style = MaterialTheme.typography.headlineMedium, color = if (e.rank <= 3) PartyYellow else Color.White, modifier = Modifier.width(48.dp))
                    Text(e.name + if (e.isPlayer) " (YOU)" else "", style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.weight(1f))
                    Text("${e.wins} Wins", style = MaterialTheme.typography.bodyLarge, color = PartyCyan, modifier = Modifier.width(78.dp))
                    CurrencyBadge(e.crowns.toString(), Icons.Rounded.EmojiEvents, PartyYellow)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: GameViewModel, profile: PlayerProfileData) {
    val s = profile.settings
    ModalScreenShell(
        title = "SETTINGS",
        subtitle = "Graphics, audio, Nepali voice & touch controls",
        onBack = { vm.navigateTo(ScreenRoute.LOBBY) }
    ) {
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                GlassPanel {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Graphics Quality", style = MaterialTheme.typography.titleLarge, color = PartyYellow)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GraphicsQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = s.graphicsQuality == q,
                                    onClick = { vm.updateSettings(s.copy(graphicsQuality = q)) },
                                    label = { Text(q.title) }
                                )
                            }
                        }
                    }
                }
            }
            item {
                GlassPanel {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Audio & Nepali Comedy Voice", style = MaterialTheme.typography.titleLarge, color = PartyCyan)
                        SliderRow("Music Volume", s.musicVolume) { vm.updateSettings(s.copy(musicVolume = it)) }
                        SliderRow("SFX Volume", s.sfxVolume) { vm.updateSettings(s.copy(sfxVolume = it)) }
                        SliderRow("Voice Volume", s.voiceVolume) { vm.updateSettings(s.copy(voiceVolume = it)) }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Nepali Voice Lines (नेपाली आवाज)", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = s.nepaliVoiceEnabled, onCheckedChange = { vm.updateSettings(s.copy(nepaliVoiceEnabled = it)) })
                        }
                    }
                }
            }
            item {
                GlassPanel {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Touch Controls & Display", style = MaterialTheme.typography.titleLarge, color = PartyPink)
                        SliderRow("Camera Sensitivity", s.cameraSensitivity, 0.4f..2.0f) { vm.updateSettings(s.copy(cameraSensitivity = it)) }
                        SliderRow("Button Size", s.buttonScale, 0.8f..1.3f) { vm.updateSettings(s.copy(buttonScale = it)) }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Swap Left/Right Controls", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = s.swapControls, onCheckedChange = { vm.updateSettings(s.copy(swapControls = it)) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Show FPS Counter", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = s.showFps, onCheckedChange = { vm.updateSettings(s.copy(showFps = it)) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Haptic Vibration", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = s.vibrationEnabled, onCheckedChange = { vm.updateSettings(s.copy(vibrationEnabled = it)) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float> = 0f..1f, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color.White, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(160.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text("${(value * 100).toInt()}%", color = PartyYellow, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(48.dp))
    }
}
