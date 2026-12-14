package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.CarCatalog
import com.example.model.TrackId
import com.example.model.UserProfile
import com.example.monetization.AdMobBannerBar
import com.example.ui.theme.ChampionGold
import com.example.ui.theme.GarageViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NitroEmerald
import com.example.ui.theme.RacingBorderGlow
import com.example.ui.theme.RacingCardElevated
import com.example.ui.theme.RacingCardSurface
import com.example.ui.theme.RacingDeepNavy
import com.example.ui.theme.RacingRed
import com.example.ui.theme.RacingVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.UiState

@Composable
fun HomeScreen(
    viewModel: GameViewModel,
    onPlayOnline: () -> Unit,
    onPlayWithFriends: () -> Unit,
    onSinglePlayer: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAdmin: () -> Unit,
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val selectedTrack by viewModel.selectedTrack.collectAsStateWithLifecycle()
    val selectedWeather by viewModel.selectedWeather.collectAsStateWithLifecycle()
    val myRooms by viewModel.myActiveRooms.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context.findActivity()

    val profile = (profileState as? UiState.Success)?.data ?: UserProfile(userId = viewModel.currentUserId)
    val selectedCar = CarCatalog.byId(profile.selectedCarId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(RacingVoid, RacingDeepNavy, Color(0xFF050814))
                )
            )
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top HUD Bar: Coins + VIP + Profile + Settings + Admin
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = RacingCardSurface,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ChampionGold.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .clickable(onClick = onOpenShop)
                            .testTag("coins_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.MonetizationOn, contentDescription = "Coins", tint = ChampionGold, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${profile.coins}",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChampionGold,
                            )
                            Text("+", color = NitroEmerald, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (profile.vipUnlocked) {
                        Surface(
                            color = ChampionGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ChampionGold),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Filled.WorkspacePremium, contentDescription = "VIP", tint = ChampionGold, modifier = Modifier.size(15.dp))
                                Text("VIP", style = MaterialTheme.typography.labelSmall, color = ChampionGold)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (viewModel.isAdminUser) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier.testTag("admin_dashboard_button"),
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = "Admin Dashboard", tint = ChampionGold)
                        }
                    }
                    IconButton(onClick = onOpenProfile, modifier = Modifier.testTag("top_profile_button")) {
                        Icon(Icons.Filled.Person, contentDescription = "Profile", tint = NeonCyan)
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("top_settings_button")) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = TextPrimary)
                    }
                }
            }

            // Hero Artwork Banner matching mockup
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(195.dp)
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_banner),
                    contentDescription = "Ultimate Racing 3D Supercars",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x99060A17),
                                    Color(0x22060A17),
                                    Color(0xDD060A17),
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = RacingRed,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "ONLINE MULTIPLAYER",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Text(
                            text = "${profile.displayName} • Lv.${profile.level}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Column {
                        Text(
                            text = "ULTIMATE RACING 3D",
                            style = MaterialTheme.typography.headlineLarge,
                            color = ChampionGold,
                        )
                        Text(
                            text = "${selectedCar.name} • ${selectedTrack.displayName} (${selectedWeather.label})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NeonCyan,
                        )
                    }
                }
            }

            // Reconnect Banner if active room exists
            if (myRooms.isNotEmpty()) {
                val room = myRooms.first()
                Card(
                    colors = CardDefaults.cardColors(containerColor = NitroEmerald.copy(alpha = 0.16f)),
                    border = BorderStroke(1.dp, NitroEmerald),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ACTIVE ROOM FOUND (${room.roomCode})", style = MaterialTheme.typography.labelLarge, color = NitroEmerald)
                            Text("Tap Reconnect to rejoin your live race session.", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        Button(
                            onClick = {
                                viewModel.reconnectToRoom(room.id)
                                onPlayOnline()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NitroEmerald, contentColor = RacingVoid),
                            modifier = Modifier.testTag("reconnect_room_button"),
                        ) {
                            Text("RECONNECT", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Primary Menu Actions
            RacingPrimaryButton(
                title = "PLAY ONLINE",
                subtitle = "Real 2–8 player matchmaking & live positions",
                icon = Icons.Filled.PlayArrow,
                gradientColors = listOf(NitroEmerald, Color(0xFF0C8C3D)),
                contentColor = RacingVoid,
                testTag = "play_online_button",
                onClick = onPlayOnline,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RacingCompactActionCard(
                    title = "WITH FRIENDS",
                    subtitle = "Private Room",
                    icon = Icons.Filled.Groups,
                    accent = NeonCyan,
                    modifier = Modifier.weight(1f),
                    testTag = "play_friends_button",
                    onClick = onPlayWithFriends,
                )
                RacingCompactActionCard(
                    title = "SINGLE PLAYER",
                    subtitle = "3D Circuit vs AI",
                    icon = Icons.Filled.SportsEsports,
                    accent = RacingRed,
                    modifier = Modifier.weight(1f),
                    testTag = "single_player_button",
                    onClick = onSinglePlayer,
                )
            }

            RacingPrimaryButton(
                title = "3D CAR GARAGE",
                subtitle = "${selectedCar.name} • Upgrade Speed, Nitro & Paint",
                icon = Icons.Filled.DirectionsCar,
                gradientColors = listOf(GarageViolet, Color(0xFF4F28B8)),
                contentColor = Color.White,
                testTag = "garage_button",
                onClick = onOpenGarage,
            )

            // Track, Weather & Laps Quick Selector Strip
            val selectedLaps by viewModel.selectedLaps.collectAsStateWithLifecycle()
            Text("RACING TRACK, WEATHER & LAPS", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TrackId.entries.forEach { track ->
                    val selected = track == selectedTrack
                    Surface(
                        color = if (selected) NeonCyan.copy(alpha = 0.2f) else RacingCardSurface,
                        border = BorderStroke(1.dp, if (selected) NeonCyan else RacingBorderGlow),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { viewModel.selectTrack(track) }
                            .testTag("track_chip_${track.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = track.displayName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) NeonCyan else TextPrimary,
                                maxLines = 1,
                            )
                            Text(
                                text = track.displayName.substringAfter(" "),
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 11.sp,
                                color = TextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                com.example.model.WeatherMode.entries.forEach { weather ->
                    val sel = weather == selectedWeather
                    Surface(
                        color = if (sel) ChampionGold.copy(alpha = 0.2f) else RacingCardSurface,
                        border = BorderStroke(1.dp, if (sel) ChampionGold else RacingBorderGlow),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { viewModel.selectWeather(weather) }
                            .testTag("home_weather_${weather.name}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = weather.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sel) ChampionGold else TextSecondary,
                            )
                        }
                    }
                }
                listOf(1, 3, 5).forEach { lapCount ->
                    val sel = selectedLaps == lapCount
                    Surface(
                        color = if (sel) NitroEmerald.copy(alpha = 0.2f) else RacingCardSurface,
                        border = BorderStroke(1.dp, if (sel) NitroEmerald else RacingBorderGlow),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable { viewModel.selectLaps(lapCount) }
                            .testTag("home_laps_$lapCount"),
                    ) {
                        Text(
                            text = "${lapCount}L",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sel) NitroEmerald else TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // Rewarded Video Free Coins CTA
            Card(
                colors = CardDefaults.cardColors(containerColor = RacingCardElevated),
                border = BorderStroke(1.dp, ChampionGold.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.watchRewardedVideoForCoins(activity, 250L) }
                    .testTag("watch_rewarded_home_button"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ChampionGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = "Watch Video", tint = ChampionGold)
                        }
                        Column {
                            Text("FREE +250 RACING COINS", style = MaterialTheme.typography.titleMedium, color = ChampionGold)
                            Text("Watch a short AdMob rewarded video", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    Text("WATCH", style = MaterialTheme.typography.labelLarge, color = NitroEmerald)
                }
            }

            // Bottom Menu Grid: Leaderboard, Shop, Settings, Profile
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BottomMenuTile("Leaderboard", Icons.Filled.EmojiEvents, ChampionGold, Modifier.weight(1f), "menu_leaderboard", onOpenLeaderboard)
                BottomMenuTile("Shop", Icons.Filled.ShoppingCart, NitroEmerald, Modifier.weight(1f), "menu_shop", onOpenShop)
                BottomMenuTile("Settings", Icons.Filled.Settings, NeonCyan, Modifier.weight(1f), "menu_settings", onOpenSettings)
                BottomMenuTile("Profile", Icons.Filled.Person, TextPrimary, Modifier.weight(1f), "menu_profile", onOpenProfile)
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        // Dedicated non-overlapping AdMob Banner Ad slot
        AdMobBannerBar(
            adsRemoved = profile.adsRemoved || profile.vipUnlocked,
            onImpressionLogged = { viewModel.logBannerOrInterstitialImpression("BANNER") },
        )
    }
}

@Composable
private fun RacingPrimaryButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    contentColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(gradientColors))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(30.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.headlineMedium, color = contentColor)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = contentColor.copy(alpha = 0.85f))
                }
            }
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = contentColor)
        }
    }
}

@Composable
private fun RacingCompactActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier,
    testTag: String,
    onClick: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun BottomMenuTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier,
    testTag: String,
    onClick: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
        border = BorderStroke(1.dp, RacingBorderGlow),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
        }
    }
}
