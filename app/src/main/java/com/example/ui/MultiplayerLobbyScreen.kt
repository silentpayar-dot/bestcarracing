package com.example.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ColyseusConnectionState
import com.example.model.RoomStatus
import com.example.model.TrackId
import com.example.model.WeatherMode
import com.example.monetization.AdMobBannerBar
import com.example.ui.theme.ChampionGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NitroEmerald
import com.example.ui.theme.RacingBorderGlow
import com.example.ui.theme.RacingCardElevated
import com.example.ui.theme.RacingCardSurface
import com.example.ui.theme.RacingDeepNavy
import com.example.ui.theme.RacingRed
import com.example.ui.theme.RacingVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GameViewModel

@Composable
fun MultiplayerLobbyScreen(
    viewModel: GameViewModel,
    friendsModeDefault: Boolean,
    onBack: () -> Unit,
    onLaunchMultiplayerRace: () -> Unit,
) {
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val racers by viewModel.activeRacers.collectAsStateWithLifecycle()
    val publicRooms by viewModel.publicRooms.collectAsStateWithLifecycle()
    val colyseusState by viewModel.colyseusState.collectAsStateWithLifecycle()
    val selectedTrack by viewModel.selectedTrack.collectAsStateWithLifecycle()
    val selectedWeather by viewModel.selectedWeather.collectAsStateWithLifecycle()
    val selectedLaps by viewModel.selectedLaps.collectAsStateWithLifecycle()
    val profile = viewModel.currentProfileOrNull()
    val context = LocalContext.current

    var roomCodeInput by remember { mutableStateOf("") }

    // Auto-transition into 3D race as soon as the host starts the room
    LaunchedEffect(activeRoom?.status) {
        if (activeRoom?.status == RoomStatus.RACING.name) {
            onLaunchMultiplayerRace()
        }
    }

    val pingMs = when (val s = colyseusState) {
        is ColyseusConnectionState.Connected -> s.latencyMs
        else -> 32
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RacingVoid, RacingDeepNavy)))
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (activeRoom != null) viewModel.leaveActiveRoom()
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(
                    text = if (friendsModeDefault) "PLAY WITH FRIENDS" else "ONLINE MULTIPLAYER",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NeonCyan,
                )
            }

            Surface(
                color = NitroEmerald.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, NitroEmerald.copy(alpha = 0.7f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Filled.Wifi, contentDescription = "Ping", tint = NitroEmerald, modifier = Modifier.size(15.dp))
                    Text("Ping: ${pingMs}ms", style = MaterialTheme.typography.labelSmall, color = NitroEmerald)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val room = activeRoom
            if (room == null) {
                // Matchmaking & Room Creation Controls
                Card(
                    colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
                    border = BorderStroke(1.dp, RacingBorderGlow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("TRACK & WEATHER SETUP", style = MaterialTheme.typography.labelLarge, color = ChampionGold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TrackId.entries.forEach { t ->
                                val sel = t == selectedTrack
                                Surface(
                                    color = if (sel) NeonCyan.copy(alpha = 0.22f) else RacingCardElevated,
                                    border = BorderStroke(1.dp, if (sel) NeonCyan else RacingBorderGlow),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { viewModel.selectTrack(t) },
                                ) {
                                    Text(
                                        text = t.displayName.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (sel) NeonCyan else TextPrimary,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WeatherMode.entries.forEach { w ->
                                val sel = w == selectedWeather
                                Surface(
                                    color = if (sel) ChampionGold.copy(alpha = 0.2f) else RacingCardElevated,
                                    border = BorderStroke(1.dp, if (sel) ChampionGold else RacingBorderGlow),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { viewModel.selectWeather(w) },
                                ) {
                                    Text(
                                        text = w.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (sel) ChampionGold else TextSecondary,
                                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("LAPS:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            (1..5).forEach { lapOpt ->
                                val sel = lapOpt == selectedLaps
                                Surface(
                                    color = if (sel) NitroEmerald.copy(alpha = 0.22f) else RacingCardElevated,
                                    border = BorderStroke(1.dp, if (sel) NitroEmerald else RacingBorderGlow),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { viewModel.selectLaps(lapOpt) }
                                        .testTag("lobby_laps_$lapOpt"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "$lapOpt",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (sel) NitroEmerald else TextPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { viewModel.quickRandomMatch() },
                                colors = ButtonDefaults.buttonColors(containerColor = NitroEmerald, contentColor = RacingVoid),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("random_match_button"),
                            ) {
                                Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("RANDOM MATCH", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Button(
                                onClick = { viewModel.createRoom(publicRoom = !friendsModeDefault) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = RacingVoid),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("create_room_button"),
                            ) {
                                Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(if (friendsModeDefault) "PRIVATE ROOM" else "CREATE ROOM", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Join Room by 6-char Code
                Card(
                    colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
                    border = BorderStroke(1.dp, RacingBorderGlow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("JOIN FRIEND'S ROOM BY CODE", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = roomCodeInput,
                                onValueChange = { roomCodeInput = it.uppercase().take(6) },
                                label = { Text("6-Char Code (e.g. AB12CD)") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("join_room_code_input"),
                            )
                            Button(
                                onClick = { viewModel.joinRoomByCode(roomCodeInput) },
                                colors = ButtonDefaults.buttonColors(containerColor = ChampionGold, contentColor = RacingVoid),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("join_room_button"),
                            ) {
                                Text("JOIN", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Open Public Rooms Browser (only real human rooms)
                Text("LIVE PUBLIC ROOMS (${publicRooms.size})", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                if (publicRooms.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
                        border = BorderStroke(1.dp, RacingBorderGlow),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Public, contentDescription = null, tint = TextMuted)
                            Text("No public rooms waiting right now.", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Tap Random Match or Create Room to open a live 2–8 player lobby.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                } else {
                    publicRooms.forEach { pub ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.joinRoomByCode(pub.roomCode) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = "${TrackId.fromId(pub.trackId).displayName} • ${pub.roomCode}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = "Players: ${pub.memberUids.size}/${pub.maxPlayers} • ${pub.laps} Laps • ${pub.weather}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                                Text("JOIN", style = MaterialTheme.typography.labelLarge, color = NitroEmerald)
                            }
                        }
                    }
                }
            } else {
                // Active Multiplayer Room Lobby (2-8 real human players)
                val isHost = room.hostUid == viewModel.currentUserId
                val meRacer = racers.firstOrNull { it.racerUid == viewModel.currentUserId }
                val readyToRace = racers.size >= 2

                Card(
                    colors = CardDefaults.cardColors(containerColor = RacingCardElevated),
                    border = BorderStroke(1.dp, NeonCyan),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("ROOM CODE: ${room.roomCode}", style = MaterialTheme.typography.headlineMedium, color = ChampionGold)
                                Text(
                                    text = "${TrackId.fromId(room.trackId).displayName} • ${room.weather} • ${room.laps} Laps",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NeonCyan,
                                )
                            }
                            Button(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join my Ultimate Racing 3D multiplayer race! Room Code: ${room.roomCode} (${TrackId.fromId(room.trackId).displayName})"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Invite Friends"))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = RacingVoid),
                                modifier = Modifier.testTag("invite_friends_button"),
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Invite", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("INVITE", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (!readyToRace) {
                            Text(
                                text = "Waiting for at least 2 real players to join (never substitutes AI bots in Online Multiplayer).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChampionGold,
                            )
                        }
                        if (isHost && room.status == RoomStatus.WAITING.name) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                TrackId.entries.forEach { t ->
                                    val sel = room.trackId == t.id
                                    Surface(
                                        color = if (sel) NeonCyan.copy(alpha = 0.22f) else RacingCardSurface,
                                        border = BorderStroke(1.dp, if (sel) NeonCyan else RacingBorderGlow),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { viewModel.selectTrack(t) },
                                    ) {
                                        Text(
                                            text = t.displayName.substringBefore(" "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (sel) NeonCyan else TextSecondary,
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                WeatherMode.entries.forEach { w ->
                                    val sel = room.weather == w.name
                                    Surface(
                                        color = if (sel) ChampionGold.copy(alpha = 0.2f) else RacingCardSurface,
                                        border = BorderStroke(1.dp, if (sel) ChampionGold else RacingBorderGlow),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { viewModel.selectWeather(w) },
                                    ) {
                                        Text(
                                            text = w.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (sel) ChampionGold else TextSecondary,
                                            modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp),
                                        )
                                    }
                                }
                                listOf(1, 3, 5).forEach { lapOpt ->
                                    val sel = room.laps.toInt() == lapOpt
                                    Surface(
                                        color = if (sel) NitroEmerald.copy(alpha = 0.2f) else RacingCardSurface,
                                        border = BorderStroke(1.dp, if (sel) NitroEmerald else RacingBorderGlow),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.clickable { viewModel.selectLaps(lapOpt) },
                                    ) {
                                        Text(
                                            text = "${lapOpt}L",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (sel) NitroEmerald else TextSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "PLAYERS IN LOBBY (${racers.size}/${room.maxPlayers})",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                )

                // Render up to 8 real player slots
                for (slot in 0 until room.maxPlayers.toInt().coerceIn(2, 8)) {
                    val racer = racers.getOrNull(slot)
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (racer != null) RacingCardSurface else RacingCardSurface.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.dp, if (racer != null) RacingBorderGlow else RacingBorderGlow.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (racer != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (racer.racerUid == room.hostUid) {
                                        Icon(Icons.Filled.WorkspacePremium, contentDescription = "Host", tint = ChampionGold, modifier = Modifier.size(20.dp))
                                    } else {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = "Player", tint = NeonCyan, modifier = Modifier.size(20.dp))
                                    }
                                    Text(
                                        text = "${racer.displayName} [${racer.countryCode}]",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                }
                                Text(
                                    text = if (racer.ready) "Ready" else "Not Ready",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (racer.ready) NitroEmerald else TextMuted,
                                )
                            } else {
                                Text("Waiting for Player...", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                            }
                        }
                    }
                }

                // Ready / Start Race / Leave
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.leaveActiveRoom() },
                        border = BorderStroke(1.dp, RacingRed),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("leave_room_button"),
                    ) {
                        Text("LEAVE ROOM", color = RacingRed, fontWeight = FontWeight.Bold)
                    }

                    if (isHost) {
                        Button(
                            onClick = { viewModel.startMultiplayerRace() },
                            enabled = readyToRace,
                            colors = ButtonDefaults.buttonColors(containerColor = NitroEmerald, contentColor = RacingVoid),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(50.dp)
                                .testTag("start_multiplayer_race_button"),
                        ) {
                            Icon(Icons.Filled.SportsScore, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text(if (readyToRace) "START RACE" else "NEED 2+ PLAYERS", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.toggleReady() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (meRacer?.ready == true) ChampionGold else NitroEmerald,
                                contentColor = RacingVoid,
                            ),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(50.dp)
                                .testTag("toggle_ready_button"),
                        ) {
                            Text(if (meRacer?.ready == true) "READY ✓" else "MARK READY", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        AdMobBannerBar(
            adsRemoved = (profile?.adsRemoved == true) || (profile?.vipUnlocked == true),
            onImpressionLogged = { viewModel.logBannerOrInterstitialImpression("BANNER") },
        )
    }
}
