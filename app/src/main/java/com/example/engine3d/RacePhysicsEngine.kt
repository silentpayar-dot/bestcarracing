package com.example.engine3d

import com.example.model.CarCatalog
import com.example.model.CarSpec
import com.example.model.RaceResultSummary
import com.example.model.RacerStanding
import com.example.model.RoomRacer
import com.example.model.TrackId
import com.example.model.UserProfile
import com.example.model.WeatherMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class RenderCarState(
    val uid: String,
    val name: String,
    val countryCode: String,
    val isPlayer: Boolean,
    val isBot: Boolean,
    val carId: String,
    val colorHex: String,
    val underglowHex: String = "#00E5FF",
    val spoilerStyle: String = "GT_WING",
    val distanceMeters: Float,
    val lateralOffset: Float, // -1.0 .. 1.0 road span
    val speedKmh: Float,
    val steerAngle: Float,
    val braking: Boolean,
    val nitroActive: Boolean,
    val wheelSpinDeg: Float,
    val lap: Int,
    val totalProgressMeters: Float,
    val finished: Boolean,
    val finishTimeMs: Long,
)

data class RaceHudSnapshot(
    val countdownSeconds: Int = 3,
    val raceStarted: Boolean = false,
    val raceFinished: Boolean = false,
    val position: Int = 1,
    val totalRacers: Int = 6,
    val currentLap: Int = 1,
    val totalLaps: Int = 3,
    val speedKmh: Int = 0,
    val nitroRatio: Float = 1f,
    val nitroActive: Boolean = false,
    val elapsedMs: Long = 0L,
    val checkpointFlash: Boolean = false,
    val standings: List<RacerStanding> = emptyList(),
    val playerLateral: Float = 0f,
    val playerProgressNorm: Float = 0f,
    val racerDots: List<Triple<Float, Float, Boolean>> = emptyList(),
)

class RacePhysicsEngine(
    val trackId: TrackId,
    val weatherMode: WeatherMode,
    val totalLaps: Int,
    val isMultiplayer: Boolean,
    private val playerProfile: UserProfile,
    private val carSpec: CarSpec,
    initialRemoteRacers: List<RoomRacer> = emptyList(),
) {
    @Volatile var throttleInput: Boolean = false
    @Volatile var brakeInput: Boolean = false
    @Volatile var steerInput: Float = 0f // -1f left .. +1f right
    @Volatile var nitroInput: Boolean = false
    @Volatile var paused: Boolean = false

    private val trackLength = trackId.lengthMeters
    private var raceClockMs = 0L
    private var countdownTimer = 3.2f
    private var lapStartMs = 0L
    private var bestLapMs = Long.MAX_VALUE
    private var lastCheckpointIndex = 0
    private var checkpointBannerTimer = 0f
    private var finishReported = false

    private var playerNitro = 100f
    private var playerSpeedMs = 0f // m/s
    private var playerDist = 0f
    private var playerLateral = 0f
    private var playerLap = 1
    private var playerWheelDeg = 0f
    private var playerFinished = false
    private var playerFinishTimeMs = 0L

    private val maxSpeedMs = ((carSpec.baseSpeedKmh + (playerProfile.speedLevel - 1) * 7) / 3.6f)
    private val accelRate = 11.5f + carSpec.baseAccel * 0.08f + (playerProfile.accelLevel - 1) * 0.7f
    private val handlingRate = 1.45f + carSpec.baseHandling * 0.008f + (playerProfile.handlingLevel - 1) * 0.08f
    private val nitroCapacity = 100f + (playerProfile.nitroLevel - 1) * 12f

    private data class BotState(
        val uid: String,
        val name: String,
        val countryCode: String,
        val carId: String,
        val colorHex: String,
        var dist: Float,
        var lateral: Float,
        var targetLateral: Float,
        var speedMs: Float,
        val topSpeedFactor: Float,
        var lap: Int,
        var wheelDeg: Float,
        var nitroActive: Boolean,
        var finished: Boolean,
        var finishTimeMs: Long,
    )

    private val bots = mutableListOf<BotState>()
    private val remoteStates = LinkedHashMap<String, RenderCarState>()
    private var hudListeners: ((RaceHudSnapshot) -> Unit)? = null
    private var finishCallback: ((RaceResultSummary) -> Unit)? = null
    private var telemetryCallback: ((lap: Int, progressPct: Double, lateral: Double, speedKmh: Int, nitro: Boolean, finished: Boolean, finishTimeMs: Long) -> Unit)? = null
    private var telemetryEmitAccum = 0f

    init {
        playerNitro = nitroCapacity
        if (!isMultiplayer) {
            val botSpecs = listOf(
                Triple("Apex AI", "GB", "#00E5FF"),
                Triple("TurboBot", "DE", "#FFC82C"),
                Triple("DriftBot", "JP", "#18D860"),
                Triple("Viper AI", "US", "#9B51E0"),
                Triple("NitroBot", "FR", "#F5F8FF"),
            )
            botSpecs.forEachIndexed { idx, (name, cc, color) ->
                val spec = CarCatalog.cars[idx % CarCatalog.cars.size]
                bots += BotState(
                    uid = "bot_$idx",
                    name = "[BOT] $name",
                    countryCode = cc,
                    carId = spec.id,
                    colorHex = color,
                    dist = (idx + 1) * 4.5f,
                    lateral = if (idx % 2 == 0) -0.42f else 0.42f,
                    targetLateral = if (idx % 2 == 0) -0.3f else 0.3f,
                    speedMs = 0f,
                    topSpeedFactor = 0.88f + idx * 0.032f,
                    lap = 1,
                    wheelDeg = 0f,
                    nitroActive = false,
                    finished = false,
                    finishTimeMs = 0L,
                )
            }
        } else {
            updateRemoteRacers(initialRemoteRacers)
        }
    }

    fun setCallbacks(
        onHudUpdate: (RaceHudSnapshot) -> Unit,
        onRaceFinished: (RaceResultSummary) -> Unit,
        onTelemetrySync: ((lap: Int, progressPct: Double, lateral: Double, speedKmh: Int, nitro: Boolean, finished: Boolean, finishTimeMs: Long) -> Unit)? = null,
    ) {
        hudListeners = onHudUpdate
        finishCallback = onRaceFinished
        telemetryCallback = onTelemetrySync
    }

    fun updateRemoteRacers(racers: List<RoomRacer>) {
        synchronized(remoteStates) {
            remoteStates.clear()
            racers.filter { it.racerUid != playerProfile.userId && it.activeInRoom }.forEach { r ->
                val progressMeters = ((r.lap - 1).coerceAtLeast(0) * trackLength) +
                    ((r.trackProgress.toFloat() / 100f) * trackLength)
                remoteStates[r.racerUid] = RenderCarState(
                    uid = r.racerUid,
                    name = r.displayName,
                    countryCode = r.countryCode,
                    isPlayer = false,
                    isBot = false,
                    carId = r.carId,
                    colorHex = r.colorHex,
                    distanceMeters = progressMeters % trackLength,
                    lateralOffset = r.lateralOffset.toFloat().coerceIn(-1f, 1f),
                    speedKmh = r.speedKmh.toFloat(),
                    steerAngle = 0f,
                    braking = false,
                    nitroActive = r.nitroActive,
                    wheelSpinDeg = (progressMeters * 40f) % 360f,
                    lap = r.lap.toInt(),
                    totalProgressMeters = progressMeters,
                    finished = r.finished,
                    finishTimeMs = r.finishTimeMs,
                )
            }
        }
    }

    fun step(dtRaw: Float): Pair<RenderCarState, List<RenderCarState>> {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        if (!paused) {
            if (countdownTimer > 0f) {
                countdownTimer = (countdownTimer - dt).coerceAtLeast(0f)
            } else if (!playerFinished) {
                raceClockMs += (dt * 1000f).toLong()
                stepPlayerPhysics(dt)
                if (!isMultiplayer) {
                    stepBots(dt)
                } else {
                    stepRemoteInterpolation(dt)
                }
            }
            if (checkpointBannerTimer > 0f) {
                checkpointBannerTimer = (checkpointBannerTimer - dt).coerceAtLeast(0f)
            }
        }

        val playerRender = RenderCarState(
            uid = playerProfile.userId,
            name = playerProfile.displayName,
            countryCode = playerProfile.countryCode,
            isPlayer = true,
            isBot = false,
            carId = carSpec.id,
            colorHex = playerProfile.selectedColorHex,
            underglowHex = playerProfile.underglowHex,
            spoilerStyle = playerProfile.spoilerStyle,
            distanceMeters = playerDist,
            lateralOffset = playerLateral,
            speedKmh = playerSpeedMs * 3.6f,
            steerAngle = steerInput * 14f,
            braking = brakeInput && playerSpeedMs > 2f,
            nitroActive = nitroInput && playerNitro > 2f && playerSpeedMs > 8f && countdownTimer <= 0f,
            wheelSpinDeg = playerWheelDeg,
            lap = playerLap,
            totalProgressMeters = ((playerLap - 1) * trackLength) + playerDist,
            finished = playerFinished,
            finishTimeMs = playerFinishTimeMs,
        )

        val opponents = if (!isMultiplayer) {
            bots.map { b ->
                RenderCarState(
                    uid = b.uid,
                    name = b.name,
                    countryCode = b.countryCode,
                    isPlayer = false,
                    isBot = true,
                    carId = b.carId,
                    colorHex = b.colorHex,
                    distanceMeters = b.dist,
                    lateralOffset = b.lateral,
                    speedKmh = b.speedMs * 3.6f,
                    steerAngle = 0f,
                    braking = false,
                    nitroActive = b.nitroActive,
                    wheelSpinDeg = b.wheelDeg,
                    lap = b.lap,
                    totalProgressMeters = ((b.lap - 1) * trackLength) + b.dist,
                    finished = b.finished,
                    finishTimeMs = b.finishTimeMs,
                )
            }
        } else {
            synchronized(remoteStates) { remoteStates.values.toList() }
        }

        val allCars = (listOf(playerRender) + opponents)
            .sortedWith(compareByDescending<RenderCarState> { it.totalProgressMeters })
        val standings = allCars.mapIndexed { idx, car ->
            RacerStanding(
                uid = car.uid,
                name = car.name,
                countryCode = car.countryCode,
                isBot = car.isBot,
                position = idx + 1,
                progressScore = car.totalProgressMeters,
                finishTimeMs = car.finishTimeMs,
            )
        }
        val playerPos = standings.firstOrNull { it.uid == playerProfile.userId }?.position ?: 1

        if (isMultiplayer && countdownTimer <= 0f) {
            telemetryEmitAccum += dt
            if (telemetryEmitAccum >= 0.25f || playerFinished) {
                telemetryEmitAccum = 0f
                val pct = ((playerDist / trackLength) * 100.0).coerceIn(0.0, 100.0)
                telemetryCallback?.invoke(
                    playerLap,
                    pct,
                    playerLateral.toDouble(),
                    (playerSpeedMs * 3.6f).toInt(),
                    playerRender.nitroActive,
                    playerFinished,
                    playerFinishTimeMs,
                )
            }
        }

        val dots = allCars.map {
            Triple(
                (it.distanceMeters / trackLength).coerceIn(0f, 1f),
                it.lateralOffset,
                it.isPlayer,
            )
        }

        hudListeners?.invoke(
            RaceHudSnapshot(
                countdownSeconds = kotlin.math.ceil(countdownTimer).toInt(),
                raceStarted = countdownTimer <= 0f,
                raceFinished = playerFinished,
                position = playerPos,
                totalRacers = allCars.size,
                currentLap = playerLap.coerceAtMost(totalLaps),
                totalLaps = totalLaps,
                speedKmh = (playerSpeedMs * 3.6f).toInt(),
                nitroRatio = (playerNitro / nitroCapacity).coerceIn(0f, 1f),
                nitroActive = playerRender.nitroActive,
                elapsedMs = raceClockMs,
                checkpointFlash = checkpointBannerTimer > 0f,
                standings = standings,
                playerLateral = playerLateral,
                playerProgressNorm = (playerDist / trackLength).coerceIn(0f, 1f),
                racerDots = dots,
            )
        )

        if (playerFinished && !finishReported) {
            finishReported = true
            val baseCoins = when (playerPos) {
                1 -> 500L
                2 -> 350L
                3 -> 250L
                else -> 150L
            } + if (isMultiplayer) 150L else 0L
            val bonusCoins = if (playerPos == 1) 100L else 25L
            val xp = 60L + (allCars.size - playerPos + 1) * 20L
            finishCallback?.invoke(
                RaceResultSummary(
                    isMultiplayer = isMultiplayer,
                    trackId = trackId,
                    weatherMode = weatherMode,
                    position = playerPos,
                    totalRacers = allCars.size,
                    raceTimeMs = playerFinishTimeMs,
                    bestLapMs = if (bestLapMs == Long.MAX_VALUE) playerFinishTimeMs / totalLaps else bestLapMs,
                    baseCoins = baseCoins,
                    bonusCoins = bonusCoins,
                    xpEarned = xp,
                    standings = standings,
                )
            )
        }

        return playerRender to opponents
    }

    private fun stepPlayerPhysics(dt: Float) {
        val usingNitro = nitroInput && playerNitro > 2f && playerSpeedMs > 6f
        if (usingNitro) {
            playerNitro = (playerNitro - 28f * dt).coerceAtLeast(0f)
        } else {
            playerNitro = (playerNitro + 6.5f * dt).coerceAtMost(nitroCapacity)
        }

        val activeTopSpeed = maxSpeedMs * (if (usingNitro) 1.32f else 1f) *
            (if (abs(playerLateral) > 0.86f) 0.78f else 1f)

        if (throttleInput) {
            val boostMul = if (usingNitro) 1.7f else 1f
            val speedFactor = 1f - (playerSpeedMs / (activeTopSpeed * 1.1f)).coerceIn(0f, 0.92f)
            playerSpeedMs += accelRate * boostMul * speedFactor * dt
        } else if (brakeInput) {
            playerSpeedMs -= 34f * dt
        } else {
            playerSpeedMs -= 8.5f * dt
        }
        playerSpeedMs = playerSpeedMs.coerceIn(0f, activeTopSpeed)

        // Steering & lateral track curve drift
        val speedNorm = (playerSpeedMs / maxSpeedMs).coerceIn(0.15f, 1f)
        val curvePush = curveAt(playerDist) * speedNorm * 0.48f
        playerLateral += (steerInput * handlingRate * speedNorm - curvePush) * dt
        if (playerLateral < -0.96f || playerLateral > 0.96f) {
            playerLateral = playerLateral.coerceIn(-0.96f, 0.96f)
            playerSpeedMs *= (1f - 0.35f * dt)
        }

        playerDist += playerSpeedMs * dt
        playerWheelDeg = (playerWheelDeg + playerSpeedMs * dt * 160f) % 360f

        val cp = ((playerDist / trackLength) * 4f).toInt().coerceIn(0, 3)
        if (cp > lastCheckpointIndex) {
            lastCheckpointIndex = cp
            checkpointBannerTimer = 1.1f
        }

        if (playerDist >= trackLength) {
            playerDist -= trackLength
            lastCheckpointIndex = 0
            val lapDuration = raceClockMs - lapStartMs
            lapStartMs = raceClockMs
            if (lapDuration in 5000L until bestLapMs) {
                bestLapMs = lapDuration
            }
            if (playerLap >= totalLaps) {
                playerFinished = true
                playerFinishTimeMs = raceClockMs.coerceAtLeast(5000L)
            } else {
                playerLap += 1
                checkpointBannerTimer = 1.5f
            }
        }
    }

    private fun stepBots(dt: Float) {
        bots.forEachIndexed { idx, bot ->
            if (bot.finished) return@forEachIndexed
            val playerTotal = ((playerLap - 1) * trackLength) + playerDist
            val botTotal = ((bot.lap - 1) * trackLength) + bot.dist
            val rubberBand = ((playerTotal - botTotal) / 220f).coerceIn(-0.08f, 0.12f)
            val targetSpeed = maxSpeedMs * (bot.topSpeedFactor + rubberBand)
            bot.speedMs += (targetSpeed - bot.speedMs).coerceIn(-18f, 14f) * dt
            bot.speedMs = bot.speedMs.coerceIn(10f, maxSpeedMs * 1.12f)
            bot.nitroActive = rubberBand > 0.06f && (raceClockMs / 1000L + idx) % 5L == 0L
            bot.dist += bot.speedMs * dt
            bot.wheelDeg = (bot.wheelDeg + bot.speedMs * dt * 150f) % 360f

            // Smooth lane weaving
            if (((raceClockMs / 2200L) + idx) % 2L == 0L) {
                bot.targetLateral = ((idx % 3) - 1) * 0.42f
            } else {
                bot.targetLateral = (((idx + 1) % 3) - 1) * 0.36f
            }
            bot.lateral += (bot.targetLateral - bot.lateral) * 1.5f * dt

            if (bot.dist >= trackLength) {
                bot.dist -= trackLength
                if (bot.lap >= totalLaps) {
                    bot.finished = true
                    bot.finishTimeMs = raceClockMs
                } else {
                    bot.lap += 1
                }
            }
        }
    }

    private fun stepRemoteInterpolation(dt: Float) {
        synchronized(remoteStates) {
            remoteStates.entries.forEach { entry ->
                val c = entry.value
                if (!c.finished && c.speedKmh > 1f) {
                    val advance = (c.speedKmh / 3.6f) * dt
                    val newDist = (c.distanceMeters + advance) % trackLength
                    entry.setValue(
                        c.copy(
                            distanceMeters = newDist,
                            totalProgressMeters = c.totalProgressMeters + advance,
                            wheelSpinDeg = (c.wheelSpinDeg + advance * 150f) % 360f,
                        )
                    )
                }
            }
        }
    }

    fun curveAt(distMeters: Float): Float {
        val t = (distMeters / trackLength) * (2.0 * PI).toFloat()
        return when (trackId) {
            TrackId.CITY_HIGHWAY -> sin(t * 2f) * 0.45f + cos(t * 3f) * 0.2f
            TrackId.DESERT_ROAD -> sin(t * 1.5f) * 0.35f
            TrackId.MOUNTAIN_TRACK -> sin(t * 3f) * 0.72f + cos(t * 5f) * 0.25f
            TrackId.NIGHT_CITY -> sin(t * 2.5f) * 0.55f + sin(t * 4f) * 0.22f
        }
    }

    fun elevationAt(distMeters: Float): Float {
        val t = (distMeters / trackLength) * (2.0 * PI).toFloat()
        return when (trackId) {
            TrackId.MOUNTAIN_TRACK -> sin(t * 2f) * 3.5f
            TrackId.CITY_HIGHWAY -> sin(t * 2f) * 1.2f
            TrackId.DESERT_ROAD -> cos(t * 3f) * 1.6f
            TrackId.NIGHT_CITY -> sin(t) * 0.8f
        }
    }
}
