package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine3d.GarageGLSurfaceView
import com.example.model.CarCatalog
import com.example.model.SpoilerStyle
import com.example.model.UserProfile
import com.example.monetization.AdMobBannerBar
import com.example.ui.theme.ChampionGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NitroEmerald
import com.example.ui.theme.RacingBorderGlow
import com.example.ui.theme.RacingCardElevated
import com.example.ui.theme.RacingCardSurface
import com.example.ui.theme.RacingDeepNavy
import com.example.ui.theme.RacingVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.UiState

@Composable
fun GarageScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onOpenShop: () -> Unit,
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: UserProfile(userId = viewModel.currentUserId)
    val selectedCar = remember(profile.selectedCarId) { CarCatalog.byId(profile.selectedCarId) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var glViewRef by remember { mutableStateOf<GarageGLSurfaceView?>(null) }

    DisposableEffect(lifecycleOwner, glViewRef) {
        val view = glViewRef ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RacingVoid, RacingDeepNavy)))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("3D CAR GARAGE", style = MaterialTheme.typography.headlineMedium, color = NeonCyan)
            }
            Surface(
                color = RacingCardSurface,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ChampionGold),
                modifier = Modifier.clickable(onClick = onOpenShop),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = ChampionGold, modifier = Modifier.size(16.dp))
                    Text("${profile.coins}", style = MaterialTheme.typography.titleMedium, color = ChampionGold)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Interactive 3D Showroom Turntable
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
            ) {
                AndroidView(
                    factory = { ctx ->
                        GarageGLSurfaceView(ctx).apply {
                            updateCarAppearance(
                                colorHex = profile.selectedColorHex,
                                carId = profile.selectedCarId,
                                underglowHex = profile.underglowHex,
                                spoilerStyle = profile.spoilerStyle,
                            )
                            glViewRef = this
                        }
                    },
                    update = { view ->
                        view.updateCarAppearance(
                            colorHex = profile.selectedColorHex,
                            carId = profile.selectedCarId,
                            underglowHex = profile.underglowHex,
                            spoilerStyle = profile.spoilerStyle,
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    Text(selectedCar.name, style = MaterialTheme.typography.headlineMedium, color = ChampionGold)
                    Text("${selectedCar.className} • Drag to rotate 3D view", style = MaterialTheme.typography.bodyMedium, color = NeonCyan)
                }
            }

            // Car Fleet Selector
            Text("SELECT SPORTS CAR", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(CarCatalog.cars, key = { it.id }) { car ->
                    val owned = profile.ownedCarIds.contains(car.id)
                    val equipped = profile.selectedCarId == car.id
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (equipped) RacingCardElevated else RacingCardSurface
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            when {
                                equipped -> NeonCyan
                                owned -> RacingBorderGlow
                                else -> ChampionGold.copy(alpha = 0.55f)
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .clickable {
                                if (owned) {
                                    viewModel.selectCarAndColor(car.id, profile.selectedColorHex)
                                } else if (car.vipOnly && !profile.vipUnlocked) {
                                    onOpenShop()
                                } else {
                                    viewModel.buyCar(car.id)
                                }
                            }
                            .testTag("garage_car_${car.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(car.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (equipped) {
                                    Icon(Icons.Filled.Check, contentDescription = "Equipped", tint = NitroEmerald, modifier = Modifier.size(16.dp))
                                } else if (!owned) {
                                    Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = ChampionGold, modifier = Modifier.size(15.dp))
                                }
                            }
                            Text("${car.baseSpeedKmh} KM/H", style = MaterialTheme.typography.bodyMedium, color = NeonCyan)
                            Text(
                                text = when {
                                    equipped -> "EQUIPPED"
                                    owned -> "TAP TO EQUIP"
                                    car.vipOnly -> "VIP PASS"
                                    else -> "${car.coinPrice} COINS"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (owned) NitroEmerald else ChampionGold,
                            )
                        }
                    }
                }
            }

            // Paint Color Swatches
            Text("CUSTOM PAINT COLOR", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CarCatalog.paintSwatches.forEach { (hex, label) ->
                    val color = Color(android.graphics.Color.parseColor(hex))
                    val selected = profile.selectedColorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(if (selected) 3.dp else 1.dp, if (selected) ChampionGold else Color.White.copy(alpha = 0.35f), CircleShape)
                            .clickable { viewModel.selectCarAndColor(profile.selectedCarId, hex) }
                            .testTag("paint_swatch_$label"),
                    )
                }
            }

            // Premium Customization: Neon Underglow & Carbon Aero Spoiler
            Text("PREMIUM CAR CUSTOMIZATION", style = MaterialTheme.typography.labelLarge, color = ChampionGold)
            Text("Neon Underglow", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val underglowOptions = listOf(
                    "#00E5FF" to "Cyan",
                    "#FF2A4B" to "Crimson",
                    "#18D860" to "Venom",
                    "#FFC82C" to "Gold",
                    "#9B51E0" to "Violet",
                    "#FFFFFF" to "Ice",
                )
                underglowOptions.forEach { (hex, label) ->
                    val glowColor = Color(android.graphics.Color.parseColor(hex))
                    val selected = profile.underglowHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(glowColor.copy(alpha = 0.25f))
                            .border(if (selected) 3.dp else 1.5.dp, if (selected) ChampionGold else glowColor, CircleShape)
                            .clickable { viewModel.updateCarCustomization(hex, profile.spoilerStyle) }
                            .testTag("underglow_swatch_$label"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(glowColor)
                        )
                    }
                }
            }

            Text("Aero Wing & Spoiler", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpoilerStyle.entries.forEach { style ->
                    val selected = profile.spoilerStyle == style.name
                    Surface(
                        color = if (selected) NeonCyan.copy(alpha = 0.22f) else RacingCardSurface,
                        border = BorderStroke(1.dp, if (selected) NeonCyan else RacingBorderGlow),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { viewModel.updateCarCustomization(profile.underglowHex, style.name) }
                            .testTag("spoiler_option_${style.name}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) NeonCyan else TextPrimary,
                            )
                        }
                    }
                }
            }

            // Performance Upgrades
            Text("PERFORMANCE UPGRADES", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            UpgradeStatRow(
                label = "Speed",
                level = profile.speedLevel.toInt(),
                baseValue = "${selectedCar.baseSpeedKmh + (profile.speedLevel - 1) * 7} KM/H",
                cost = profile.speedLevel * 450L,
                onUpgrade = { viewModel.upgradeStat("speedLevel", profile.speedLevel * 450L) },
            )
            UpgradeStatRow(
                label = "Acceleration",
                level = profile.accelLevel.toInt(),
                baseValue = "${selectedCar.baseAccel + (profile.accelLevel - 1) * 2}",
                cost = profile.accelLevel * 400L,
                onUpgrade = { viewModel.upgradeStat("accelLevel", profile.accelLevel * 400L) },
            )
            UpgradeStatRow(
                label = "Handling",
                level = profile.handlingLevel.toInt(),
                baseValue = "${selectedCar.baseHandling + (profile.handlingLevel - 1) * 2}",
                cost = profile.handlingLevel * 400L,
                onUpgrade = { viewModel.upgradeStat("handlingLevel", profile.handlingLevel * 400L) },
            )
            UpgradeStatRow(
                label = "Nitro Boost",
                level = profile.nitroLevel.toInt(),
                baseValue = "${selectedCar.baseNitro + (profile.nitroLevel - 1) * 2}",
                cost = profile.nitroLevel * 450L,
                onUpgrade = { viewModel.upgradeStat("nitroLevel", profile.nitroLevel * 450L) },
            )

            Spacer(Modifier.height(8.dp))
        }

        AdMobBannerBar(
            adsRemoved = profile.adsRemoved || profile.vipUnlocked,
            onImpressionLogged = { viewModel.logBannerOrInterstitialImpression("BANNER") },
        )
    }
}

@Composable
private fun UpgradeStatRow(
    label: String,
    level: Int,
    baseValue: String,
    cost: Long,
    onUpgrade: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
        border = BorderStroke(1.dp, RacingBorderGlow),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("$label (Lv.$level/10)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(baseValue, style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }
                LinearProgressIndicator(
                    progress = { (level / 10f).coerceIn(0.1f, 1f) },
                    color = NeonCyan,
                    trackColor = RacingDeepNavy,
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                )
            }
            Button(
                onClick = onUpgrade,
                enabled = level < 10,
                colors = ButtonDefaults.buttonColors(containerColor = ChampionGold, contentColor = RacingVoid),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("upgrade_${label.lowercase()}_button"),
            ) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(15.dp))
                Text(if (level >= 10) "MAX" else "$cost", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
