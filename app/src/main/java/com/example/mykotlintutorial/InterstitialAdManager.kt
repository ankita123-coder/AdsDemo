package com.example.mykotlintutorial

import android.app.Activity
import android.content.Context
import android.content.Intent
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
    private const val DEFAULT_INTER_TIMER = 4500L
    private const val DEFAULT_INTER_COUNT = 2

    private var interstitialAd: InterstitialAd? = null
    private var isLoadingAd = false
    private var isInitialized = false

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
        val nextCount = (currentCount - 1).coerceAtLeast(0)
        prefs.edit().putInt(PREF_REMAINING_COUNT, nextCount).apply()

        if (nextCount == 0 && getRemainingTimerMillis(activity) == 0L) {
            showLoadedAd(activity, targetIntent)
        } else {
            activity.startActivity(targetIntent)
        }
    }

    private fun showLoadedAd(activity: Activity, targetIntent: Intent) {
        val ad = interstitialAd
        if (ad == null) {
            loadAd(activity.applicationContext)
            activity.startActivity(targetIntent)
            return
        }

        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                resetCounterAndTimer(activity)
                loadAd(activity.applicationContext)
                activity.startActivity(targetIntent)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.d(TAG, "Interstitial failed to show: ${adError.message}")
                resetCounterAndTimer(activity)
                loadAd(activity.applicationContext)
                activity.startActivity(targetIntent)
            }
        }
        ad.show(activity)
    }

    private fun loadAd(context: Context) {
        if (interstitialAd != null || isLoadingAd) return

        isLoadingAd = true
        InterstitialAd.load(
            context.applicationContext,
            context.getString(R.string.interstitial_ad_unit_id),
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoadingAd = false
                    Log.d(TAG, "Interstitial loaded")
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    interstitialAd = null
                    isLoadingAd = false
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
