package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TrackId(
    val id: String,
    val displayName: String,
    val description: String,
    val defaultWeather: WeatherMode,
    val lengthMeters: Float,
) {
    CITY_HIGHWAY(
        id = "city_highway",
        displayName = "City Highway",
        description = "Multi-lane neon metropolitan expressway with sweeping suspension bridges.",
        defaultWeather = WeatherMode.DAY,
        lengthMeters = 1800f,
    ),
    DESERT_ROAD(
        id = "desert_road",
        displayName = "Desert Road",
        description = "Blistering canyon straightaways flanked by red rock mesas.",
        defaultWeather = WeatherMode.SUNSET,
        lengthMeters = 2000f,
    ),
    MOUNTAIN_TRACK(
        id = "mountain_track",
        displayName = "Mountain Track",
        description = "High-altitude alpine hairpins with pine forests and cliffside tunnels.",
        defaultWeather = WeatherMode.DAY,
        lengthMeters = 1900f,
    ),
    NIGHT_CITY(
        id = "night_city",
        displayName = "Night City",
        description = "Rain-slicked midnight downtown circuit lit by neon skyscrapers.",
        defaultWeather = WeatherMode.NIGHT,
        lengthMeters = 1850f,
    );

    companion object {
        fun fromId(raw: String?): TrackId =
            entries.firstOrNull { it.id == raw } ?: CITY_HIGHWAY
    }
}

enum class WeatherMode(val label: String) {
    DAY("Day"),
    NIGHT("Night"),
    RAIN("Rain"),
    SUNSET("Sunset");

    companion object {
        fun fromName(raw: String?): WeatherMode =
            entries.firstOrNull { it.name == raw } ?: DAY
    }
}

enum class GraphicsQuality(val label: String, val drawDistance: Float, val particlesEnabled: Boolean) {
    LOW("Low (Battery Saver)", 220f, false),
    MEDIUM("Medium (Balanced)", 340f, true),
    HIGH("High (Ultra 3D)", 480f, true);

    companion object {
        fun fromName(raw: String?): GraphicsQuality =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class ControlScheme(val label: String) {
    TOUCH_ARROWS("Touch Buttons"),
    STEERING_WHEEL("Steering Wheel"),
    TILT("Tilt Steering");

    companion object {
        fun fromName(raw: String?): ControlScheme =
            entries.firstOrNull { it.name == raw } ?: TOUCH_ARROWS
    }
}

enum class RoomStatus {
    WAITING,
    COUNTDOWN,
    RACING,
    FINISHED;

    companion object {
        fun fromName(raw: String?): RoomStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

data class CarSpec(
    val id: String,
    val name: String,
    val className: String,
    val baseSpeedKmh: Int,
    val baseAccel: Int,
    val baseHandling: Int,
    val baseNitro: Int,
    val coinPrice: Long,
    val vipOnly: Boolean = false,
    val iapProductId: String? = null,
    val defaultColorHex: String,
)

object CarCatalog {
    val cars = listOf(
        CarSpec(
            id = "apex_gt",
            name = "Apex GT",
            className = "Street Pro",
            baseSpeedKmh = 265,
            baseAccel = 74,
            baseHandling = 78,
            baseNitro = 70,
            coinPrice = 0L,
            defaultColorHex = "#FF2A4B",
        ),
        CarSpec(
            id = "vortex_v8",
            name = "Vortex V8",
            className = "Sport GT",
            baseSpeedKmh = 285,
            baseAccel = 80,
            baseHandling = 82,
            baseNitro = 78,
            coinPrice = 5000L,
            defaultColorHex = "#00E5FF",
        ),
        CarSpec(
            id = "solaris_hyper",
            name = "Solaris Hyper",
            className = "Super",
            baseSpeedKmh = 305,
            baseAccel = 86,
            baseHandling = 84,
            baseNitro = 85,
            coinPrice = 12000L,
            defaultColorHex = "#FFC82C",
        ),
        CarSpec(
            id = "phantom_r",
            name = "Phantom R",
            className = "Hyper",
            baseSpeedKmh = 325,
            baseAccel = 92,
            baseHandling = 89,
            baseNitro = 90,
            coinPrice = 25000L,
            iapProductId = "phantom_r_unlock",
            defaultColorHex = "#8B5CF6",
        ),
        CarSpec(
            id = "titan_nitro",
            name = "Titan Nitro X",
            className = "VIP Legend",
            baseSpeedKmh = 345,
            baseAccel = 96,
            baseHandling = 94,
            baseNitro = 98,
            coinPrice = 0L,
            vipOnly = true,
            iapProductId = "vip_membership",
            defaultColorHex = "#18D860",
        ),
    )

    val paintSwatches = listOf(
        "#FF2A4B" to "Crimson Red",
        "#00E5FF" to "Neon Blue",
        "#FFC82C" to "Solar Gold",
        "#18D860" to "Venom Green",
        "#F5F8FF" to "Pearl White",
        "#9B51E0" to "Cyber Purple",
        "#1E293B" to "Carbon Stealth",
    )

    fun byId(id: String?): CarSpec = cars.firstOrNull { it.id == id } ?: cars.first()
}

enum class SpoilerStyle(val label: String, val coinCost: Long) {
    STOCK("Stock Aero", 0L),
    GT_WING("Carbon GT Wing", 1200L),
    HYPER_CARBON("Hyper Twin Wing", 2500L);

    companion object {
        fun fromName(raw: String?): SpoilerStyle =
            entries.firstOrNull { it.name == raw } ?: GT_WING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Racer",
    val countryCode: String = "US",
    val photoUrl: String? = null,
    val coins: Long = 2500L,
    val xp: Long = 0L,
    val level: Long = 1L,
    val wins: Long = 0L,
    val racesCompleted: Long = 0L,
    val selectedCarId: String = "apex_gt",
    val selectedColorHex: String = "#FF2A4B",
    val underglowHex: String = "#00E5FF",
    val spoilerStyle: String = "GT_WING",
    val vipUnlocked: Boolean = false,
    val adsRemoved: Boolean = false,
    val ownedCarIds: List<String> = listOf("apex_gt"),
    val speedLevel: Long = 1L,
    val accelLevel: Long = 1L,
    val handlingLevel: Long = 1L,
    val nitroLevel: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Racer",
    val countryCode: String = "US",
    val level: Long = 1L,
    val wins: Long = 0L,
    val racesCompleted: Long = 0L,
    val rating: Long = 1000L,
    val bestLapMs: Long = 0L,
    val publicEntry: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RaceRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val trackId: String = "city_highway",
    val weather: String = "DAY",
    val laps: Long = 3L,
    val maxPlayers: Long = 8L,
    val status: String = "WAITING",
    val publicRoom: Boolean = true,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RoomRacer(
    @DocumentId val id: String = "",
    val racerUid: String = "",
    val roomId: String = "",
    val displayName: String = "Racer",
    val countryCode: String = "US",
    val carId: String = "apex_gt",
    val colorHex: String = "#FF2A4B",
    val ready: Boolean = false,
    val activeInRoom: Boolean = true,
    val lap: Long = 1L,
    val trackProgress: Double = 0.0,
    val lateralOffset: Double = 0.0,
    val speedKmh: Long = 0L,
    val nitroActive: Boolean = false,
    val finished: Boolean = false,
    val finishTimeMs: Long = 0L,
    val pingMs: Long = 32L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TelemetryEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val trackId: String? = null,
    val raceTimeMs: Long? = null,
    val position: Long? = null,
    val coinsEarned: Long = 0L,
    val adFormat: String? = null,
    val productId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class GameSettings(
    val soundEnabled: Boolean = true,
    val controlScheme: ControlScheme = ControlScheme.TOUCH_ARROWS,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val colyseusServerUrl: String = com.example.BuildConfig.COLYSEUS_SERVER_URL,
)

data class AdminDashboardStats(
    val registeredPlayers: Int = 0,
    val dailyActiveUsers: Int = 0,
    val totalRacesCompleted: Int = 0,
    val adImpressions: Int = 0,
    val rewardedCompletions: Int = 0,
    val iapPurchases: Int = 0,
    val totalCoinsAwarded: Long = 0L,
)

data class RaceResultSummary(
    val isMultiplayer: Boolean,
    val trackId: TrackId,
    val weatherMode: WeatherMode,
    val position: Int,
    val totalRacers: Int,
    val raceTimeMs: Long,
    val bestLapMs: Long,
    val baseCoins: Long,
    val bonusCoins: Long,
    val xpEarned: Long,
    val standings: List<RacerStanding> = emptyList(),
)

data class RacerStanding(
    val uid: String,
    val name: String,
    val countryCode: String,
    val isBot: Boolean,
    val position: Int,
    val progressScore: Float,
    val finishTimeMs: Long,
)
