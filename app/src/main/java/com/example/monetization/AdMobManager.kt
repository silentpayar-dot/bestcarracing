package com.example.monetization

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.ui.theme.RacingDeepNavy
import com.example.ui.theme.TextMuted
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class AdMobManager(private val appContext: Context) {
    private val initialized = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null
    private var completedRacesSinceInterstitial = 0
    private var interstitialRetryAttempt = 0
    private var rewardedRetryAttempt = 0
    private var isLoadingInterstitial = false
    private var isLoadingRewarded = false

    private val _rewardedReady = MutableStateFlow(false)
    val rewardedReady: StateFlow<Boolean> = _rewardedReady.asStateFlow()

    private val _interstitialReady = MutableStateFlow(false)
    val interstitialReady: StateFlow<Boolean> = _interstitialReady.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    private val _consentStatusText = MutableStateFlow("Checking privacy consent...")
    val consentStatusText: StateFlow<String> = _consentStatusText.asStateFlow()

    fun initializeWithConsent(activity: Activity) {
        val params = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .build()
        val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                if (activity.isFinishing || activity.isDestroyed) return@requestConsentInfoUpdate
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "UMP consent form warning: ${formError.message}")
                    }
                    _privacyOptionsRequired.value =
                        consentInfo.privacyOptionsRequirementStatus ==
                            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    _consentStatusText.value = if (consentInfo.canRequestAds()) {
                        "Ads consent granted"
                    } else {
                        "Consent pending / limited ads"
                    }
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAds()
                    }
                }
            },
            { error ->
                Log.w(TAG, "UMP info update fallback: ${error.message}")
                _consentStatusText.value = "Standard AdMob initialized"
                initializeMobileAds()
            }
        )
        if (consentInfo.canRequestAds()) {
            initializeMobileAds()
        }
    }

    fun showPrivacyOptionsForm(activity: Activity, onDismissed: () -> Unit = {}) {
        if (activity.isFinishing || activity.isDestroyed) {
            onDismissed()
            return
        }
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            if (formError != null) {
                Log.w(TAG, "Privacy options form error: ${formError.message}")
            }
            onDismissed()
        }
    }

    private fun initializeMobileAds() {
        if (!initialized.compareAndSet(false, true)) return
        initScope.launch {
            MobileAds.initialize(appContext) {
                initScope.launch {
                    withContext(Dispatchers.Main) {
                        loadInterstitial()
                        loadRewarded()
                    }
                }
            }
        }
    }

    fun loadInterstitial() {
        if (isLoadingInterstitial || interstitialAd != null) return
        isLoadingInterstitial = true
        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(
            appContext,
            BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isLoadingInterstitial = false
                    interstitialRetryAttempt = 0
                    interstitialAd = ad
                    _interstitialReady.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoadingInterstitial = false
                    Log.w(TAG, "Interstitial failed to load (attempt $interstitialRetryAttempt): ${error.message}")
                    interstitialAd = null
                    _interstitialReady.value = false
                    if (interstitialRetryAttempt < MAX_AD_RETRIES) {
                        val delayMs = RETRY_DELAYS_MS[interstitialRetryAttempt]
                        interstitialRetryAttempt += 1
                        mainHandler.postDelayed({ loadInterstitial() }, delayMs)
                    }
                }
            }
        )
    }

    fun loadRewarded() {
        if (isLoadingRewarded || rewardedAd != null) return
        isLoadingRewarded = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            appContext,
            BuildConfig.ADMOB_REWARDED_UNIT_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    isLoadingRewarded = false
                    rewardedRetryAttempt = 0
                    rewardedAd = ad
                    _rewardedReady.value = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoadingRewarded = false
                    Log.w(TAG, "Rewarded failed to load (attempt $rewardedRetryAttempt): ${error.message}")
                    rewardedAd = null
                    _rewardedReady.value = false
                    if (rewardedRetryAttempt < MAX_AD_RETRIES) {
                        val delayMs = RETRY_DELAYS_MS[rewardedRetryAttempt]
                        rewardedRetryAttempt += 1
                        mainHandler.postDelayed({ loadRewarded() }, delayMs)
                    }
                }
            }
        )
    }

    /**
     * Shows interstitial between completed races with frequency capping (every 2 races).
     * Never interrupts an active race and respects VIP/Remove Ads status.
     */
    fun maybeShowPostRaceInterstitial(
        activity: Activity?,
        adsRemoved: Boolean,
        onImpressionLogged: () -> Unit,
        onContinue: () -> Unit,
    ) {
        if (adsRemoved || activity == null) {
            onContinue()
            return
        }
        completedRacesSinceInterstitial += 1
        val ad = interstitialAd
        if (completedRacesSinceInterstitial < 2 || ad == null) {
            if (ad == null) {
                interstitialRetryAttempt = 0
                loadInterstitial()
            }
            onContinue()
            return
        }
        completedRacesSinceInterstitial = 0
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                onImpressionLogged()
            }

            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                _interstitialReady.value = false
                interstitialRetryAttempt = 0
                loadInterstitial()
                onContinue()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitialAd = null
                _interstitialReady.value = false
                interstitialRetryAttempt = 0
                loadInterstitial()
                onContinue()
            }
        }
        ad.show(activity)
    }

    /**
     * Grants reward strictly inside OnUserEarnedRewardListener after full video completion.
     */
    fun showRewardedAd(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onNotReadyOrCancelled: (String) -> Unit,
    ) {
        val ad = rewardedAd
        if (activity == null || ad == null) {
            rewardedRetryAttempt = 0
            loadRewarded()
            onNotReadyOrCancelled("Rewarded video is loading. Please try again in a moment.")
            return
        }
        var rewardGranted = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _rewardedReady.value = false
                rewardedRetryAttempt = 0
                loadRewarded()
                if (!rewardGranted) {
                    onNotReadyOrCancelled("Watch the full video to claim your coin reward.")
                }
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                _rewardedReady.value = false
                rewardedRetryAttempt = 0
                loadRewarded()
                onNotReadyOrCancelled("Ad failed to display: ${error.message}")
            }
        }
        ad.show(activity) {
            rewardGranted = true
            onRewardEarned()
        }
    }

    companion object {
        private const val TAG = "AdMobManager"
        private const val MAX_AD_RETRIES = 3
        private val RETRY_DELAYS_MS = longArrayOf(5_000L, 15_000L, 30_000L)
    }
}

@Composable
fun AdMobBannerBar(
    adsRemoved: Boolean,
    onImpressionLogged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (adsRemoved) return
    val lifecycleOwner = LocalLifecycleOwner.current
    var adViewRef by remember { mutableStateOf<AdView?>(null) }

    DisposableEffect(lifecycleOwner, adViewRef) {
        val adView = adViewRef ?: return@DisposableEffect onDispose {}
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> adView.resume()
                Lifecycle.Event.ON_PAUSE -> adView.pause()
                Lifecycle.Event.ON_DESTROY -> adView.destroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            adView.destroy()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(RacingDeepNavy)
            .navigationBarsPadding()
            .height(54.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "AdMob Banner Slot (Test Unit)",
            color = TextMuted,
            fontSize = 11.sp,
        )
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = BuildConfig.ADMOB_BANNER_UNIT_ID
                    adListener = object : AdListener() {
                        override fun onAdImpression() {
                            onImpressionLogged()
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            Log.w("AdMobBanner", "Banner failed to load: ${error.message}")
                        }
                    }
                    post { loadAd(AdRequest.Builder().build()) }
                    adViewRef = this
                }
            }
        )
    }
}
