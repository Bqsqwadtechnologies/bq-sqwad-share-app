package com.bqsqwad.share.ads

import androidx.compose.ui.graphics.toArgb
import android.graphics.Color as AColor
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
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

/** Adaptive anchored banner. Renders nothing until an ad has loaded, so layout never jumps to an empty box. */
@Composable
fun BannerSlot(enabled: Boolean, adUnitId: String, modifier: Modifier = Modifier) {
    if (!enabled) return
    val context = LocalContext.current
    var ready by remember(adUnitId) { mutableStateOf(false) }
    var loaded by remember(adUnitId) { mutableStateOf(false) }
    LaunchedEffect(adUnitId) { delay(1_200L); ready = true }
    if (!ready) return
    val widthDp = (context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density).toInt()
    val adView = remember(adUnitId) {
        runCatching {
            AdView(context).apply {
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
                this.adUnitId = adUnitId
                adListener = object : AdListener() {
                    override fun onAdLoaded() { loaded = true }
                    override fun onAdFailedToLoad(error: LoadAdError) { loaded = false }
                }
                runCatching { loadAd(AdRequest.Builder().build()) }
            }
        }.getOrNull()
    } ?: return
    DisposableEffect(adView) { onDispose { adView.destroy() } }
    AndroidView(
        modifier = if (loaded) modifier.fillMaxWidth() else modifier.fillMaxWidth().height(0.dp),
        factory = { adView },
    )
}

/** Native ad card styled like the app's glass cards, clearly labelled "Ad". */
@Composable
fun NativeSlot(enabled: Boolean, adUnitId: String, modifier: Modifier = Modifier, large: Boolean = false) {
    if (!enabled) return
    val context = LocalContext.current
    var nativeAd by remember(adUnitId) { mutableStateOf<NativeAd?>(null) }
    LaunchedEffect(adUnitId) {
        delay(1_200L)
        runCatching {
            AdLoader.Builder(context, adUnitId)
                .forNativeAd { loaded -> nativeAd?.destroy(); nativeAd = loaded }
                .withAdListener(object : AdListener() { override fun onAdFailedToLoad(error: LoadAdError) {} })
                .build().loadAd(AdRequest.Builder().build())
        }
    }
    DisposableEffect(adUnitId) { onDispose { nativeAd?.destroy() } }
    val ad = nativeAd ?: return
    val shape = RoundedCornerShape(22.dp)
    AndroidView(
        modifier = modifier.fillMaxWidth().clip(shape).background(com.bqsqwad.share.design.Bq.Card).border(1.dp, com.bqsqwad.share.design.Bq.Stroke, shape),
        factory = { ctx -> buildNativeView(ctx, large) },
        update = { view -> bind(view, ad) },
    )
}

private fun bind(view: NativeAdView, ad: NativeAd) {
    (view.headlineView as? TextView)?.text = ad.headline
    (view.bodyView as? TextView)?.apply { text = ad.body.orEmpty(); visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE }
    (view.advertiserView as? TextView)?.apply { text = ad.advertiser.orEmpty() }
    (view.callToActionView as? Button)?.apply { text = ad.callToAction.orEmpty(); visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE }
    (view.iconView as? ImageView)?.apply { setImageDrawable(ad.icon?.drawable); visibility = if (ad.icon == null) View.GONE else View.VISIBLE }
    view.mediaView?.let { m -> ad.mediaContent?.let { m.mediaContent = it } }
    view.setNativeAd(ad)
}

private fun dp(ctx: android.content.Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

private fun buildNativeView(ctx: android.content.Context, large: Boolean): NativeAdView {
    val textColor = com.bqsqwad.share.design.Bq.Text.toArgb()
    val muted = com.bqsqwad.share.design.Bq.Muted.toArgb()
    return NativeAdView(ctx).apply {
        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 14)) }
        val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val icon = ImageView(ctx)
        val titles = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(ctx, 10), 0, dp(ctx, 8), 0) }
        val badge = TextView(ctx).apply {
            text = "Ad"; textSize = 10f; setTextColor(AColor.parseColor("#050A1A")); setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(ctx, 6), dp(ctx, 1), dp(ctx, 6), dp(ctx, 1))
            background = GradientDrawable().apply { cornerRadius = dp(ctx, 6).toFloat(); setColor(AColor.parseColor("#FFC94D")) }
        }
        val headline = TextView(ctx).apply { textSize = 15f; setTextColor(textColor); setTypeface(typeface, Typeface.BOLD); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        val advertiser = TextView(ctx).apply { textSize = 11f; setTextColor(muted); maxLines = 1 }
        val badgeRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        badgeRow.addView(badge)
        badgeRow.addView(advertiser, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(ctx, 6) })
        titles.addView(headline); titles.addView(badgeRow)
        val adChoices = AdChoicesView(ctx)
        header.addView(icon, LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44)))
        header.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(adChoices, LinearLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24)))
        root.addView(header)
        val media = MediaView(ctx)
        if (large) root.addView(media, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 170)).apply { topMargin = dp(ctx, 10) })
        val body = TextView(ctx).apply { textSize = 13f; setTextColor(muted); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }
        root.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(ctx, 8) })
        val cta = Button(ctx).apply {
            isAllCaps = false; textSize = 14f; setTextColor(AColor.WHITE); setTypeface(typeface, Typeface.BOLD)
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(AColor.parseColor("#2F6BFF"), AColor.parseColor("#00D4FF"))).apply { cornerRadius = dp(ctx, 22).toFloat() }
        }
        root.addView(cta, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 44)).apply { topMargin = dp(ctx, 10) })
        addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        iconView = icon; headlineView = headline; advertiserView = advertiser; bodyView = body; callToActionView = cta; adChoicesView = adChoices
        if (large) mediaView = media
    }
}
