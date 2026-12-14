package com.example.viewmodel

import android.app.Activity
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.ColyseusClient
import com.example.data.ColyseusConnectionState
import com.example.data.GameRepository
import com.example.data.SettingsRepository
import com.example.model.AdminDashboardStats
import com.example.model.ControlScheme
import com.example.model.GameSettings
import com.example.model.GraphicsQuality
import com.example.model.LeaderboardEntry
import com.example.model.RaceResultSummary
import com.example.model.RaceRoom
import com.example.model.RoomRacer
import com.example.model.RoomStatus
import com.example.model.TrackId
import com.example.model.UserProfile
import com.example.model.WeatherMode
import com.example.monetization.AdMobManager
import com.example.monetization.PlayBillingManager
import com.example.monetization.ShopProductUi
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModel(
    private val repository: GameRepository,
    private val settingsRepository: SettingsRepository,
    val adMobManager: AdMobManager,
    val billingManager: PlayBillingManager,
    private val colyseusClient: ColyseusClient,
    val currentUserId: String,
) : ViewModel() {

    val isAdminUser: Boolean = run {
        val user = Firebase.auth.currentUser
        user?.email?.equals(BuildConfig.ADMIN_EMAIL, ignoreCase = true) == true && user.isEmailVerified
    }

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing leaderboard", root)
            emit(UiState.Error(root.message ?: "Failed to load leaderboard"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val publicRooms: StateFlow<List<RaceRoom>> = repository.observePublicWaitingRooms()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myActiveRooms: StateFlow<List<RaceRoom>> = repository.observeMyActiveRooms()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settings: StateFlow<GameSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GameSettings())

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    val activeRoom: StateFlow<RaceRoom?> = _activeRoomId.flatMapLatest { id ->
        if (id == null) flowOf(null) else repository.observeRoom(id).catch { emit(null) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeRacers: StateFlow<List<RoomRacer>> = _activeRoomId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeRoomRacers(id).catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val colyseusState: StateFlow<ColyseusConnectionState> = colyseusClient.state
    val shopProducts: StateFlow<List<ShopProductUi>> = billingManager.products
    val billingConnected: StateFlow<Boolean> = billingManager.billingConnected

    private val _selectedTrack = MutableStateFlow(TrackId.CITY_HIGHWAY)
    val selectedTrack: StateFlow<TrackId> = _selectedTrack.asStateFlow()

    private val _selectedWeather = MutableStateFlow(WeatherMode.DAY)
    val selectedWeather: StateFlow<WeatherMode> = _selectedWeather.asStateFlow()

    private val _selectedLaps = MutableStateFlow(3)
    val selectedLaps: StateFlow<Int> = _selectedLaps.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _lastRaceResult = MutableStateFlow<RaceResultSummary?>(null)
    val lastRaceResult: StateFlow<RaceResultSummary?> = _lastRaceResult.asStateFlow()

    private val _adminStats = MutableStateFlow<UiState<AdminDashboardStats>>(UiState.Loading)
    val adminStats: StateFlow<UiState<AdminDashboardStats>> = _adminStats.asStateFlow()

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { repository.ensureUserProfile(it) }
        }
        billingManager.startConnection()
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun currentProfileOrNull(): UserProfile? =
        (profileState.value as? UiState.Success)?.data

    fun selectTrack(trackId: TrackId) {
        _selectedTrack.value = trackId
        _selectedWeather.value = trackId.defaultWeather
        val roomId = _activeRoomId.value
        val room = activeRoom.value
        if (roomId != null && room?.hostUid == currentUserId) {
            viewModelScope.launch {
                repository.updateRoomTrack(roomId, trackId, _selectedWeather.value, _selectedLaps.value)
            }
        }
    }

    fun selectWeather(weather: WeatherMode) {
        _selectedWeather.value = weather
        val roomId = _activeRoomId.value
        val room = activeRoom.value
        if (roomId != null && room?.hostUid == currentUserId) {
            viewModelScope.launch {
                repository.updateRoomTrack(roomId, _selectedTrack.value, weather, _selectedLaps.value)
            }
        }
    }

    fun selectLaps(laps: Int) {
        _selectedLaps.value = laps.coerceIn(1, 5)
        val roomId = _activeRoomId.value
        val room = activeRoom.value
        if (roomId != null && room?.hostUid == currentUserId) {
            viewModelScope.launch {
                repository.updateRoomTrack(roomId, _selectedTrack.value, _selectedWeather.value, _selectedLaps.value)
            }
        }
    }

    fun selectCarAndColor(carId: String, colorHex: String) {
        viewModelScope.launch {
            repository.updateCarSelection(carId, colorHex).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to update car"
            }
        }
    }

    fun updateCarCustomization(underglowHex: String, spoilerStyle: String) {
        viewModelScope.launch {
            repository.updateCarCustomization(underglowHex, spoilerStyle)
                .onSuccess { _bannerMessage.value = "Car customization saved!" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to save customization" }
        }
    }

    fun buyCar(carId: String) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.purchaseCarWithCoins(profile, carId)
                .onSuccess { _bannerMessage.value = "Car unlocked and equipped!" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Purchase failed" }
        }
    }

    fun upgradeStat(statKey: String, costCoins: Long) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.upgradeCarStat(profile, statKey, costCoins)
                .onSuccess { _bannerMessage.value = "Upgrade installed!" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Upgrade failed" }
        }
    }

    fun updateDisplayName(newName: String) {
        viewModelScope.launch {
            repository.updateDisplayName(newName)
                .onSuccess { _bannerMessage.value = "Driver name updated" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to update name" }
        }
    }

    // --- Multiplayer Actions ---

    fun createRoom(publicRoom: Boolean) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.createRoom(profile, _selectedTrack.value, _selectedWeather.value, _selectedLaps.value, publicRoom)
                .onSuccess { roomId ->
                    _activeRoomId.value = roomId
                    colyseusClient.connect(settings.value.colyseusServerUrl, roomId.removePrefix("ROOM_"), profile.userId, profile.displayName)
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to create room" }
        }
    }

    fun joinRoomByCode(code: String) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.joinRoomByCode(profile, code)
                .onSuccess { roomId ->
                    _activeRoomId.value = roomId
                    colyseusClient.connect(settings.value.colyseusServerUrl, roomId.removePrefix("ROOM_"), profile.userId, profile.displayName)
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Could not join room" }
        }
    }

    fun quickRandomMatch() {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.joinOrCreateRandomMatch(profile, _selectedTrack.value, _selectedWeather.value)
                .onSuccess { roomId ->
                    _activeRoomId.value = roomId
                    colyseusClient.connect(settings.value.colyseusServerUrl, roomId.removePrefix("ROOM_"), profile.userId, profile.displayName)
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Matchmaking failed" }
        }
    }

    fun reconnectToRoom(roomId: String) {
        val profile = currentProfileOrNull() ?: return
        _activeRoomId.value = roomId
        colyseusClient.connect(settings.value.colyseusServerUrl, roomId.removePrefix("ROOM_"), profile.userId, profile.displayName)
    }

    fun toggleReady() {
        val roomId = _activeRoomId.value ?: return
        val me = activeRacers.value.firstOrNull { it.racerUid == currentUserId }
        val next = !(me?.ready ?: false)
        viewModelScope.launch {
            repository.toggleReady(roomId, next)
        }
    }

    fun startMultiplayerRace() {
        val roomId = _activeRoomId.value ?: return
        viewModelScope.launch {
            repository.setRoomStatus(roomId, RoomStatus.RACING)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Could not start race" }
        }
    }

    fun leaveActiveRoom() {
        val roomId = _activeRoomId.value ?: return
        val room = activeRoom.value
        _activeRoomId.value = null
        colyseusClient.disconnect()
        viewModelScope.launch {
            repository.leaveRoom(roomId, room)
        }
    }

    fun syncRaceTelemetry(
        lap: Int,
        progressPct: Double,
        lateral: Double,
        speedKmh: Int,
        nitro: Boolean,
        finished: Boolean,
        finishTimeMs: Long,
    ) {
        val roomId = _activeRoomId.value ?: return
        val ping = (colyseusState.value as? ColyseusConnectionState.Connected)?.latencyMs ?: 32
        colyseusClient.sendTelemetry(lap, progressPct, lateral, speedKmh, nitro)
        viewModelScope.launch {
            repository.syncRacerTelemetry(
                roomId = roomId,
                lap = lap,
                progressPct = progressPct,
                lateralOffset = lateral,
                speedKmh = speedKmh,
                nitroActive = nitro,
                finished = finished,
                finishTimeMs = finishTimeMs,
                pingMs = ping,
            )
            if (finished && activeRoom.value?.hostUid == currentUserId) {
                repository.setRoomStatus(roomId, RoomStatus.FINISHED)
            }
        }
    }

    fun onRaceFinished(summary: RaceResultSummary) {
        _lastRaceResult.value = summary
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.recordRaceCompletion(
                profile = profile,
                trackId = summary.trackId,
                position = summary.position,
                raceTimeMs = summary.raceTimeMs,
                bestLapMs = summary.bestLapMs,
                coinsEarned = summary.baseCoins + summary.bonusCoins,
                xpEarned = summary.xpEarned,
            )
        }
    }

    fun clearLastRaceResult() {
        _lastRaceResult.value = null
    }

    // --- AdMob & Play Billing ---

    fun watchRewardedVideoForCoins(activity: Activity?, rewardAmount: Long = 250L) {
        val profile = currentProfileOrNull()
        adMobManager.showRewardedAd(
            activity = activity,
            onRewardEarned = {
                viewModelScope.launch {
                    repository.logAdEventAndReward(
                        profile = profile,
                        eventType = "AD_REWARDED",
                        adFormat = "REWARDED",
                        rewardCoins = rewardAmount,
                    ).onSuccess {
                        _bannerMessage.value = "Reward earned: +$rewardAmount coins!"
                    }
                }
            },
            onNotReadyOrCancelled = { msg ->
                _bannerMessage.value = msg
            }
        )
    }

    fun logBannerOrInterstitialImpression(format: String) {
        viewModelScope.launch {
            repository.logAdEventAndReward(
                profile = null,
                eventType = "AD_IMPRESSION",
                adFormat = format,
                rewardCoins = 0L,
            )
        }
    }

    fun handleVerifiedIap(productId: String) {
        val profile = currentProfileOrNull() ?: return
        viewModelScope.launch {
            repository.applyIapEntitlement(profile, productId)
                .onSuccess { _bannerMessage.value = "Purchase verified and unlocked!" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to apply entitlement" }
        }
    }

    fun launchIapPurchase(activity: Activity?, productId: String) {
        billingManager.launchPurchase(activity, productId)
    }

    // --- Settings & Admin ---

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSoundEnabled(enabled) }
    }

    fun setControlScheme(scheme: ControlScheme) {
        viewModelScope.launch { settingsRepository.setControlScheme(scheme) }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        viewModelScope.launch { settingsRepository.setGraphicsQuality(quality) }
    }

    fun setColyseusServerUrl(url: String) {
        viewModelScope.launch { settingsRepository.setColyseusServerUrl(url) }
    }

    fun refreshAdminStats() {
        if (!isAdminUser) {
            _adminStats.value = UiState.Error("Owner authorization required")
            return
        }
        _adminStats.value = UiState.Loading
        viewModelScope.launch {
            repository.fetchAdminStats()
                .onSuccess { _adminStats.value = UiState.Success(it) }
                .onFailure { _adminStats.value = UiState.Error(it.localizedMessage ?: "Failed to load admin analytics") }
        }
    }

    companion object {
        private const val TAG = "GameViewModel"
    }
}
