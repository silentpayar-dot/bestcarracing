package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminDashboardStats
import com.example.model.CarCatalog
import com.example.model.LeaderboardEntry
import com.example.model.RaceRoom
import com.example.model.RoomRacer
import com.example.model.RoomStatus
import com.example.model.TelemetryEvent
import com.example.model.TrackId
import com.example.model.UserProfile
import com.example.model.WeatherMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

class GameRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val docPath = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user changed." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = (user.displayName?.trim()?.take(24) ?: "Racer_${uid.take(5)}")
                    .let { if (it.length < 2) "Racer01" else it }
                val country = Locale.getDefault().country.take(2).uppercase().ifBlank { "US" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "countryCode" to country,
                    "photoUrl" to user.photoUrl?.toString()?.take(480),
                    "coins" to 2500L,
                    "xp" to 0L,
                    "level" to 1L,
                    "wins" to 0L,
                    "racesCompleted" to 0L,
                    "selectedCarId" to "apex_gt",
                    "selectedColorHex" to "#FF2A4B",
                    "underglowHex" to "#00E5FF",
                    "spoilerStyle" to "GT_WING",
                    "vipUnlocked" to false,
                    "adsRemoved" to false,
                    "ownedCarIds" to listOf("apex_gt"),
                    "speedLevel" to 1L,
                    "accelLevel" to 1L,
                    "handlingLevel" to 1L,
                    "nitroLevel" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()

                val lbPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "countryCode" to country,
                    "level" to 1L,
                    "wins" to 0L,
                    "racesCompleted" to 0L,
                    "rating" to 1000L,
                    "bestLapMs" to 0L,
                    "publicEntry" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                db.collection("leaderboards").document(uid).set(lbPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboards"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicEntry", true)
                .orderBy("rating", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateCarSelection(carId: String, colorHex: String): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "none"}"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "selectedCarId" to carId,
                    "selectedColorHex" to colorHex,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCarCustomization(underglowHex: String, spoilerStyle: String): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "none"}"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "underglowHex" to underglowHex,
                    "spoilerStyle" to spoilerStyle,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(newName: String): Result<Unit> {
        val trimmed = newName.trim().take(30)
        if (trimmed.length < 2) return Result.failure(IllegalArgumentException("Name must be at least 2 characters"))
        val path = "users/${auth.currentUser?.uid ?: "none"}"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            db.collection("leaderboards").document(uid).update(
                mapOf(
                    "displayName" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun purchaseCarWithCoins(profile: UserProfile, carId: String): Result<Unit> {
        val car = CarCatalog.byId(carId)
        if (car.vipOnly && !profile.vipUnlocked) {
            return Result.failure(IllegalStateException("VIP Membership required for ${car.name}"))
        }
        if (profile.ownedCarIds.contains(carId)) return Result.success(Unit)
        if (profile.coins < car.coinPrice) {
            return Result.failure(IllegalStateException("Not enough coins (${car.coinPrice} needed)"))
        }
        val path = "users/${profile.userId}"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId)
            val newOwned = (profile.ownedCarIds + carId).distinct().take(20)
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to (profile.coins - car.coinPrice).coerceAtLeast(0L),
                    "ownedCarIds" to newOwned,
                    "selectedCarId" to carId,
                    "selectedColorHex" to car.defaultColorHex,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeCarStat(profile: UserProfile, statKey: String, costCoins: Long): Result<Unit> {
        val currentLevel = when (statKey) {
            "speedLevel" -> profile.speedLevel
            "accelLevel" -> profile.accelLevel
            "handlingLevel" -> profile.handlingLevel
            "nitroLevel" -> profile.nitroLevel
            else -> return Result.failure(IllegalArgumentException("Unknown stat"))
        }
        if (currentLevel >= 10L) return Result.failure(IllegalStateException("Stat already at MAX level"))
        if (profile.coins < costCoins) return Result.failure(IllegalStateException("Not enough coins"))
        val path = "users/${profile.userId}"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to (profile.coins - costCoins).coerceAtLeast(0L),
                    statKey to (currentLevel + 1L).coerceAtMost(10L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordRaceCompletion(
        profile: UserProfile,
        trackId: TrackId,
        position: Int,
        raceTimeMs: Long,
        bestLapMs: Long,
        coinsEarned: Long,
        xpEarned: Long,
    ): Result<Unit> {
        val path = "users/${profile.userId}"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId)
            val safeCoins = coinsEarned.coerceIn(0L, 10000L)
            val newXp = profile.xp + xpEarned.coerceIn(0L, 5000L)
            val newLevel = (1L + (newXp / 250L)).coerceIn(1L, 999L)
            val newWins = profile.wins + if (position == 1) 1L else 0L
            val newRaces = profile.racesCompleted + 1L

            db.collection("users").document(uid).update(
                mapOf(
                    "coins" to profile.coins + safeCoins,
                    "xp" to newXp,
                    "level" to newLevel,
                    "wins" to newWins,
                    "racesCompleted" to newRaces,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val ratingGain = when (position) {
                1 -> 35L
                2 -> 18L
                3 -> 8L
                else -> 2L
            }
            val lbRef = db.collection("leaderboards").document(uid)
            val lbSnap = lbRef.get().await()
            val prevBest = lbSnap.getLong("bestLapMs") ?: 0L
            val prevRating = lbSnap.getLong("rating") ?: 1000L
            val updatedBest = if (prevBest == 0L || (bestLapMs in 5000L until prevBest)) bestLapMs else prevBest
            lbRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName,
                    "countryCode" to profile.countryCode,
                    "level" to newLevel,
                    "wins" to newWins,
                    "racesCompleted" to newRaces,
                    "rating" to (prevRating + ratingGain).coerceAtMost(100000L),
                    "bestLapMs" to updatedBest.coerceIn(0L, 3600000L),
                    "publicEntry" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val eventId = "race_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("telemetry_events").document(eventId).set(
                mapOf(
                    "userId" to uid,
                    "eventType" to "RACE_FINISH",
                    "trackId" to trackId.id,
                    "raceTimeMs" to raceTimeMs.coerceIn(5000L, 3600000L),
                    "position" to position.toLong().coerceIn(1L, 8L),
                    "coinsEarned" to safeCoins,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun logAdEventAndReward(
        profile: UserProfile?,
        eventType: String,
        adFormat: String,
        rewardCoins: Long = 0L,
    ): Result<Unit> {
        val path = "telemetry_events"
        return try {
            val uid = requireUserId()
            val safeCoins = rewardCoins.coerceIn(0L, 2000L)
            if (safeCoins > 0L && profile != null) {
                db.collection("users").document(uid).update(
                    mapOf(
                        "coins" to profile.coins + safeCoins,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            val eventId = "ad_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("telemetry_events").document(eventId).set(
                mapOf(
                    "userId" to uid,
                    "eventType" to eventType,
                    "adFormat" to adFormat,
                    "coinsEarned" to safeCoins,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun applyIapEntitlement(profile: UserProfile, productId: String): Result<Unit> {
        val path = "users/${profile.userId}"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId)
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            var coinsAwarded = 0L
            when (productId) {
                "vip_membership" -> {
                    updates["vipUnlocked"] = true
                    updates["adsRemoved"] = true
                    updates["ownedCarIds"] = (profile.ownedCarIds + "titan_nitro").distinct().take(20)
                }
                "coins_pack_25k" -> {
                    coinsAwarded = 25000L
                    updates["coins"] = profile.coins + coinsAwarded
                }
                "phantom_r_unlock" -> {
                    updates["ownedCarIds"] = (profile.ownedCarIds + "phantom_r").distinct().take(20)
                    updates["selectedCarId"] = "phantom_r"
                }
                "neon_skin_bundle" -> {
                    updates["adsRemoved"] = true
                    coinsAwarded = 5000L
                    updates["coins"] = profile.coins + coinsAwarded
                }
            }
            db.collection("users").document(uid).update(updates).await()

            val eventId = "iap_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("telemetry_events").document(eventId).set(
                mapOf(
                    "userId" to uid,
                    "eventType" to "IAP_PURCHASE",
                    "productId" to productId,
                    "coinsEarned" to coinsAwarded,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-Time Online Multiplayer (2-8 Real Human Players via Firestore) ---

    fun observePublicWaitingRooms(): Flow<List<RaceRoom>> = flow {
        val uid = requireUserId()
        val path = "race_rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicRoom", true)
                .whereEqualTo("status", "WAITING")
                .limit(20)
                .snapshots()
                .map { it.toObjects(RaceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyActiveRooms(): Flow<List<RaceRoom>> = flow {
        val uid = requireUserId()
        val path = "race_rooms"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .limit(5)
                .snapshots()
                .map { it.toObjects(RaceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<RaceRoom?> = flow {
        val uid = requireUserId()
        val path = "race_rooms/$roomId"
        emitAll(
            db.collection("race_rooms").document(roomId)
                .snapshots()
                .map { it.toObject(RaceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomRacers(roomId: String): Flow<List<RoomRacer>> = flow {
        val uid = requireUserId()
        val path = "race_rooms/$roomId/racers"
        emitAll(
            db.collection("race_rooms").document(roomId).collection("racers")
                .whereEqualTo("roomId", roomId)
                .whereEqualTo("activeInRoom", true)
                .snapshots()
                .map { it.toObjects(RoomRacer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        profile: UserProfile,
        trackId: TrackId,
        weather: WeatherMode,
        laps: Int,
        publicRoom: Boolean,
    ): Result<String> {
        val code = generateRoomCode()
        val roomId = "ROOM_$code"
        val path = "race_rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomPayload = mapOf(
                "roomCode" to code,
                "hostUid" to uid,
                "trackId" to trackId.id,
                "weather" to weather.name,
                "laps" to laps.toLong().coerceIn(1L, 5L),
                "maxPlayers" to 8L,
                "status" to RoomStatus.WAITING.name,
                "publicRoom" to publicRoom,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("race_rooms").document(roomId).set(roomPayload).await()
            writeRacerEntry(roomId, profile, ready = true)
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(profile: UserProfile, rawCode: String): Result<String> {
        val cleanCode = rawCode.trim().uppercase().replace("ROOM_", "")
        if (!cleanCode.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code"))
        }
        val roomId = "ROOM_$cleanCode"
        val path = "race_rooms/$roomId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("race_rooms").document(roomId)
            val snap = docRef.get().await()
            val room = snap.toObject(RaceRoom::class.java)
                ?: return Result.failure(IllegalStateException("Room $cleanCode not found"))
            if (room.status != RoomStatus.WAITING.name && !room.memberUids.contains(uid)) {
                return Result.failure(IllegalStateException("Race already in progress"))
            }
            if (!room.memberUids.contains(uid)) {
                if (room.memberUids.size >= room.maxPlayers) {
                    return Result.failure(IllegalStateException("Room is full (8/8)"))
                }
                docRef.update(
                    mapOf(
                        "memberUids" to room.memberUids + uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            writeRacerEntry(roomId, profile, ready = false)
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinOrCreateRandomMatch(
        profile: UserProfile,
        trackId: TrackId,
        weather: WeatherMode,
    ): Result<String> {
        val path = "race_rooms"
        return try {
            val uid = requireUserId()
            val waiting = db.collection(path)
                .whereEqualTo("publicRoom", true)
                .whereEqualTo("status", RoomStatus.WAITING.name)
                .limit(10)
                .get()
                .await()
                .toObjects(RaceRoom::class.java)
                .firstOrNull { it.memberUids.size < it.maxPlayers && !it.memberUids.contains(uid) }

            if (waiting != null) {
                val roomId = waiting.id
                db.collection(path).document(roomId).update(
                    mapOf(
                        "memberUids" to waiting.memberUids + uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                writeRacerEntry(roomId, profile, ready = true)
                Result.success(roomId)
            } else {
                createRoom(profile, trackId, weather, laps = 3, publicRoom = true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private suspend fun writeRacerEntry(roomId: String, profile: UserProfile, ready: Boolean) {
        val uid = requireUserId()
        db.collection("race_rooms").document(roomId)
            .collection("racers").document(uid)
            .set(
                mapOf(
                    "racerUid" to uid,
                    "roomId" to roomId,
                    "displayName" to profile.displayName,
                    "countryCode" to profile.countryCode,
                    "carId" to profile.selectedCarId,
                    "colorHex" to profile.selectedColorHex,
                    "ready" to ready,
                    "activeInRoom" to true,
                    "lap" to 1L,
                    "trackProgress" to 0.0,
                    "lateralOffset" to 0.0,
                    "speedKmh" to 0L,
                    "nitroActive" to false,
                    "finished" to false,
                    "finishTimeMs" to 0L,
                    "pingMs" to 32L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
    }

    suspend fun toggleReady(roomId: String, ready: Boolean): Result<Unit> {
        val path = "race_rooms/$roomId/racers/${auth.currentUser?.uid ?: "none"}"
        return try {
            val uid = requireUserId()
            db.collection("race_rooms").document(roomId)
                .collection("racers").document(uid)
                .update(
                    mapOf(
                        "ready" to ready,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomTrack(roomId: String, trackId: TrackId, weather: WeatherMode, laps: Int): Result<Unit> {
        val path = "race_rooms/$roomId"
        return try {
            requireUserId()
            db.collection("race_rooms").document(roomId).update(
                mapOf(
                    "trackId" to trackId.id,
                    "weather" to weather.name,
                    "laps" to laps.toLong().coerceIn(1L, 5L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setRoomStatus(roomId: String, status: RoomStatus): Result<Unit> {
        val path = "race_rooms/$roomId"
        return try {
            requireUserId()
            db.collection("race_rooms").document(roomId).update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncRacerTelemetry(
        roomId: String,
        lap: Int,
        progressPct: Double,
        lateralOffset: Double,
        speedKmh: Int,
        nitroActive: Boolean,
        finished: Boolean,
        finishTimeMs: Long,
        pingMs: Int,
    ): Result<Unit> {
        val path = "race_rooms/$roomId/racers/${auth.currentUser?.uid ?: "none"}"
        return try {
            val uid = requireUserId()
            db.collection("race_rooms").document(roomId)
                .collection("racers").document(uid)
                .update(
                    mapOf(
                        "lap" to lap.toLong().coerceIn(1L, 10L),
                        "trackProgress" to progressPct.coerceIn(0.0, 100.0),
                        "lateralOffset" to lateralOffset.coerceIn(-2.0, 2.0),
                        "speedKmh" to speedKmh.toLong().coerceIn(0L, 500L),
                        "nitroActive" to nitroActive,
                        "finished" to finished,
                        "finishTimeMs" to finishTimeMs.coerceIn(0L, 3600000L),
                        "pingMs" to pingMs.toLong().coerceIn(0L, 9999L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String, room: RaceRoom?): Result<Unit> {
        val path = "race_rooms/$roomId"
        return try {
            val uid = requireUserId()
            runCatching {
                db.collection("race_rooms").document(roomId)
                    .collection("racers").document(uid)
                    .delete()
                    .await()
            }
            if (room != null && room.memberUids.contains(uid)) {
                val remaining = room.memberUids.filter { it != uid }
                if (remaining.isEmpty()) {
                    db.collection("race_rooms").document(roomId).delete().await()
                } else {
                    val newHost = if (room.hostUid == uid) remaining.first() else room.hostUid
                    db.collection("race_rooms").document(roomId).update(
                        mapOf(
                            "memberUids" to remaining,
                            "hostUid" to newHost,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAdminStats(): Result<AdminDashboardStats> {
        return try {
            requireUserId()
            val usersSnap = db.collection("users").get().await()
            val eventsSnap = db.collection("telemetry_events").get().await()
            val events = eventsSnap.toObjects(TelemetryEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val oneDayAgoMs = System.currentTimeMillis() - 86_400_000L
            val activeToday = usersSnap.documents.count { doc ->
                val ts = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                ts >= oneDayAgoMs
            }

            Result.success(
                AdminDashboardStats(
                    registeredPlayers = usersSnap.size(),
                    dailyActiveUsers = activeToday,
                    totalRacesCompleted = events.count { it.eventType == "RACE_FINISH" },
                    adImpressions = events.count { it.eventType == "AD_IMPRESSION" || it.eventType == "AD_REWARDED" },
                    rewardedCompletions = events.count { it.eventType == "AD_REWARDED" },
                    iapPurchases = events.count { it.eventType == "IAP_PURCHASE" },
                    totalCoinsAwarded = events.sumOf { it.coinsEarned },
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/telemetry_events")
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars.random() }.joinToString("")
    }
}
