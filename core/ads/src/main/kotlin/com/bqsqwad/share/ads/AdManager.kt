package com.bqsqwad.share.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.appopen.AppOpenAd.AppOpenAdLoadCallback
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class AdManager @Inject constructor(@ApplicationContext private val context: Context) {
    private val _canRequestAdsState = MutableStateFlow(false)
    val canRequestAdsState: StateFlow<Boolean> = _canRequestAdsState.asStateFlow()

    private var mobileAdsInitialized = false
    private var adFreeRewarded: RewardedAd? = null
    private var premiumRewarded: RewardedAd? = null
    private var transferInterstitial: InterstitialAd? = null
    private var folderInterstitial: InterstitialAd? = null
    private var appOpenAd: AppOpenAd? = null
    @Volatile private var appOpenAllowed = false
    private var lastAppOpenAt = 0L
    private var lastInterstitialAt = 0L

    var consentResolved: Boolean = false
        private set
    var canRequestAds: Boolean = false
        private set
    var rewardedLoaded: Boolean = false
        private set

    fun startConsent(activity: Activity, onDone: () -> Unit) {
        val params = ConsentRequestParameters.Builder().build()
        val consent = UserMessagingPlatform.getConsentInformation(context)
        consent.requestConsentInfoUpdate(activity, params, {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                consentResolved = true
                canRequestAds = consent.canRequestAds()
                _canRequestAdsState.value = canRequestAds
                if (canRequestAds) initializeAdsIfAllowed()
                onDone()
            }
        }, {
            consentResolved = true
            canRequestAds = consent.canRequestAds()
            _canRequestAdsState.value = canRequestAds
            if (canRequestAds) initializeAdsIfAllowed()
            onDone()
        })
    }

    fun privacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            val consent = UserMessagingPlatform.getConsentInformation(context)
            canRequestAds = consent.canRequestAds()
            _canRequestAdsState.value = canRequestAds
            if (canRequestAds) initializeAdsIfAllowed() else clearLoadedAds()
        }
    }

    @Synchronized
    private fun initializeAdsIfAllowed() {
        if (!canRequestAds) return
        if (!mobileAdsInitialized) {
            mobileAdsInitialized = true
            MobileAds.initialize(context) {}
        }
        preload()
    }

    private fun clearLoadedAds() {
        adFreeRewarded = null
        premiumRewarded = null
        transferInterstitial = null
        folderInterstitial = null
        appOpenAd = null
        rewardedLoaded = false
    }

    fun preload() {
        if (!canRequestAds) return
        val request = AdRequest.Builder().build()
        RewardedAd.load(context, AdUnits.AD_FREE_REWARDED, request, object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) { adFreeRewarded = ad; rewardedLoaded = true }
            override fun onAdFailedToLoad(error: LoadAdError) { adFreeRewarded = null; rewardedLoaded = false }
        })
        RewardedAd.load(context, AdUnits.PREMIUM_REWARDED, request, object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) { premiumRewarded = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { premiumRewarded = null }
        })
        InterstitialAd.load(context, AdUnits.TRANSFER_INTERSTITIAL, request, object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) { transferInterstitial = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { transferInterstitial = null }
        })
        InterstitialAd.load(context, AdUnits.FOLDER_COMPLETE_INTERSTITIAL, request, object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) { folderInterstitial = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { folderInterstitial = null }
        })
        AppOpenAd.load(
            context,
            AdUnits.APP_OPEN,
            request,
            AppOpenAd.APP_OPEN_AD_ORIENTATION_PORTRAIT,
            object : AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) { appOpenAd = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { appOpenAd = null }
            },
        )
    }

    fun setAppOpenAllowed(allowed: Boolean) { appOpenAllowed = allowed }

    fun showAppOpenIfReady(activity: Activity) {
        if (!canRequestAds || !appOpenAllowed || activity.isFinishing || activity.isDestroyed) return
        val now = System.currentTimeMillis()
        if (now - lastAppOpenAt < 4 * 60 * 60 * 1000L) return
        val ad = appOpenAd ?: run { preload(); return }
        appOpenAd = null
        lastAppOpenAt = now
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { preload() }
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) { preload() }
        }
        runCatching { ad.show(activity) }.onFailure { preload() }
    }

    fun showTransferComplete(activity: Activity, folderArchive: Boolean = false) {
        if (!canRequestAds || activity.isFinishing || activity.isDestroyed) return
        val now = System.currentTimeMillis()
        if (now - lastInterstitialAt < 90 * 1000L) return
        val ad = if (folderArchive) folderInterstitial else transferInterstitial
        if (ad == null) { preload(); return }
        if (folderArchive) folderInterstitial = null else transferInterstitial = null
        lastInterstitialAt = now
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { preload() }
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) { preload() }
        }
        runCatching { ad.show(activity) }.onFailure { preload() }
    }

    fun showAdFreeRewarded(
        activity: Activity,
        onReward: () -> Unit,
        onUnavailable: () -> Unit = {},
    ) {
        val ad = adFreeRewarded
        if (!canRequestAds || ad == null) {
            preload()
            onUnavailable()
            return
        }
        adFreeRewarded = null
        rewardedLoaded = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { preload() }
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                preload()
                onUnavailable()
            }
        }
        runCatching { ad.show(activity) { onReward() } }
            .onFailure {
                preload()
                onUnavailable()
            }
    }

    fun showPremiumRewarded(
        activity: Activity,
        onReward: () -> Unit,
        onUnavailable: () -> Unit = {},
    ) {
        val ad = premiumRewarded
        if (!canRequestAds || ad == null) {
            preload()
            onUnavailable()
            return
        }
        premiumRewarded = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { preload() }
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                preload()
                onUnavailable()
            }
        }
        runCatching { ad.show(activity) { onReward() } }
            .onFailure {
                preload()
                onUnavailable()
            }
    }
}
