package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.ads.AppOpenAdManager
import com.example.ads.InterstitialAdManager
import com.example.data.remote.PhotoApiClients
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration

class PhotoSearchApp : Application(), Application.ActivityLifecycleCallbacks, ImageLoaderFactory {

    val appOpenAdManager: AppOpenAdManager by lazy { AppOpenAdManager() }
    val interstitialAdManager: InterstitialAdManager by lazy { InterstitialAdManager() }
    private var currentActivity: Activity? = null
    private var startedActivityCount = 0
    private var isReturningFromBackground = false

    @Volatile
    var appOpenAdsEnabled: Boolean = true

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient { PhotoApiClients.okHttpClient }
            .crossfade(true)
            .build()

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(this)
        if (BuildConfig.DEBUG) {
            MobileAds.setRequestConfiguration(
                RequestConfiguration.Builder()
                    .setTestDeviceIds(listOf(AdRequest.DEVICE_ID_EMULATOR))
                    .build()
            )
        }
        MobileAds.initialize(this) {
            appOpenAdManager.loadAd(this)
            interstitialAdManager.loadAd(this)
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

    override fun onActivityStarted(activity: Activity) {
        if (!appOpenAdManager.isShowingAd && !interstitialAdManager.isShowingAd) {
            currentActivity = activity
        }
        if (startedActivityCount == 0 && isReturningFromBackground && !interstitialAdManager.isShowingAd) {
            appOpenAdManager.showAdIfAvailable(activity, enabled = appOpenAdsEnabled)
            isReturningFromBackground = false
        }
        startedActivityCount++
    }

    override fun onActivityResumed(activity: Activity) {
        currentActivity = activity
    }

    override fun onActivityPaused(activity: Activity) {}

    override fun onActivityStopped(activity: Activity) {
        startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
        if (startedActivityCount == 0) {
            isReturningFromBackground = true
        }
    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {
        if (currentActivity === activity) {
            currentActivity = null
        }
    }
}
