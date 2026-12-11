package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import java.lang.ref.WeakReference
import java.util.Date

private object AdMobTestIds {
    const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"
    const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    const val TEST_APP_OPEN = "ca-app-pub-3940256099942544/9257395921"

    fun buildCandidates(primary: String, others: List<String>, debugTestId: String): List<String> {
        val list = mutableListOf<String>()
        if (primary.isNotBlank()) list.add(primary)
        if (BuildConfig.DEBUG) {
            if (!list.contains(debugTestId)) list.add(debugTestId)
        } else {
            others.filter { it.isNotBlank() && it != primary }.forEach { list.add(it) }
        }
        return list.distinct()
    }
}

class AppOpenAdManager {

    private var appOpenAd: AppOpenAd? = null
    private var isLoadingAd = false
    var isShowingAd = false
        private set

    private var loadTimeMs: Long = 0L
    private var lastShownTimeMs: Long = 0L
    private var candidateIndex = 0
    private var workingUnitId: String? = null
    private var pendingActivityRef: WeakReference<Activity>? = null
    private var pendingEnabled: Boolean = true
    private var pendingRequestTimeMs: Long = 0L

    private fun candidates(): List<String> {
        workingUnitId?.let { return listOf(it) }
        return AdMobTestIds.buildCandidates(
            primary = BuildConfig.ADMOB_APP_OPEN_UNIT_ID,
            others = listOf(BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID, BuildConfig.ADMOB_BANNER_UNIT_ID),
            debugTestId = AdMobTestIds.TEST_APP_OPEN
        )
    }

    fun loadAd(context: Context) {
        if (isLoadingAd || isAdAvailable()) return
        val list = candidates()
        if (list.isEmpty()) return
        val unitId = list[candidateIndex % list.size]

        isLoadingAd = true
        val request = AdRequest.Builder().build()
        AppOpenAd.load(
            context.applicationContext,
            unitId,
            request,
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    appOpenAd = ad
                    workingUnitId = unitId
                    isLoadingAd = false
                    loadTimeMs = Date().time
                    Log.d(TAG, "App Open Ad loaded ($unitId)")

                    val pendingActivity = pendingActivityRef?.get()
                    val withinWindow = System.currentTimeMillis() - pendingRequestTimeMs < COLD_START_WINDOW_MS
                    if (pendingActivity != null && !pendingActivity.isFinishing && !pendingActivity.isDestroyed && withinWindow) {
                        pendingActivityRef = null
                        showAdIfAvailable(pendingActivity, enabled = pendingEnabled)
                    }
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    isLoadingAd = false
                    Log.w(TAG, "App Open Ad failed ($unitId): ${loadAdError.message}")
                    if (candidateIndex + 1 < list.size) {
                        candidateIndex++
                        loadAd(context)
                    }
                }
            }
        )
    }

    private fun wasLoadTimeLessThanNHoursAgo(numHours: Long = 4): Boolean {
        val dateDifference = Date().time - loadTimeMs
        val numMilliSecondsPerHour = 3_600_000L
        return dateDifference < numMilliSecondsPerHour * numHours
    }

    private fun isAdAvailable(): Boolean {
        return appOpenAd != null && wasLoadTimeLessThanNHoursAgo()
    }

    fun showAdIfAvailable(
        activity: Activity,
        enabled: Boolean = true,
        showWhenLoadedIfColdStart: Boolean = false,
        onShowAdComplete: () -> Unit = {}
    ) {
        if (!enabled || isShowingAd || activity.isFinishing || activity.isDestroyed) {
            onShowAdComplete()
            return
        }

        // Enforce Google AdMob frequency cap: minimum 60 seconds between App Open Ad impressions
        val now = System.currentTimeMillis()
        if (lastShownTimeMs > 0L && now - lastShownTimeMs < MIN_AD_INTERVAL_MS) {
            onShowAdComplete()
            return
        }

        if (!isAdAvailable()) {
            if (showWhenLoadedIfColdStart) {
                pendingActivityRef = WeakReference(activity)
                pendingEnabled = enabled
                pendingRequestTimeMs = now
            }
            loadAd(activity)
            onShowAdComplete()
            return
        }

        pendingActivityRef = null
        appOpenAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                appOpenAd = null
                isShowingAd = false
                loadAd(activity)
                onShowAdComplete()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                appOpenAd = null
                isShowingAd = false
                loadAd(activity)
                onShowAdComplete()
            }

            override fun onAdShowedFullScreenContent() {
                lastShownTimeMs = System.currentTimeMillis()
                isShowingAd = true
            }
        }
        isShowingAd = true
        appOpenAd?.show(activity)
    }

    private companion object {
        const val TAG = "AppOpenAdManager"
        const val MIN_AD_INTERVAL_MS = 60_000L
        const val COLD_START_WINDOW_MS = 15_000L
    }
}

class InterstitialAdManager {

    private var interstitialAd: InterstitialAd? = null
    private var isLoadingAd = false
    var isShowingAd = false
        private set

    private var lastShownTimeMs: Long = 0L
    private var candidateIndex = 0
    private var workingUnitId: String? = null

    private fun candidates(): List<String> {
        workingUnitId?.let { return listOf(it) }
        return AdMobTestIds.buildCandidates(
            primary = BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID,
            others = listOf(BuildConfig.ADMOB_APP_OPEN_UNIT_ID, BuildConfig.ADMOB_BANNER_UNIT_ID),
            debugTestId = AdMobTestIds.TEST_INTERSTITIAL
        )
    }

    fun loadAd(context: Context) {
        if (isLoadingAd || interstitialAd != null) return
        val list = candidates()
        if (list.isEmpty()) return
        val unitId = list[candidateIndex % list.size]

        isLoadingAd = true
        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            context.applicationContext,
            unitId,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    workingUnitId = unitId
                    isLoadingAd = false
                    Log.d(TAG, "Interstitial Ad loaded ($unitId)")
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    interstitialAd = null
                    isLoadingAd = false
                    Log.w(TAG, "Interstitial Ad failed ($unitId): ${loadAdError.message}")
                    if (candidateIndex + 1 < list.size) {
                        candidateIndex++
                        loadAd(context)
                    }
                }
            }
        )
    }

    fun showAdIfAvailable(
        activity: Activity,
        enabled: Boolean = true,
        bypassCooldown: Boolean = false,
        onComplete: () -> Unit = {}
    ): Boolean {
        if (!enabled || isShowingAd || activity.isFinishing || activity.isDestroyed) {
            onComplete()
            return false
        }

        val now = System.currentTimeMillis()
        val requiredInterval = if (bypassCooldown) MIN_DOWNLOAD_GUARD_MS else MIN_INTERSTITIAL_INTERVAL_MS
        if (lastShownTimeMs > 0L && now - lastShownTimeMs < requiredInterval) {
            onComplete()
            return false
        }

        val ad = interstitialAd
        if (ad == null) {
            loadAd(activity)
            onComplete()
            return false
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                isShowingAd = false
                loadAd(activity)
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                interstitialAd = null
                isShowingAd = false
                loadAd(activity)
                onComplete()
            }

            override fun onAdShowedFullScreenContent() {
                lastShownTimeMs = System.currentTimeMillis()
                isShowingAd = true
            }
        }
        isShowingAd = true
        ad.show(activity)
        return true
    }

    private companion object {
        const val TAG = "InterstitialAdManager"
        const val MIN_INTERSTITIAL_INTERVAL_MS = 90_000L
        const val MIN_DOWNLOAD_GUARD_MS = 3_000L
    }
}

@Composable
fun AdaptiveAdMobBanner(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val candidates = remember {
        AdMobTestIds.buildCandidates(
            primary = BuildConfig.ADMOB_BANNER_UNIT_ID,
            others = listOf(BuildConfig.ADMOB_APP_OPEN_UNIT_ID, BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID),
            debugTestId = AdMobTestIds.TEST_BANNER
        )
    }
    if (candidates.isEmpty()) return

    var candidateIndex by remember { mutableIntStateOf(0) }
    val activeUnitId = candidates[candidateIndex.coerceAtMost(candidates.lastIndex)]

    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.coerceAtLeast(320)
    val adSize = remember(screenWidthDp) {
        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, screenWidthDp)
    }
    val bannerHeightDp = remember(adSize) {
        adSize.getHeight().coerceAtLeast(50)
    }

    val adView = remember(activeUnitId, screenWidthDp) {
        AdView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            adUnitId = activeUnitId
            setAdSize(adSize)
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    Log.d("AdMobBanner", "Banner loaded ($activeUnitId)")
                    requestLayout()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w("AdMobBanner", "Banner failed ($activeUnitId): ${error.message}")
                    if (candidateIndex + 1 < candidates.size) {
                        candidateIndex++
                    }
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(adView) {
        onDispose {
            adView.destroy()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(bannerHeightDp.dp)
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        key(adView) {
            AndroidView(
                factory = { adView },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bannerHeightDp.dp)
            )
        }
    }
}
