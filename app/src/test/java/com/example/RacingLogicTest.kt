package com.example

import com.example.engine3d.RaceHudSnapshot
import com.example.engine3d.RacePhysicsEngine
import com.example.model.CarCatalog
import com.example.model.RaceResultSummary
import com.example.model.RoomRacer
import com.example.model.SpoilerStyle
import com.example.model.TrackId
import com.example.model.UserProfile
import com.example.model.WeatherMode
import com.example.monetization.PlayBillingManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RacingLogicTest {

    @Test
    fun `car catalog and billing skus match valid definitions`() {
        assertEquals(5, CarCatalog.cars.size)
        val vipCar = CarCatalog.byId("titan_nitro")
        assertTrue(vipCar.vipOnly)
        assertEquals("vip_membership", vipCar.iapProductId)

        val skus = PlayBillingManager.defaultCatalog().map { it.productId }
        assertTrue(skus.containsAll(listOf("vip_membership", "coins_pack_25k", "phantom_r_unlock", "neon_skin_bundle")))
    }

    @Test
    fun `track lookup and spoiler enum fallbacks work safely`() {
        assertEquals(TrackId.NIGHT_CITY, TrackId.fromId("night_city"))
        assertEquals(TrackId.CITY_HIGHWAY, TrackId.fromId("unknown_track"))
        assertEquals(SpoilerStyle.HYPER_CARBON, SpoilerStyle.fromName("HYPER_CARBON"))
        assertEquals(SpoilerStyle.GT_WING, SpoilerStyle.fromName("invalid"))
    }

    @Test
    fun `single player physics accelerates, activates nitro, and completes race`() {
        val profile = UserProfile(
            userId = "test_racer",
            displayName = "TestDriver",
            selectedCarId = "solaris_hyper",
            selectedColorHex = "#FFC82C",
            underglowHex = "#00E5FF",
            spoilerStyle = "HYPER_CARBON",
            speedLevel = 4L,
            accelLevel = 3L,
            handlingLevel = 3L,
            nitroLevel = 4L,
        )
        val carSpec = CarCatalog.byId(profile.selectedCarId)
        val engine = RacePhysicsEngine(
            trackId = TrackId.CITY_HIGHWAY,
            weatherMode = WeatherMode.DAY,
            totalLaps = 1,
            isMultiplayer = false,
            playerProfile = profile,
            carSpec = carSpec,
        )

        var latestHud = RaceHudSnapshot()
        var finishedSummary: RaceResultSummary? = null
        engine.setCallbacks(
            onHudUpdate = { latestHud = it },
            onRaceFinished = { finishedSummary = it },
        )

        // Advance past 3.2s countdown
        repeat(70) { engine.step(0.05f) }
        assertTrue(latestHud.raceStarted)
        assertEquals(6, latestHud.totalRacers)

        // Hold throttle + nitro until 1800m lap finishes
        engine.throttleInput = true
        engine.nitroInput = true
        var maxObservedSpeed = 0
        repeat(600) {
            if (finishedSummary == null) {
                engine.step(0.05f)
                if (latestHud.speedKmh > maxObservedSpeed) {
                    maxObservedSpeed = latestHud.speedKmh
                }
            }
        }

        assertTrue("Expected boosted top speed > 280 km/h, got $maxObservedSpeed", maxObservedSpeed > 280)
        assertNotNull("Expected race to complete within simulation steps", finishedSummary)
        val summary = finishedSummary!!
        assertTrue(summary.baseCoins >= 150L)
        assertFalse(summary.isMultiplayer)
    }

    @Test
    fun `multiplayer physics never adds fake AI bots`() {
        val profile = UserProfile(userId = "human_1", displayName = "HumanOne")
        val remote = RoomRacer(
            racerUid = "human_2",
            roomId = "ROOM_AB12CD",
            displayName = "HumanTwo",
            countryCode = "PK",
            carId = "vortex_v8",
            colorHex = "#00E5FF",
            ready = true,
            activeInRoom = true,
            lap = 1L,
            trackProgress = 5.0,
        )
        val engine = RacePhysicsEngine(
            trackId = TrackId.DESERT_ROAD,
            weatherMode = WeatherMode.SUNSET,
            totalLaps = 2,
            isMultiplayer = true,
            playerProfile = profile,
            carSpec = CarCatalog.byId(profile.selectedCarId),
            initialRemoteRacers = listOf(remote),
        )

        val (_, opponents) = engine.step(0.02f)
        assertEquals(1, opponents.size)
        assertFalse(opponents.first().isBot)
        assertEquals("HumanTwo", opponents.first().name)
    }
}
