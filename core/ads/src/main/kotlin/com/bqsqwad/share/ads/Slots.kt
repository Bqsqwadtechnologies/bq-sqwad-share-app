package com.bqsqwad.share.ads

import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import com.bqsqwad.share.ads.BuildConfig
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.AdChoicesView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

object AdUnits {
    private const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    private const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"
    private const val TEST_NATIVE = "ca-app-pub-3940256099942544/2247696110"
    private const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
    private const val TEST_APP_OPEN = "ca-app-pub-3940256099942544/9257395921"

    private const val PRODUCTION_APP_ID = "ca-app-pub-2748789567113929~9250342978"
    val APP_ID = if (BuildConfig.DEBUG) TEST_APP_ID else PRODUCTION_APP_ID
    val HOME_BANNER = if (BuildConfig.DEBUG) TEST_BANNER else "ca-app-pub-2748789567113929/3184852834"
    val HISTORY_BANNER = if (BuildConfig.DEBUG) TEST_BANNER else "ca-app-pub-2748789567113929/2610137763"
    val APPS_NATIVE = if (BuildConfig.DEBUG) TEST_NATIVE else "ca-app-pub-2748789567113929/7661310589"
    val HOME_NATIVE = if (BuildConfig.DEBUG) TEST_NATIVE else "ca-app-pub-2748789567113929/4105208956"
    val HISTORY_NATIVE = if (BuildConfig.DEBUG) TEST_NATIVE else "ca-app-pub-2748789567113929/8792402730"
    val TRANSFER_INTERSTITIAL = if (BuildConfig.DEBUG) TEST_INTERSTITIAL else "ca-app-pub-2748789567113929/9483714054"
    val AD_FREE_REWARDED = if (BuildConfig.DEBUG) TEST_REWARDED else "ca-app-pub-2748789567113929/4525854668"
    val PREMIUM_REWARDED = if (BuildConfig.DEBUG) TEST_REWARDED else "ca-app-pub-2748789567113929/5498181672"
    val APP_OPEN = if (BuildConfig.DEBUG) TEST_APP_OPEN else "ca-app-pub-2748789567113929/1843851002"
    val PHOTOS_NATIVE = if (BuildConfig.DEBUG) TEST_NATIVE else "ca-app-pub-2748789567113929/2764207122"
    val VIDEOS_NATIVE = if (BuildConfig.DEBUG) TEST_NATIVE else "ca-app-pub-2748789567113929/4334282970"
    val MUSIC_NATIVE = if (BuildConfig.DEBUG) TEST_NATIVE else "ca-app-pub-2748789567113929/1586856824"
    val FILES_NATIVE = if (BuildConfig.DEBUG) TEST_NATIVE else "ca-app-pub-2748789567113929/5399952630"
    val FAVORITES_NATIVE = if (BuildConfig.DEBUG) TEST_NATIVE else "ca-app-pub-2748789567113929/1460707621"
    val MORE_BANNER = if (BuildConfig.DEBUG) TEST_BANNER else "ca-app-pub-2748789567113929/8081956290"
    val STORAGE_BANNER = if (BuildConfig.DEBUG) TEST_BANNER else "ca-app-pub-2748789567113929/5786965443"
    val TEAM_NATIVE = if (BuildConfig.DEBUG) TEST_NATIVE else "ca-app-pub-2748789567113929/2726734014"
    val FOLDER_COMPLETE_INTERSTITIAL = if (BuildConfig.DEBUG) TEST_INTERSTITIAL else "ca-app-pub-2748789567113929/6647611818"
}

@Composable
fun BannerSlot(enabled: Boolean, adUnitId: String, modifier: Modifier = Modifier) {
    var delayFinished by remember(adUnitId) { mutableStateOf(false) }
    LaunchedEffect(enabled, adUnitId) {
        delayFinished = false
        if (enabled) {
            delay(2_000L)
            delayFinished = true
        }
    }
    val context = LocalContext.current
    val adView = remember(adUnitId, delayFinished) {
        if (!delayFinished) null else runCatching {
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                this.adUnitId = adUnitId
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
            }
        }.getOrNull()
    }
    DisposableEffect(adView) {
        onDispose { adView?.destroy() }
    }
    if (!enabled || !delayFinished || adView == null) return
    AndroidView(
        modifier = modifier.fillMaxWidth().height(60.dp),
        factory = {
            adView.apply { runCatching { loadAd(AdRequest.Builder().build()) } }
        },
        update = { view ->
            if (view.adUnitId != adUnitId) {
                view.adUnitId = adUnitId
                runCatching { view.loadAd(AdRequest.Builder().build()) }
            }
        },
    )
}

@Composable
fun NativeSlot(enabled: Boolean, adUnitId: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var nativeAd by remember(adUnitId) { mutableStateOf<NativeAd?>(null) }
    LaunchedEffect(adUnitId, enabled) {
        nativeAd = null
        if (enabled) {
            delay(2_000L)
            runCatching {
                val loader = AdLoader.Builder(context, adUnitId)
                    .forNativeAd { loaded -> nativeAd = loaded }
                    .withAdListener(object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            nativeAd = null
                        }
                    })
                    .build()
                loader.loadAd(AdRequest.Builder().build())
            }.onFailure { nativeAd = null }
        }
    }
    DisposableEffect(nativeAd) {
        onDispose { nativeAd?.destroy() }
    }
    if (!enabled) return
    nativeAd?.let { ad ->
        AndroidView(
            modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
            factory = { ctx ->
                NativeAdView(ctx).apply {
                    val column = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(16, 12, 16, 12)
                    }
                    val disclosureRow = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    }
                    val disclosure = TextView(ctx).apply {
                        text = "Ad"
                        textSize = 11f
                    }
                    val adChoices = AdChoicesView(ctx)
                    disclosureRow.addView(disclosure)
                    disclosureRow.addView(adChoices, LinearLayout.LayoutParams(32, 24))
                    val headline = TextView(ctx).apply {
                        textSize = 16f
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                    }
                    val media = MediaView(ctx)
                    val body = TextView(ctx).apply { textSize = 13f }
                    val advertiser = TextView(ctx).apply { textSize = 11f }
                    val actionRow = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.END
                    }
                    val icon = ImageView(ctx)
                    val cta = Button(ctx)
                    column.addView(disclosureRow)
                    column.addView(headline)
                    column.addView(media, LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 150,
                    ))
                    column.addView(body)
                    column.addView(advertiser)
                    actionRow.addView(icon, LinearLayout.LayoutParams(48, 48))
                    actionRow.addView(cta)
                    column.addView(actionRow)
                    addView(column, ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ))
                    adChoicesView = adChoices
                    headlineView = headline
                    mediaView = media
                    bodyView = body
                    advertiserView = advertiser
                    iconView = icon
                    callToActionView = cta
                    setNativeAd(ad)
                }
            },
            update = { view ->
                view.headlineView?.let { (it as TextView).text = ad.headline }
                view.bodyView?.let { (it as TextView).text = ad.body.orEmpty() }
                view.advertiserView?.let { (it as TextView).text = ad.advertiser.orEmpty() }
                view.callToActionView?.let {
                    (it as Button).text = ad.callToAction.orEmpty()
                    it.visibility = if (ad.callToAction.isNullOrBlank()) android.view.View.GONE else android.view.View.VISIBLE
                }
                view.iconView?.let {
                    val drawable = ad.icon?.drawable
                    (it as ImageView).setImageDrawable(drawable)
                    it.visibility = if (drawable == null) android.view.View.GONE else android.view.View.VISIBLE
                }
                view.mediaView?.setMediaContent(ad.mediaContent)
                view.setNativeAd(ad)
            },
        )
    }
}
