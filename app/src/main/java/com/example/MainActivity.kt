package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.ColyseusClient
import com.example.data.GameRepository
import com.example.data.SettingsRepository
import com.example.monetization.AdMobManager
import com.example.monetization.PlayBillingManager
import com.example.ui.AdminDashboardScreen
import com.example.ui.AuthScreen
import com.example.ui.GarageScreen
import com.example.ui.HomeScreen
import com.example.ui.LeaderboardScreen
import com.example.ui.MultiplayerLobbyScreen
import com.example.ui.PrivacyPolicyScreen
import com.example.ui.ProfileScreen
import com.example.ui.RaceScreen
import com.example.ui.SettingsScreen
import com.example.ui.ShopScreen
import com.example.ui.theme.UltimateRacingTheme
import com.example.viewmodel.GameViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object Routes {
    const val HOME = "home"
    const val LOBBY_ONLINE = "lobby_online"
    const val LOBBY_FRIENDS = "lobby_friends"
    const val RACE_SOLO = "race_solo"
    const val RACE_MULTI = "race_multi"
    const val GARAGE = "garage"
    const val SHOP = "shop"
    const val LEADERBOARD = "leaderboard"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
    const val ADMIN = "admin"
}

class MainActivity : ComponentActivity() {
    private lateinit var adMobManager: AdMobManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        adMobManager = AdMobManager(applicationContext)

        setContent {
            UltimateRacingTheme {
                AppRoot(adMobManager = adMobManager)
            }
        }

        window.decorView.post {
            if (!isFinishing && !isDestroyed) {
                adMobManager.initializeWithConsent(this)
            }
        }
    }
}

@Composable
fun AppRoot(adMobManager: AdMobManager) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedGameApp(
                currentUserId = user.uid,
                adMobManager = adMobManager,
                onSignedOut = { currentUser = null },
            )
        }
    }
}

@Composable
private fun AuthenticatedGameApp(
    currentUserId: String,
    adMobManager: AdMobManager,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    var latestViewModel by remember { mutableStateOf<GameViewModel?>(null) }

    val billingManager = remember(currentUserId) {
        PlayBillingManager(
            context = context.applicationContext,
            onVerifiedEntitlement = { productId, _ ->
                latestViewModel?.handleVerifiedIap(productId)
            },
            onBillingStatusMessage = { msg ->
                latestViewModel?.showBanner(msg)
            },
        )
    }

    DisposableEffect(billingManager) {
        onDispose { billingManager.destroy() }
    }

    val gameViewModel: GameViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                GameViewModel(
                    repository = GameRepository(db),
                    settingsRepository = SettingsRepository(app),
                    adMobManager = adMobManager,
                    billingManager = billingManager,
                    colyseusClient = ColyseusClient(),
                    currentUserId = currentUserId,
                )
            }
        }
    )
    latestViewModel = gameViewModel

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val bannerMsg by gameViewModel.bannerMessage.collectAsStateWithLifecycle()

    LaunchedEffect(bannerMsg) {
        val msg = bannerMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            gameViewModel.clearBanner()
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding().coerceAtMost(0.dp)),
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        viewModel = gameViewModel,
                        onPlayOnline = { navController.navigate(Routes.LOBBY_ONLINE) },
                        onPlayWithFriends = { navController.navigate(Routes.LOBBY_FRIENDS) },
                        onSinglePlayer = { navController.navigate(Routes.RACE_SOLO) },
                        onOpenGarage = { navController.navigate(Routes.GARAGE) },
                        onOpenShop = { navController.navigate(Routes.SHOP) },
                        onOpenLeaderboard = { navController.navigate(Routes.LEADERBOARD) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenProfile = { navController.navigate(Routes.PROFILE) },
                        onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                    )
                }

                composable(Routes.LOBBY_ONLINE) {
                    MultiplayerLobbyScreen(
                        viewModel = gameViewModel,
                        friendsModeDefault = false,
                        onBack = { navController.popBackStack() },
                        onLaunchMultiplayerRace = {
                            navController.navigate(Routes.RACE_MULTI) {
                                launchSingleTop = true
                            }
                        },
                    )
                }

                composable(Routes.LOBBY_FRIENDS) {
                    MultiplayerLobbyScreen(
                        viewModel = gameViewModel,
                        friendsModeDefault = true,
                        onBack = { navController.popBackStack() },
                        onLaunchMultiplayerRace = {
                            navController.navigate(Routes.RACE_MULTI) {
                                launchSingleTop = true
                            }
                        },
                    )
                }

                composable(Routes.RACE_SOLO) {
                    RaceScreen(
                        viewModel = gameViewModel,
                        isMultiplayer = false,
                        onExitToHome = {
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        },
                        onNextRace = {
                            navController.navigate(Routes.RACE_SOLO) {
                                popUpTo(Routes.RACE_SOLO) { inclusive = true }
                            }
                        },
                    )
                }

                composable(Routes.RACE_MULTI) {
                    RaceScreen(
                        viewModel = gameViewModel,
                        isMultiplayer = true,
                        onExitToHome = {
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        },
                        onNextRace = {
                            navController.navigate(Routes.LOBBY_ONLINE) {
                                popUpTo(Routes.HOME) { inclusive = false }
                            }
                        },
                    )
                }

                composable(Routes.GARAGE) {
                    GarageScreen(
                        viewModel = gameViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenShop = { navController.navigate(Routes.SHOP) },
                    )
                }

                composable(Routes.SHOP) {
                    ShopScreen(
                        viewModel = gameViewModel,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.LEADERBOARD) {
                    LeaderboardScreen(
                        viewModel = gameViewModel,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileScreen(
                        viewModel = gameViewModel,
                        onBack = { navController.popBackStack() },
                        onSignedOut = onSignedOut,
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        viewModel = gameViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenPrivacyPolicy = { navController.navigate(Routes.PRIVACY) },
                    )
                }

                composable(Routes.PRIVACY) {
                    PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.ADMIN) {
                    AdminDashboardScreen(
                        viewModel = gameViewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
