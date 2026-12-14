package com.example.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.model.ControlScheme
import com.example.model.GraphicsQuality
import com.example.model.UserProfile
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
import com.example.viewmodel.UiState

@Composable
fun LeaderboardScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
) {
    val lbState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val profile = viewModel.currentProfileOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RacingVoid, RacingDeepNavy)))
            .statusBarsPadding()
    ) {
        TopScreenBar("GLOBAL LEADERBOARD", ChampionGold, onBack)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            when (val s = lbState) {
                is UiState.Loading -> CircularProgressIndicator(color = NeonCyan, modifier = Modifier.padding(top = 40.dp))
                is UiState.Error -> Text(s.message, color = RacingRed, modifier = Modifier.padding(top = 24.dp))
                is UiState.Success -> {
                    if (s.data.isEmpty()) {
                        Text("Finish a race to claim #1 on the global leaderboard!", color = TextSecondary, modifier = Modifier.padding(top = 24.dp))
                    } else {
                        LazyColumn(
                            modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(s.data, key = { _, item -> item.userId }) { index, entry ->
                                val isMe = entry.userId == viewModel.currentUserId
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isMe) RacingCardElevated else RacingCardSurface
                                    ),
                                    border = BorderStroke(1.dp, if (isMe) ChampionGold else RacingBorderGlow),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(
                                                text = "#${index + 1}",
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = if (index < 3) ChampionGold else TextSecondary,
                                            )
                                            Column {
                                                Text("${entry.displayName} [${entry.countryCode}]", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                                Text("Lv.${entry.level} • ${entry.wins} Wins • ${entry.racesCompleted} Races", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("${entry.rating} PTS", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                                            if (entry.bestLapMs > 0L) {
                                                Text("Best: ${entry.bestLapMs / 1000.0}s", style = MaterialTheme.typography.labelSmall, color = NitroEmerald)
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

        AdMobBannerBar(
            adsRemoved = (profile?.adsRemoved == true) || (profile?.vipUnlocked == true),
            onImpressionLogged = { viewModel.logBannerOrInterstitialImpression("BANNER") },
        )
    }
}

@Composable
fun ProfileScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: UserProfile(userId = viewModel.currentUserId)
    var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RacingVoid, RacingDeepNavy)))
            .statusBarsPadding()
    ) {
        TopScreenBar("DRIVER PROFILE", NeonCyan, onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!profile.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = profile.photoUrl,
                            contentDescription = "Driver Avatar",
                            modifier = Modifier.size(64.dp).clip(CircleShape),
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(64.dp).clip(CircleShape).background(RacingCardElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(34.dp))
                        }
                    }
                    Column {
                        Text(profile.displayName, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text("Level ${profile.level} • ${profile.xp} XP • [${profile.countryCode}]", style = MaterialTheme.typography.bodyMedium, color = ChampionGold)
                        Text("Cars Owned: ${profile.ownedCarIds.size}/5", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("WINS", "${profile.wins}", ChampionGold, Modifier.weight(1f))
                StatCard("RACES", "${profile.racesCompleted}", NeonCyan, Modifier.weight(1f))
                StatCard("COINS", "${profile.coins}", NitroEmerald, Modifier.weight(1f))
            }

            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it.take(30) },
                label = { Text("Racer Callsign") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
            )
            Button(
                onClick = { viewModel.updateDisplayName(nameInput) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = RacingVoid),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_profile_name_button"),
            ) {
                Text("SAVE CALLSIGN", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { performSignOut(credentialManager, scope, onSignedOut) },
                border = BorderStroke(1.dp, RacingRed),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = RacingRed)
                Spacer(Modifier.size(6.dp))
                Text("SIGN OUT", color = RacingRed, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val consentStatus by viewModel.adMobManager.consentStatusText.collectAsStateWithLifecycle()
    val privacyRequired by viewModel.adMobManager.privacyOptionsRequired.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    var serverUrlInput by remember(settings.colyseusServerUrl) { mutableStateOf(settings.colyseusServerUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RacingVoid, RacingDeepNavy)))
            .statusBarsPadding()
    ) {
        TopScreenBar("GAME SETTINGS", NeonCyan, onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
                border = BorderStroke(1.dp, RacingBorderGlow),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Engine & Nitro Sound Effects", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Real-time synthesized RPM & boost audio", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Switch(
                        checked = settings.soundEnabled,
                        onCheckedChange = { viewModel.setSoundEnabled(it) },
                        modifier = Modifier.testTag("sound_toggle"),
                    )
                }
            }

            Text("STEERING CONTROLS", style = MaterialTheme.typography.labelLarge, color = ChampionGold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlScheme.entries.forEach { scheme ->
                    val sel = settings.controlScheme == scheme
                    Surface(
                        color = if (sel) NeonCyan.copy(alpha = 0.22f) else RacingCardSurface,
                        border = BorderStroke(1.dp, if (sel) NeonCyan else RacingBorderGlow),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).clickable { viewModel.setControlScheme(scheme) },
                    ) {
                        Text(
                            text = scheme.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sel) NeonCyan else TextPrimary,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }

            Text("GRAPHICS QUALITY (DEVICE OPTIMIZATION)", style = MaterialTheme.typography.labelLarge, color = ChampionGold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GraphicsQuality.entries.forEach { q ->
                    val sel = settings.graphicsQuality == q
                    Surface(
                        color = if (sel) NitroEmerald.copy(alpha = 0.18f) else RacingCardSurface,
                        border = BorderStroke(1.dp, if (sel) NitroEmerald else RacingBorderGlow),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().clickable { viewModel.setGraphicsQuality(q) },
                    ) {
                        Text(
                            text = q.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (sel) NitroEmerald else TextPrimary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            Text("DEDICATED COLYSEUS MULTIPLAYER SERVER", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
            OutlinedTextField(
                value = serverUrlInput,
                onValueChange = { serverUrlInput = it },
                label = { Text("WebSocket Server URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    viewModel.setColyseusServerUrl(serverUrlInput)
                    viewModel.showBanner("Multiplayer server URL saved")
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = RacingVoid),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("SAVE SERVER URL", fontWeight = FontWeight.Bold)
            }

            Text("PRIVACY, UMP CONSENT & ADMOB", style = MaterialTheme.typography.labelLarge, color = ChampionGold)
            Text("Consent Status: $consentStatus", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            if (privacyRequired && activity != null) {
                OutlinedButton(
                    onClick = { viewModel.adMobManager.showPrivacyOptionsForm(activity) },
                    border = BorderStroke(1.dp, ChampionGold),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = ChampionGold)
                    Spacer(Modifier.size(6.dp))
                    Text("MANAGE AD PRIVACY CONSENT", color = ChampionGold)
                }
            }
            OutlinedButton(
                onClick = onOpenPrivacyPolicy,
                border = BorderStroke(1.dp, NeonCyan),
                modifier = Modifier.fillMaxWidth().testTag("privacy_policy_button"),
            ) {
                Icon(Icons.Filled.Policy, contentDescription = null, tint = NeonCyan)
                Spacer(Modifier.size(6.dp))
                Text("VIEW PRIVACY POLICY", color = NeonCyan)
            }
        }
    }
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RacingVoid, RacingDeepNavy)))
            .statusBarsPadding()
    ) {
        TopScreenBar("PRIVACY POLICY", NeonCyan, onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Ultimate Racing 3D Privacy Policy", style = MaterialTheme.typography.headlineMedium, color = ChampionGold)
            Text(
                "1. Authentication & Cloud Data: We use Firebase Authentication (Google Sign-In) and Cloud Firestore to store your racer callsign, garage cars, upgrades, virtual coin balance, and race leaderboard rankings.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
            )
            Text(
                "2. Online Multiplayer Telemetry: During online multiplayer races, your racer callsign, country code, car selection, and live race track coordinates are shared with other players in your active room.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
            )
            Text(
                "3. Advertising (Google AdMob & UMP Consent): Ultimate Racing 3D integrates the Google Mobile Ads SDK and Google User Messaging Platform (UMP) to serve banner, interstitial, and voluntary rewarded video advertisements. Where required by law (GDPR/EEA/UK/CCPA), your consent choice is respected.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
            )
            Text(
                "4. In-App Purchases: Optional digital items and VIP passes are processed securely through Google Play Billing. Payment details are handled exclusively by Google Play.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
            )
            Text(
                "5. Data Deletion & Support: Contact ${BuildConfig.ADMIN_EMAIL} to request account or data deletion.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
            )
        }
    }
}

@Composable
fun AdminDashboardScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
) {
    val statsState by viewModel.adminStats.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshAdminStats()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RacingVoid, RacingDeepNavy)))
            .statusBarsPadding()
    ) {
        TopScreenBar("OWNER ADMIN DASHBOARD", ChampionGold, onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = ChampionGold)
                    Text("LIVE FIRESTORE ANALYTICS", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                }
                IconButton(onClick = { viewModel.refreshAdminStats() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = TextPrimary)
                }
            }

            when (val s = statsState) {
                is UiState.Loading -> CircularProgressIndicator(color = NeonCyan)
                is UiState.Error -> Text(s.message, color = RacingRed)
                is UiState.Success -> {
                    val d = s.data
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatCard("PLAYERS", "${d.registeredPlayers}", NeonCyan, Modifier.weight(1f))
                        StatCard("ACTIVE 24H", "${d.dailyActiveUsers}", NitroEmerald, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatCard("TOTAL RACES", "${d.totalRacesCompleted}", ChampionGold, Modifier.weight(1f))
                        StatCard("AD IMPRESSIONS", "${d.adImpressions}", NeonCyan, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatCard("REWARDED ADS", "${d.rewardedCompletions}", NitroEmerald, Modifier.weight(1f))
                        StatCard("IAP PURCHASES", "${d.iapPurchases}", ChampionGold, Modifier.weight(1f))
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = RacingCardElevated),
                border = BorderStroke(1.dp, ChampionGold.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ChampionGold)
                        Text("ADMOB REVENUE REPORTING", style = MaterialTheme.typography.titleMedium, color = ChampionGold)
                    }
                    Text(
                        text = "Active AdMob App ID: ${BuildConfig.ADMOB_APP_ID}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                    )
                    Text(
                        text = "Estimated AdMob earnings are only displayed when verified AdMob Reporting API data is connected via your Google AdMob account. During development, Official Google Test Ad IDs are active so no invalid traffic occurs. View live impressions, clicks, eCPM, and estimated earnings directly in apps.admob.com once production Ad Unit IDs are published.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopScreenBar(
    title: String,
    accent: androidx.compose.ui.graphics.Color,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, color = accent)
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accent)
        }
    }
}
