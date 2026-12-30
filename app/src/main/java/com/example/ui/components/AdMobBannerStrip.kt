package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.SlateSurface
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * Dedicated large anchored adaptive AdMob banner strip placed strictly outside interactive
 * map/controls (above the NavigationBar) to prevent accidental taps and follow Google Play policies.
 *
 * Uses Google's official test banner unit ID in debug builds to protect the live AdMob
 * account from accidental invalid traffic during development.
 */
@Composable
fun AdMobBannerStrip(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val adUnitId = remember(context) {
        if (BuildConfig.DEBUG) {
            TEST_BANNER_UNIT_ID
        } else {
            context.getString(R.string.admob_banner_unit_id).trim()
        }
    }

    if (adUnitId.isBlank()) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(SlateSurface)
            .testTag("admob_banner_strip")
    ) {
        val adWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
        var isAdLoaded by remember(adUnitId, adWidthDp) { mutableStateOf(false) }

        val adView = remember(context, adUnitId, adWidthDp) {
            val adaptiveSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, adWidthDp)
            AdView(context).apply {
                setAdSize(adaptiveSize)
                this.adUnitId = adUnitId
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        isAdLoaded = true
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isAdLoaded = false
                    }
                }
                loadAd(AdRequest.Builder().build())
            }
        }

        DisposableEffect(lifecycleOwner, adView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> adView.resume()
                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                adView.destroy()
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isAdLoaded) {
                HorizontalDivider(thickness = 1.dp, color = BorderSubtle)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (isAdLoaded) 2.dp else 0.dp),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(factory = { adView })
            }
        }
    }
}

private const val TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
