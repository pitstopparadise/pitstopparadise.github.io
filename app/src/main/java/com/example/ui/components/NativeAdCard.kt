package com.example.ui.components

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.RadarCyanDim
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidMidnight
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.AdChoicesView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Dark-themed inline native ad card styled to match Radar Obrenovac's M3 surface palette.
 * Clearly labeled with "Oglas" and renders nothing when the release unit ID is empty or
 * while loading fails.
 */
@Composable
fun NativeAdCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val adUnitId = remember(context) {
        if (BuildConfig.DEBUG) {
            TEST_NATIVE_UNIT_ID
        } else {
            context.getString(R.string.admob_native_unit_id).trim()
        }
    }

    if (adUnitId.isBlank()) return

    var nativeAd by remember(adUnitId) { mutableStateOf<NativeAd?>(null) }

    DisposableEffect(context, adUnitId) {
        var isDisposed = false
        val adLoader = AdLoader.Builder(context, adUnitId)
            .forNativeAd { loadedAd ->
                if (isDisposed) {
                    loadedAd.destroy()
                } else {
                    nativeAd?.destroy()
                    nativeAd = loadedAd
                }
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (!isDisposed) {
                        nativeAd?.destroy()
                        nativeAd = null
                    }
                }
            })
            .build()

        adLoader.loadAd(AdRequest.Builder().build())

        onDispose {
            isDisposed = true
            nativeAd?.destroy()
            nativeAd = null
        }
    }

    val currentAd = nativeAd ?: return

    AndroidView(
        factory = { ctx -> createNativeAdView(ctx) },
        update = { adView -> bindNativeAd(adView, currentAd) },
        modifier = modifier.testTag("native_ad_card")
    )
}

private fun createNativeAdView(context: Context): NativeAdView {
    val density = context.resources.displayMetrics.density
    fun dp(value: Int): Int = (value * density).toInt()

    val adView = NativeAdView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    val cardContainer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = GradientDrawable().apply {
            setColor(SlateSurface.toArgb())
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), BorderSubtle.toArgb())
        }
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    // Top row: Oglas badge + advertiser + AdChoices
    val topRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    val badgeView = TextView(context).apply {
        text = context.getString(R.string.ad_badge_label)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        setTextColor(RadarCyan.toArgb())
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setPadding(dp(8), dp(2), dp(8), dp(2))
        background = GradientDrawable().apply {
            setColor(RadarCyanDim.toArgb())
            cornerRadius = dp(6).toFloat()
        }
    }

    val advertiserView = TextView(context).apply {
        id = VIEW_ID_ADVERTISER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(TextSecondary.toArgb())
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(8)
        }
    }

    val adChoicesView = AdChoicesView(context)

    topRow.addView(badgeView)
    topRow.addView(advertiserView)
    topRow.addView(adChoicesView)

    // Middle content row: icon + headline + body
    val contentRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(10)
        }
    }

    val iconView = ImageView(context).apply {
        id = VIEW_ID_ICON
        scaleType = ImageView.ScaleType.CENTER_CROP
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply {
            marginEnd = dp(12)
        }
    }

    val textCol = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }

    val headlineView = TextView(context).apply {
        id = VIEW_ID_HEADLINE
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(TextPrimary.toArgb())
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }

    val bodyView = TextView(context).apply {
        id = VIEW_ID_BODY
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setTextColor(TextSecondary.toArgb())
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(2)
        }
    }

    textCol.addView(headlineView)
    textCol.addView(bodyView)
    contentRow.addView(iconView)
    contentRow.addView(textCol)

    // CTA button (48dp min touch target)
    val ctaButton = Button(context).apply {
        id = VIEW_ID_CTA
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTextColor(VoidMidnight.toArgb())
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        minHeight = dp(48)
        minimumHeight = dp(48)
        background = GradientDrawable().apply {
            setColor(RadarCyan.toArgb())
            cornerRadius = dp(12).toFloat()
        }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(48)
        ).apply {
            topMargin = dp(12)
        }
    }

    cardContainer.addView(topRow)
    cardContainer.addView(contentRow)
    cardContainer.addView(ctaButton)
    adView.addView(cardContainer)

    adView.adChoicesView = adChoicesView
    adView.advertiserView = advertiserView
    adView.iconView = iconView
    adView.headlineView = headlineView
    adView.bodyView = bodyView
    adView.callToActionView = ctaButton

    return adView
}

private fun bindNativeAd(adView: NativeAdView, nativeAd: NativeAd) {
    (adView.headlineView as? TextView)?.text = nativeAd.headline

    val bodyView = adView.bodyView as? TextView
    if (nativeAd.body.isNullOrBlank()) {
        bodyView?.visibility = View.GONE
    } else {
        bodyView?.visibility = View.VISIBLE
        bodyView?.text = nativeAd.body
    }

    val advertiserView = adView.advertiserView as? TextView
    if (nativeAd.advertiser.isNullOrBlank()) {
        advertiserView?.visibility = View.GONE
    } else {
        advertiserView?.visibility = View.VISIBLE
        advertiserView?.text = nativeAd.advertiser
    }

    val iconView = adView.iconView as? ImageView
    val iconDrawable = nativeAd.icon?.drawable
    if (iconDrawable == null) {
        iconView?.visibility = View.GONE
    } else {
        iconView?.visibility = View.VISIBLE
        iconView?.setImageDrawable(iconDrawable)
    }

    val ctaButton = adView.callToActionView as? Button
    if (nativeAd.callToAction.isNullOrBlank()) {
        ctaButton?.visibility = View.GONE
    } else {
        ctaButton?.visibility = View.VISIBLE
        ctaButton?.text = nativeAd.callToAction
    }

    adView.setNativeAd(nativeAd)
}

private const val TEST_NATIVE_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
private val VIEW_ID_HEADLINE = View.generateViewId()
private val VIEW_ID_BODY = View.generateViewId()
private val VIEW_ID_ADVERTISER = View.generateViewId()
private val VIEW_ID_ICON = View.generateViewId()
private val VIEW_ID_CTA = View.generateViewId()
