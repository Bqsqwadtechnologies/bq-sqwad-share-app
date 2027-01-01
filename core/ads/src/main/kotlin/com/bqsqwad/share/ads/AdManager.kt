package com.bqsqwad.share.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ad rules (Google Play / AdMob policy):
 *  - Nothing loads before the UMP consent flow has finished.
 *  - Full-screen ads appear only at natural breaks: app launch / return (App Open),
 *    moving between screens, and after a transfer finishes.
 *  - Never while pairing, scanning, transferring, typing, or inside Private Vault ([setBusy]).
 *  - Rewarded ads are always opt-in, and an active ad-free reward silences every non-rewarded ad.
 */
@Singleton
class AdManager @Inject constructor(@ApplicationContext private val context: Context) {
    companion object {
        const val FIRST_BREAK_DELAY_MS = 30_000L
        const val BREAK_GAP_MS = 45_000L
        const val DONE_GAP_MS = 30_000L
        const val APP_OPEN_AWAY_MS = 15_000L
        const val APP_OPEN_GAP_MS = 120_000L
        private const val APP_OPEN_TTL_MS = 4 * 60 * 60 * 1000L
    }

    private val _canRequestAdsState = MutableStateFlow(false)
    val canRequestAdsState: StateFlow<Boolean> = _canRequestAdsState.asStateFlow()
    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()
    private val _adFree = MutableStateFlow(false)
    /** True while a reward or premium grants an ad-free period. */
    val adFree: StateFlow<Boolean> = _adFree.asStateFlow()

    private var mobileAdsInitialized = false
    private var adFreeRewarded: RewardedAd? = null
    private var premiumRewarded: RewardedAd? = null
    private var breakInterstitial: InterstitialAd? = null
    private var folderInterstitial: InterstitialAd? = null
    private var appOpenAd: AppOpenAd? = null
    private var appOpenLoadedAt = 0L
    private var loadingAppOpen = false
    private var loadingBreak = false
    private var loadingFolder = false
    private var loadingAdFree = false
    private var loadingPremium = false

    private val startedAt = SystemClock.elapsedRealtime()
    private var lastFullScreenAt = 0L
    private var lastAppOpenAt = 0L
    private var backgroundedAt = 0L
    private var showingFullScreen = false
    private var coldStartShown = false
    @Volatile private var busy = false

    var consentResolved: Boolean = false
        private set
    var canRequestAds: Boolean = false
        private set
    val rewardedLoaded: Boolean get() = adFreeRewarded != null

    private fun request() = AdRequest.Builder().build()

    fun startConsent(activity: Activity, onDone: () -> Unit = {}) {
        val consent = UserMessagingPlatform.getConsentInformation(context)
        val finish = {
            consentResolved = true
            refreshConsent(consent)
            onDone()
            if (canRequestAds) showAppOpenIfReady(activity, coldStart = true)
        }
        // Consent from an earlier session lets ads start loading immediately.
        if (consent.canRequestAds()) refreshConsent(consent)
        consent.requestConsentInfoUpdate(
            activity, ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { finish() } },
            { finish() },
        )
    }

    private fun refreshConsent(consent: ConsentInformation) {
        canRequestAds = consent.canRequestAds()
        _canRequestAdsState.value = canRequestAds
        _privacyOptionsRequired.value = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (canRequestAds) initialize() else clearLoadedAds()
    }

    fun privacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            refreshConsent(UserMessagingPlatform.getConsentInformation(context))
        }
    }

    @Synchronized
    private fun initialize() {
        if (!mobileAdsInitialized) {
            mobileAdsInitialized = true
            MobileAds.initialize(context) {}
        }
        preload()
    }

    private fun clearLoadedAds() {
        adFreeRewarded = null; premiumRewarded = null; breakInterstitial = null; folderInterstitial = null; appOpenAd = null
    }

    /** Pairing, scanning, active transfer, text entry or Private Vault. */
    fun setBusy(value: Boolean) { busy = value }
    @Suppress("UNUSED_PARAMETER") fun setAdFree(value: Boolean) { _adFree.value = false } // ads always on

    /** Whether banners and natives may render now. */
    val inlineAllowed: Boolean get() = canRequestAds && !_adFree.value

    fun preload() {
        if (!canRequestAds) return
        if (false && adFreeRewarded == null && !loadingAdFree) { // ad-free reward retired
            loadingAdFree = true
            RewardedAd.load(context, AdUnits.AD_FREE_REWARDED, request(), object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { adFreeRewarded = ad; loadingAdFree = false }
                override fun onAdFailedToLoad(error: LoadAdError) { loadingAdFree = false }
            })
        }
        if (premiumRewarded == null && !loadingPremium) {
            loadingPremium = true
            RewardedAd.load(context, AdUnits.PREMIUM_REWARDED, request(), object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { premiumRewarded = ad; loadingPremium = false }
                override fun onAdFailedToLoad(error: LoadAdError) { loadingPremium = false }
            })
        }
        if (_adFree.value) return
        if (breakInterstitial == null && !loadingBreak) {
            loadingBreak = true
            InterstitialAd.load(context, AdUnits.TRANSFER_INTERSTITIAL, request(), object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { breakInterstitial = ad; loadingBreak = false }
                override fun onAdFailedToLoad(error: LoadAdError) { loadingBreak = false }
            })
        }
        if (folderInterstitial == null && !loadingFolder) {
            loadingFolder = true
            InterstitialAd.load(context, AdUnits.FOLDER_COMPLETE_INTERSTITIAL, request(), object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { folderInterstitial = ad; loadingFolder = false }
                override fun onAdFailedToLoad(error: LoadAdError) { loadingFolder = false }
            })
        }
        val stale = SystemClock.elapsedRealtime() - appOpenLoadedAt > APP_OPEN_TTL_MS
        if ((appOpenAd == null || stale) && !loadingAppOpen) {
            loadingAppOpen = true
            AppOpenAd.load(context, AdUnits.APP_OPEN, request(), object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) { appOpenAd = ad; appOpenLoadedAt = SystemClock.elapsedRealtime(); loadingAppOpen = false }
                override fun onAdFailedToLoad(error: LoadAdError) { loadingAppOpen = false }
            })
        }
    }

    private fun blocked(activity: Activity) =
        !canRequestAds || _adFree.value || busy || showingFullScreen || activity.isFinishing || activity.isDestroyed

    fun onAppBackgrounded() { if (!showingFullScreen) backgroundedAt = SystemClock.elapsedRealtime() }

    fun onAppForegrounded(activity: Activity) {
        val away = backgroundedAt
        backgroundedAt = 0L
        if (away == 0L || SystemClock.elapsedRealtime() - away < APP_OPEN_AWAY_MS) return
        showAppOpenIfReady(activity, coldStart = false)
    }

    private fun showAppOpenIfReady(activity: Activity, coldStart: Boolean) {
        if (coldStart && coldStartShown) return
        if (blocked(activity)) return
        val now = SystemClock.elapsedRealtime()
        if (lastAppOpenAt != 0L && now - lastAppOpenAt < APP_OPEN_GAP_MS) return
        val ad = appOpenAd ?: run { preload(); return }
        if (coldStart) coldStartShown = true
        appOpenAd = null
        present(now, isAppOpen = true, onDone = {}) { ad.fullScreenContentCallback = it; ad.show(activity) }
    }

    /** Call when the user moves between screens or tabs. Shows at most once per [BREAK_GAP_MS]. */
    fun maybeShowBreak(activity: Activity) {
        if (blocked(activity)) return
        val now = SystemClock.elapsedRealtime()
        if (now - startedAt < FIRST_BREAK_DELAY_MS || now - lastFullScreenAt < BREAK_GAP_MS) return
        val ad = breakInterstitial ?: run { preload(); return }
        breakInterstitial = null
        present(now, isAppOpen = false, onDone = {}) { ad.fullScreenContentCallback = it; ad.show(activity) }
    }

    /** Call once a transfer has fully finished and its result has been shown. */
    fun showTransferComplete(activity: Activity, folderArchive: Boolean = false) {
        if (blocked(activity)) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastFullScreenAt < DONE_GAP_MS) return
        val ad = (if (folderArchive) folderInterstitial ?: breakInterstitial else breakInterstitial ?: folderInterstitial) ?: run { preload(); return }
        if (ad === folderInterstitial) folderInterstitial = null else breakInterstitial = null
        present(now, isAppOpen = false, onDone = {}) { ad.fullScreenContentCallback = it; ad.show(activity) }
    }

    private inline fun present(now: Long, isAppOpen: Boolean, crossinline onDone: () -> Unit, show: (FullScreenContentCallback) -> Unit) {
        showingFullScreen = true
        lastFullScreenAt = now
        if (isAppOpen) lastAppOpenAt = now
        val cb = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { showingFullScreen = false; lastFullScreenAt = SystemClock.elapsedRealtime(); preload(); onDone() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { showingFullScreen = false; preload(); onDone() }
        }
        runCatching { show(cb) }.onFailure { showingFullScreen = false; preload() }
    }

    fun showAdFreeRewarded(activity: Activity, onReward: () -> Unit, onUnavailable: () -> Unit = {}) =
        showRewarded(activity, adFreeRewarded, { adFreeRewarded = null }, onReward, onUnavailable)

    fun showPremiumRewarded(activity: Activity, onReward: () -> Unit, onUnavailable: () -> Unit = {}) =
        showRewarded(activity, premiumRewarded, { premiumRewarded = null }, onReward, onUnavailable)

    private fun showRewarded(activity: Activity, ad: RewardedAd?, consume: () -> Unit, onReward: () -> Unit, onUnavailable: () -> Unit) {
        if (!canRequestAds || ad == null || activity.isFinishing) { preload(); onUnavailable(); return }
        consume()
        showingFullScreen = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { showingFullScreen = false; lastFullScreenAt = SystemClock.elapsedRealtime(); preload() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { showingFullScreen = false; preload(); onUnavailable() }
        }
        runCatching { ad.show(activity) { onReward() } }.onFailure { showingFullScreen = false; preload(); onUnavailable() }
    }
}
