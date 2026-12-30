package com.example.ui.components

import android.app.Activity
import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.data.AppPreferences
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd

/**
 * Manages AdMob App Open ads using Google Mobile Ads SDK 25 APIs.
 *
 * Safeguards:
 * - Uses Google's official test unit ID in DEBUG builds.
 * - Does nothing in release if `admob_app_open_unit_id` is empty.
 * - Never shows to Premium subscribers.
 * - Enforces a strict 4-hour cooldown persisted in [AppPreferences].
 * - Discards cached ads older than 4 hours (AdMob expiration policy).
 */
class AppOpenAdManager(
    context: Context,
    private val appPreferences: AppPreferences
) {
    private val appContext = context.applicationContext
    private var appOpenAd: AppOpenAd? = null
    private var isLoadingAd = false
    private var isShowingAd = false
    private var loadTimeMillis: Long = 0L

    private fun resolveAdUnitId(): String {
        return if (BuildConfig.DEBUG) {
            TEST_APP_OPEN_UNIT_ID
        } else {
            appContext.getString(R.string.admob_app_open_unit_id).trim()
        }
    }

    private fun isAdAvailable(): Boolean {
        appOpenAd ?: return false
        val age = System.currentTimeMillis() - loadTimeMillis
        if (age >= FOUR_HOURS_MS) {
            appOpenAd = null
            return false
        }
        return true
    }

    private fun isCooldownElapsed(): Boolean {
        val lastShown = appPreferences.getLastAppOpenAdMillis()
        if (lastShown <= 0L) return true
        return System.currentTimeMillis() - lastShown >= FOUR_HOURS_MS
    }

    fun loadAd(isPremium: Boolean) {
        if (isPremium || isLoadingAd || isAdAvailable()) return
        val unitId = resolveAdUnitId()
        if (unitId.isBlank()) return

        isLoadingAd = true
        val request = AdRequest.Builder().build()
        AppOpenAd.load(
            appContext,
            unitId,
            request,
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    appOpenAd = ad
                    isLoadingAd = false
                    loadTimeMillis = System.currentTimeMillis()
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    appOpenAd = null
                    isLoadingAd = false
                }
            }
        )
    }

    fun showAdIfAvailable(
        activity: Activity,
        isPremium: Boolean,
        canShowNow: Boolean = true
    ) {
        if (isPremium || !canShowNow || isShowingAd) return
        if (activity.isFinishing || activity.isDestroyed) return
        if (resolveAdUnitId().isBlank()) return

        if (!isCooldownElapsed()) {
            loadAd(isPremium = false)
            return
        }

        val ad = appOpenAd
        if (ad == null || !isAdAvailable()) {
            loadAd(isPremium = false)
            return
        }

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                appOpenAd = null
                isShowingAd = false
                loadAd(isPremium = false)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                appOpenAd = null
                isShowingAd = false
                loadAd(isPremium = false)
            }

            override fun onAdShowedFullScreenContent() {
                isShowingAd = true
                appPreferences.setLastAppOpenAdMillis(System.currentTimeMillis())
            }
        }

        isShowingAd = true
        ad.show(activity)
    }

    fun clearAd() {
        appOpenAd = null
    }

    private companion object {
        const val TEST_APP_OPEN_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"
        const val FOUR_HOURS_MS = 4L * 60L * 60L * 1000L
    }
}
