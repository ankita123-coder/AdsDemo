package com.example.mykotlintutorial

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings

object InterstitialAdManager {
    private const val TAG = "InterstitialAdManager"
    private const val KEY_INTER_TIMER = "is_inter_timer"
    private const val KEY_INTER_COUNT = "is_intercount"
    private const val PREFS_NAME = "interstitial_ad_prefs"
    private const val PREF_REMAINING_COUNT = "remaining_count"
    private const val PREF_LAST_AD_TIME = "last_ad_time"
    private const val DEFAULT_INTER_TIMER = 0L
    private const val DEFAULT_INTER_COUNT = 0
    private const val SPLASH_AD_WAIT_TIME = 5000L

    private var interstitialAd: InterstitialAd? = null
    private var isLoadingAd = false
    private var isInitialized = false
    private var pendingAdReadyCallback: (() -> Unit)? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        configureRemoteConfig()

        if (!isInitialized) {
            isInitialized = true
            MobileAds.initialize(appContext) {
                loadAd(appContext)
            }
        } else {
            loadAd(appContext)
        }
    }

    fun showAdThenOpen(activity: Activity, targetIntent: Intent) {
        initialize(activity)
        fetchRemoteValues()

        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentCount = getRemainingCount(activity)
        val nextCount = if (currentCount == 0) {
            0
        } else {
            (currentCount - 1).coerceAtLeast(0)
        }

        if (currentCount == 0 && getRemainingTimerMillis(activity) == 0L) {
            showLoadedAd(activity, targetIntent)
        } else if (nextCount == 0 && getRemainingTimerMillis(activity) == 0L) {
            prefs.edit().putInt(PREF_REMAINING_COUNT, nextCount).apply()
            showLoadedAd(activity, targetIntent)
        } else {
            prefs.edit().putInt(PREF_REMAINING_COUNT, nextCount).apply()
            activity.startActivity(targetIntent)
        }
    }

    fun showSplashAdThenOpen(activity: Activity, targetIntent: Intent) {
        initialize(activity)
        fetchRemoteValues()

        var isCompleted = false
        val openMainActivity = {
            if (!isCompleted && !activity.isFinishing) {
                isCompleted = true
                activity.startActivity(targetIntent)
                activity.finish()
            }
        }

        val timeoutRunnable = Runnable {
            showLoadedAd(
                activity = activity,
                targetIntent = targetIntent,
                resetCounterAfterAd = false,
                finishCurrentActivity = true,
                fallbackWhenAdMissing = openMainActivity
            )
        }

        mainHandler.postDelayed(timeoutRunnable, SPLASH_AD_WAIT_TIME)
        loadAd(activity.applicationContext) {
            if (!isCompleted) {
                mainHandler.removeCallbacks(timeoutRunnable)
                showLoadedAd(
                    activity = activity,
                    targetIntent = targetIntent,
                    resetCounterAfterAd = false,
                    finishCurrentActivity = true,
                    fallbackWhenAdMissing = openMainActivity
                )
            }
        }
    }

    private fun showLoadedAd(
        activity: Activity,
        targetIntent: Intent,
        resetCounterAfterAd: Boolean = true,
        finishCurrentActivity: Boolean = false,
        fallbackWhenAdMissing: (() -> Unit)? = null
    ) {
        val ad = interstitialAd
        if (ad == null) {
            loadAd(activity.applicationContext)
            if (fallbackWhenAdMissing != null) {
                fallbackWhenAdMissing()
            } else {
                activity.startActivity(targetIntent)
            }
            return
        }

        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                if (resetCounterAfterAd) resetCounterAndTimer(activity)
                loadAd(activity.applicationContext)
                activity.startActivity(targetIntent)
                if (finishCurrentActivity) activity.finish()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.d(TAG, "Interstitial failed to show: ${adError.message}")
                if (resetCounterAfterAd) resetCounterAndTimer(activity)
                loadAd(activity.applicationContext)
                activity.startActivity(targetIntent)
                if (finishCurrentActivity) activity.finish()
            }
        }
        ad.show(activity)
    }

    private fun loadAd(context: Context, onAdReady: (() -> Unit)? = null) {
        if (interstitialAd != null) {
            onAdReady?.invoke()
            return
        }
        if (isLoadingAd) {
            if (onAdReady != null) pendingAdReadyCallback = onAdReady
            return
        }

        isLoadingAd = true
        if (onAdReady != null) pendingAdReadyCallback = onAdReady
        InterstitialAd.load(
            context.applicationContext,
            context.getString(R.string.interstitial_ad_unit_id),
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoadingAd = false
                    Log.d(TAG, "Interstitial loaded")
                    pendingAdReadyCallback?.invoke()
                    pendingAdReadyCallback = null
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    interstitialAd = null
                    isLoadingAd = false
                    pendingAdReadyCallback = null
                    Log.d(TAG, "Interstitial failed to load: ${loadAdError.message}")
                }
            }
        )
    }

    private fun configureRemoteConfig() {
        val remoteConfig = FirebaseRemoteConfig.getInstance()
        val settings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(3600)
            .build()

        remoteConfig.setConfigSettingsAsync(settings)
        remoteConfig.setDefaultsAsync(
            mapOf(
                KEY_INTER_TIMER to DEFAULT_INTER_TIMER.toString(),
                KEY_INTER_COUNT to DEFAULT_INTER_COUNT.toString()
            )
        )
    }

    private fun fetchRemoteValues() {
        FirebaseRemoteConfig.getInstance().fetchAndActivate()
    }

    private fun getRemainingCount(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedCount = prefs.getInt(PREF_REMAINING_COUNT, -1)
        return if (savedCount >= 0) savedCount else getRemoteInterCount()
    }

    private fun getRemainingTimerMillis(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastAdTime = prefs.getLong(PREF_LAST_AD_TIME, 0L)
        if (lastAdTime == 0L) return 0L

        val elapsedTime = System.currentTimeMillis() - lastAdTime
        return (getRemoteInterTimer() - elapsedTime).coerceAtLeast(0L)
    }

    private fun resetCounterAndTimer(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(PREF_REMAINING_COUNT, getRemoteInterCount())
            .putLong(PREF_LAST_AD_TIME, System.currentTimeMillis())
            .apply()
    }

    private fun getRemoteInterCount(): Int {
        return FirebaseRemoteConfig.getInstance().getStringValue(KEY_INTER_COUNT, DEFAULT_INTER_COUNT.toString())
            .toIntOrNull()
            ?.coerceAtLeast(0)
            ?: DEFAULT_INTER_COUNT
    }

    private fun getRemoteInterTimer(): Long {
        return FirebaseRemoteConfig.getInstance().getStringValue(KEY_INTER_TIMER, DEFAULT_INTER_TIMER.toString())
            .toLongOrNull()
            ?.coerceAtLeast(0L)
            ?: DEFAULT_INTER_TIMER
    }

    private fun FirebaseRemoteConfig.getStringValue(key: String, fallback: String): String {
        return getString(key).ifBlank { fallback }
    }
}
