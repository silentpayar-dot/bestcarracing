package com.example.ui

import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.RacingSoundEngine
import com.example.engine3d.RaceHudSnapshot
import com.example.engine3d.RacePhysicsEngine
import com.example.engine3d.RacingGLSurfaceView
import com.example.model.CarCatalog
import com.example.model.ControlScheme
import com.example.model.TrackId
import com.example.model.UserProfile
import com.example.model.WeatherMode
import com.example.ui.theme.ChampionGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NitroEmerald
import com.example.ui.theme.RacingBorderGlow
import com.example.ui.theme.RacingCardSurface
import com.example.ui.theme.RacingDeepNavy
import com.example.ui.theme.RacingRed
import com.example.ui.theme.RacingVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GameViewModel
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RaceScreen(
    viewModel: GameViewModel,
    isMultiplayer: Boolean,
    onExitToHome: () -> Unit,
    onNextRace: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedTrack by viewModel.selectedTrack.collectAsStateWithLifecycle()
    val selectedWeather by viewModel.selectedWeather.collectAsStateWithLifecycle()
    val selectedLaps by viewModel.selectedLaps.collectAsStateWithLifecycle()
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val activeRacers by viewModel.activeRacers.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastRaceResult.collectAsStateWithLifecycle()

    val profile = remember {
        viewModel.currentProfileOrNull() ?: UserProfile(userId = viewModel.currentUserId)
    }
    val track = if (isMultiplayer && activeRoom != null) TrackId.fromId(activeRoom!!.trackId) else selectedTrack
    val weather = if (isMultiplayer && activeRoom != null) WeatherMode.fromName(activeRoom!!.weather) else selectedWeather
    val laps = if (isMultiplayer && activeRoom != null) activeRoom!!.laps.toInt() else selectedLaps
    val carSpec = remember(profile.selectedCarId) { CarCatalog.byId(profile.selectedCarId) }

    val physics = remember(track, weather, laps, isMultiplayer) {
        RacePhysicsEngine(
            trackId = track,
            weatherMode = weather,
            totalLaps = laps,
            isMultiplayer = isMultiplayer,
            playerProfile = profile,
            carSpec = carSpec,
            initialRemoteRacers = activeRacers,
        )
    }

    val soundEngine = remember { RacingSoundEngine() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var glViewRef by remember { mutableStateOf<RacingGLSurfaceView?>(null) }
    var hud by remember { mutableStateOf(RaceHudSnapshot(totalLaps = laps)) }
    var showPauseDialog by remember { mutableStateOf(false) }
    var leftHeld by remember { mutableStateOf(false) }
    var rightHeld by remember { mutableStateOf(false) }
    var tiltSteer by remember { mutableFloatStateOf(0f) }
    var wheelSteer by remember { mutableFloatStateOf(0f) }
    var rewardedBonusClaimed by remember { mutableStateOf(false) }

    // Switch to landscape for racing gameplay, restore portrait on leave
    DisposableEffect(activity) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        soundEngine.setEnabled(settings.soundEnabled)
        soundEngine.start()
        onDispose {
            soundEngine.stop()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            viewModel.clearLastRaceResult()
        }
    }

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

    LaunchedEffect(settings.soundEnabled) {
        soundEngine.setEnabled(settings.soundEnabled)
    }

    // Wire physics callbacks
    LaunchedEffect(physics) {
        physics.setCallbacks(
            onHudUpdate = { snapshot -> hud = snapshot },
            onRaceFinished = { summary -> viewModel.onRaceFinished(summary) },
            onTelemetrySync = if (isMultiplayer) {
                { lap, pct, lat, spd, nitro, fin, finMs ->
                    viewModel.syncRaceTelemetry(lap, pct, lat, spd, nitro, fin, finMs)
                }
            } else null,
        )
    }

    // Sync remote multiplayer racer positions into 3D renderer
    LaunchedEffect(activeRacers) {
        if (isMultiplayer) {
            physics.updateRemoteRacers(activeRacers)
        }
    }

    // Tilt steering sensor when selected in Settings
    DisposableEffect(settings.controlScheme) {
        if (settings.controlScheme != ControlScheme.TILT) {
            tiltSteer = 0f
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                // In landscape orientation, y-axis reports lateral tilt
                val raw = (event.values[1] / 5.5f).coerceIn(-1f, 1f)
                tiltSteer = if (kotlin.math.abs(raw) < 0.08f) 0f else raw
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (accel != null) {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    // Combine touch buttons, steering wheel & tilt steering
    LaunchedEffect(leftHeld, rightHeld, tiltSteer, wheelSteer, settings.controlScheme) {
        physics.steerInput = when {
            leftHeld && !rightHeld -> -1f
            rightHeld && !leftHeld -> 1f
            settings.controlScheme == ControlScheme.STEERING_WHEEL -> wheelSteer
            settings.controlScheme == ControlScheme.TILT -> tiltSteer
            else -> 0f
        }
    }

    BackHandler {
        if (lastResult == null) {
            showPauseDialog = !showPauseDialog
            physics.paused = showPauseDialog
        } else {
            if (isMultiplayer) viewModel.leaveActiveRoom()
            onExitToHome()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(RacingVoid)) {
        // Real OpenGL ES 3D Viewport
        AndroidView(
            factory = { ctx ->
                RacingGLSurfaceView(
                    context = ctx,
                    physics = physics,
                    quality = settings.graphicsQuality,
                    onSoundTelemetry = { speed, nitro ->
                        soundEngine.updateTelemetry(speed, carSpec.baseSpeedKmh.toFloat(), nitro)
                    },
                ).also { glViewRef = it }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // HUD Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(12.dp),
        ) {
            // Top-Left: Position, Lap & Mini-map radar
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = RacingVoid.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(
                            text = "Pos: ${hud.position}/${hud.totalRacers}",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChampionGold,
                        )
                        Text(
                            text = "Lap: ${hud.currentLap}/${hud.totalLaps}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                }

                // Mini-map circuit radar
                Canvas(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RacingVoid.copy(alpha = 0.65f))
                        .border(1.dp, RacingBorderGlow, RoundedCornerShape(12.dp))
                ) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val rx = size.width * 0.34f
                    val ry = size.height * 0.34f
                    drawOval(
                        color = Color(0xFF475C8C),
                        topLeft = Offset(cx - rx, cy - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = 5f),
                    )
                    hud.racerDots.forEach { (prog, _, isPlayer) ->
                        val angle = (prog * 2.0 * PI - PI * 0.5).toFloat()
                        val px = cx + cos(angle) * rx
                        val py = cy + sin(angle) * ry
                        drawCircle(
                            color = if (isPlayer) ChampionGold else NeonCyan,
                            radius = if (isPlayer) 5.5f else 3.5f,
                            center = Offset(px, py),
                        )
                    }
                }
            }

            // Top-Center: Stopwatch & Pause + Checkpoint flash
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = RacingVoid.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, RacingBorderGlow),
                    ) {
                        Text(
                            text = formatRaceClock(hud.elapsedMs),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            showPauseDialog = true
                            physics.paused = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(RacingVoid.copy(alpha = 0.78f))
                            .testTag("pause_race_button"),
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pause", tint = TextPrimary)
                    }
                }

                if (hud.checkpointFlash) {
                    Surface(
                        color = NeonCyan.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "CHECKPOINT",
                            style = MaterialTheme.typography.labelLarge,
                            color = RacingVoid,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Top-Right: Speedometer + Compact Standings
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(RacingVoid.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center,
                ) {
                    val speedFrac = (hud.speedKmh / 350f).coerceIn(0f, 1f)
                    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        drawArc(
                            color = Color(0xFF23325A),
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            style = Stroke(width = 7f, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = if (hud.nitroActive) NeonCyan else RacingRed,
                            startAngle = 135f,
                            sweepAngle = 270f * speedFrac,
                            useCenter = false,
                            style = Stroke(width = 7f, cap = StrokeCap.Round),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${hud.speedKmh}", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text("KM/H", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }

                Surface(
                    color = RacingVoid.copy(alpha = 0.68f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                        hud.standings.take(4).forEach { s ->
                            Text(
                                text = "${s.position}. ${s.name.take(12)}",
                                fontSize = 11.sp,
                                color = if (s.uid == profile.userId) ChampionGold else TextPrimary,
                            )
                        }
                    }
                }
            }

            // Bottom-Left: Steering Controls
            Row(
                modifier = Modifier.align(Alignment.BottomStart),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (settings.controlScheme) {
                    ControlScheme.TILT -> {
                        Surface(
                            color = RacingVoid.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NeonCyan),
                        ) {
                            Text(
                                text = "TILT STEER ACTIVE",
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                    ControlScheme.STEERING_WHEEL -> {
                        SteeringWheelControl(
                            steerValue = wheelSteer,
                            onSteerChange = { wheelSteer = it },
                        )
                    }
                    ControlScheme.TOUCH_ARROWS -> {
                        HoldControlButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Steer Left",
                            accent = NeonCyan,
                            sizeDp = 72,
                            testTag = "steer_left_button",
                            onPressedChange = { leftHeld = it },
                        )
                        HoldControlButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Steer Right",
                            accent = NeonCyan,
                            sizeDp = 72,
                            testTag = "steer_right_button",
                            onPressedChange = { rightHeld = it },
                        )
                    }
                }
            }

            // Bottom-Right: Nitro, Brake, and Gas Pedals
            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                // Nitro circular boost button
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            if (hud.nitroActive) NeonCyan.copy(alpha = 0.45f) else RacingVoid.copy(alpha = 0.78f)
                        )
                        .border(2.dp, NeonCyan, CircleShape)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                physics.nitroInput = true
                                waitForUpOrCancellation()
                                physics.nitroInput = false
                            }
                        }
                        .testTag("nitro_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                        drawArc(
                            color = NeonCyan,
                            startAngle = -90f,
                            sweepAngle = 360f * hud.nitroRatio,
                            useCenter = false,
                            style = Stroke(width = 5f, cap = StrokeCap.Round),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Bolt, contentDescription = "Nitro", tint = NeonCyan, modifier = Modifier.size(22.dp))
                        Text("N2O", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }

                // Brake Pedal
                HoldPedalButton(
                    label = "BRAKE",
                    accent = RacingRed,
                    widthDp = 64,
                    heightDp = 76,
                    testTag = "brake_pedal",
                    onPressedChange = { physics.brakeInput = it },
                )

                // Gas / Throttle Pedal
                HoldPedalButton(
                    label = "GAS",
                    accent = NitroEmerald,
                    widthDp = 74,
                    heightDp = 98,
                    testTag = "gas_pedal",
                    onPressedChange = { physics.throttleInput = it },
                )
            }

            // Countdown Overlay (3, 2, 1)
            if (!hud.raceStarted && lastResult == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (hud.countdownSeconds > 0) "${hud.countdownSeconds}" else "GO!",
                        fontSize = 72.sp,
                        fontWeight = FontWeight.Bold,
                        color = ChampionGold,
                    )
                }
            }
        }

        // Pause Overlay
        if (showPauseDialog && lastResult == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(RacingVoid.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
                    border = BorderStroke(1.dp, NeonCyan),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.width(340.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("RACE PAUSED", style = MaterialTheme.typography.headlineMedium, color = ChampionGold)
                        Button(
                            onClick = {
                                showPauseDialog = false
                                physics.paused = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NitroEmerald, contentColor = RacingVoid),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("RESUME RACE", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                if (isMultiplayer) viewModel.leaveActiveRoom()
                                onExitToHome()
                            },
                            border = BorderStroke(1.dp, RacingRed),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("EXIT TO MENU", color = RacingRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Victory / Race Results Overlay
        val result = lastResult
        if (result != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xDD060A17), Color(0xEE0B1228)))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
                    border = BorderStroke(2.dp, ChampionGold),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.width(420.dp).padding(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = "Trophy", tint = ChampionGold, modifier = Modifier.size(46.dp))
                        Text(
                            text = if (result.position == 1) "YOU WIN!" else "RACE COMPLETE!",
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (result.position == 1) ChampionGold else NeonCyan,
                        )
                        Text(
                            text = "Position: #${result.position} of ${result.totalRacers} • Time: ${formatRaceClock(result.raceTimeMs)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Text("Reward: +${result.baseCoins}", color = ChampionGold, fontWeight = FontWeight.Bold)
                            Text("Bonus: +${result.bonusCoins}", color = NitroEmerald, fontWeight = FontWeight.Bold)
                            Text("XP: +${result.xpEarned}", color = NeonCyan, fontWeight = FontWeight.Bold)
                        }

                        if (!rewardedBonusClaimed) {
                            Button(
                                onClick = {
                                    viewModel.watchRewardedVideoForCoins(activity, 250L)
                                    rewardedBonusClaimed = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ChampionGold, contentColor = RacingVoid),
                                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("victory_rewarded_ad_button"),
                            ) {
                                Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WATCH AD FOR +250 COINS", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    viewModel.adMobManager.maybeShowPostRaceInterstitial(
                                        activity = activity,
                                        adsRemoved = profile.adsRemoved || profile.vipUnlocked,
                                        onImpressionLogged = { viewModel.logBannerOrInterstitialImpression("INTERSTITIAL") },
                                        onContinue = {
                                            if (isMultiplayer) viewModel.leaveActiveRoom()
                                            onExitToHome()
                                        },
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RacingDeepNavy, contentColor = TextPrimary),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("victory_home_button"),
                            ) {
                                Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("HOME", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    viewModel.adMobManager.maybeShowPostRaceInterstitial(
                                        activity = activity,
                                        adsRemoved = profile.adsRemoved || profile.vipUnlocked,
                                        onImpressionLogged = { viewModel.logBannerOrInterstitialImpression("INTERSTITIAL") },
                                        onContinue = {
                                            if (isMultiplayer) viewModel.leaveActiveRoom()
                                            onNextRace()
                                        },
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NitroEmerald, contentColor = RacingVoid),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("victory_next_race_button"),
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("NEXT RACE", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldControlButton(
    icon: ImageVector,
    contentDescription: String,
    accent: Color,
    sizeDp: Int,
    testTag: String,
    onPressedChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (pressed) accent.copy(alpha = 0.45f) else RacingVoid.copy(alpha = 0.72f))
            .border(2.dp, accent, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressedChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressedChange(false)
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = TextPrimary, modifier = Modifier.size(38.dp))
    }
}

@Composable
private fun HoldPedalButton(
    label: String,
    accent: Color,
    widthDp: Int,
    heightDp: Int,
    testTag: String,
    onPressedChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) accent.copy(alpha = 0.45f) else RacingVoid.copy(alpha = 0.78f))
            .border(2.dp, accent, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressedChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressedChange(false)
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = accent)
    }
}

@Composable
private fun SteeringWheelControl(
    steerValue: Float,
    onSteerChange: (Float) -> Unit,
) {
    Box(
        modifier = Modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(RacingVoid.copy(alpha = 0.55f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val centerX = size.width * 0.5f
                    onSteerChange(((down.position.x - centerX) / (size.width * 0.45f)).coerceIn(-1f, 1f))
                    while (true) {
                        val event = awaitPointerEvent()
                        val dragChange = event.changes.firstOrNull { it.id == down.id }
                        if (dragChange == null || !dragChange.pressed) {
                            onSteerChange(0f)
                            break
                        }
                        dragChange.consume()
                        onSteerChange(((dragChange.position.x - centerX) / (size.width * 0.45f)).coerceIn(-1f, 1f))
                    }
                }
            }
            .testTag("steering_wheel_control"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val radius = size.minDimension * 0.5f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            rotate(degrees = steerValue * 75f, pivot = center) {
                drawCircle(
                    color = NeonCyan,
                    radius = radius,
                    center = center,
                    style = Stroke(width = 12f),
                )
                // Top-dead-center racing stripe
                drawLine(
                    color = RacingRed,
                    start = Offset(center.x, center.y - radius - 3f),
                    end = Offset(center.x, center.y - radius + 12f),
                    strokeWidth = 10f,
                    cap = StrokeCap.Round,
                )
                // Wheel spokes
                drawLine(
                    color = TextSecondary,
                    start = Offset(center.x - radius + 4f, center.y),
                    end = Offset(center.x + radius - 4f, center.y),
                    strokeWidth = 7f,
                )
                drawLine(
                    color = TextSecondary,
                    start = center,
                    end = Offset(center.x, center.y + radius - 4f),
                    strokeWidth = 7f,
                )
                drawCircle(color = ChampionGold, radius = 12f, center = center)
            }
        }
    }
}

private fun formatRaceClock(ms: Long): String {
    val mins = ms / 60000L
    val secs = (ms % 60000L) / 1000L
    val centis = (ms % 1000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", mins, secs, centis)
}
