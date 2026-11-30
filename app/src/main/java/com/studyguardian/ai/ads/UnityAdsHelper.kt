package com.studyguardian.ai.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object UnityAdsHelper {
    private const val TAG = "UnityAdsHelper"
    const val GAME_ID = "800445167"
    const val PLACEMENT_REWARDED = "BP_Rewarded_Android"
    const val PLACEMENT_INTERSTITIAL = "BP_Interstitial_Android"
    const val PLACEMENT_BANNER = "BP_Banner_Android"

    var isInitialized = false
        private set

    fun initialize(context: Context) {
        if (isInitialized) return
        if (Build.FINGERPRINT.contains("robolectric", ignoreCase = true)) {
            Log.d(TAG, "Skipping Unity Ads initialization in Robolectric environment.")
            isInitialized = true
            return
        }
        try {
            // testMode = false for real money / live production Unity Ads
            UnityAds.initialize(
                context.applicationContext,
                GAME_ID,
                false,
                object : IUnityAdsInitializationListener {
                    override fun onInitializationComplete() {
                        isInitialized = true
                        Log.d(TAG, "Unity Ads initialized (Real Money Mode, Game ID: $GAME_ID).")
                    }

                    override fun onInitializationFailed(
                        error: UnityAds.UnityAdsInitializationError,
                        message: String
                    ) {
                        Log.e(TAG, "Unity Ads initialization failed: $error - $message")
                    }
                }
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Exception initializing Unity Ads", t)
        }
    }

    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onFallbackOrSkipped: () -> Unit
    ) {
        val callbackSent = AtomicBoolean(false)
        fun failSafely() {
            if (callbackSent.compareAndSet(false, true)) onFallbackOrSkipped()
        }
        fun rewardSafely() {
            if (callbackSent.compareAndSet(false, true)) onRewardEarned()
        }

        if (!isInitialized) {
            initialize(activity)
            // Initialization is asynchronous. Never grant a reward merely because
            // the SDK was not ready; ask the user to retry after initialization.
            failSafely()
            return
        }
        try {
            UnityAds.load(PLACEMENT_REWARDED, object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(placementId: String) {
                    UnityAds.show(
                        activity,
                        PLACEMENT_REWARDED,
                        UnityAdsShowOptions(),
                        object : IUnityAdsShowListener {
                            override fun onUnityAdsShowComplete(
                                placementId: String,
                                state: UnityAds.UnityAdsShowCompletionState
                            ) {
                                if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                                    rewardSafely()
                                } else {
                                    failSafely()
                                }
                            }

                            override fun onUnityAdsShowFailure(
                                placementId: String,
                                error: UnityAds.UnityAdsShowError,
                                message: String
                            ) {
                                Log.w(TAG, "Rewarded show failed: $error - $message")
                                failSafely()
                            }

                            override fun onUnityAdsShowStart(placementId: String) {}
                            override fun onUnityAdsShowClick(placementId: String) {}
                        }
                    )
                }

                override fun onUnityAdsFailedToLoad(
                    placementId: String,
                    error: UnityAds.UnityAdsLoadError,
                    message: String
                ) {
                    Log.w(TAG, "Rewarded ad load failed (${error.name}); no reward granted.")
                    failSafely()
                }
            })
        } catch (t: Throwable) {
            Log.e(TAG, "Rewarded ad failed (${t.javaClass.simpleName}); no reward granted.")
            failSafely()
        }
    }

    fun showInterstitialAd(
        activity: Activity,
        onFinished: () -> Unit = {}
    ) {
        if (!isInitialized) {
            initialize(activity)
            onFinished()
            return
        }
        try {
            UnityAds.load(PLACEMENT_INTERSTITIAL, object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(placementId: String) {
                    UnityAds.show(
                        activity,
                        PLACEMENT_INTERSTITIAL,
                        UnityAdsShowOptions(),
                        object : IUnityAdsShowListener {
                            override fun onUnityAdsShowComplete(
                                placementId: String,
                                state: UnityAds.UnityAdsShowCompletionState
                            ) {
                                onFinished()
                            }

                            override fun onUnityAdsShowFailure(
                                placementId: String,
                                error: UnityAds.UnityAdsShowError,
                                message: String
                            ) {
                                onFinished()
                            }

                            override fun onUnityAdsShowStart(placementId: String) {}
                            override fun onUnityAdsShowClick(placementId: String) {}
                        }
                    )
                }

                override fun onUnityAdsFailedToLoad(
                    placementId: String,
                    error: UnityAds.UnityAdsLoadError,
                    message: String
                ) {
                    onFinished()
                }
            })
        } catch (t: Throwable) {
            Log.e(TAG, "Interstitial ad exception", t)
            onFinished()
        }
    }
}

@Composable
fun UnityBannerAdSlot(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() } ?: return
    var bannerLoaded by remember { mutableStateOf(false) }

    val bannerView = remember(activity) {
        runCatching {
            UnityAdsHelper.initialize(activity)
            BannerView(activity, UnityAdsHelper.PLACEMENT_BANNER, UnityBannerSize(320, 50)).apply {
                listener = object : BannerView.IListener {
                    override fun onBannerLoaded(bannerAdView: BannerView?) {
                        bannerLoaded = true
                    }

                    override fun onBannerShown(bannerAdView: BannerView?) {}
                    override fun onBannerClick(bannerAdView: BannerView?) {}
                    override fun onBannerFailedToLoad(bannerAdView: BannerView?, errorInfo: BannerErrorInfo?) {
                        bannerLoaded = false
                        Log.d("UnityAdsHelper", "Banner not loaded: ${errorInfo?.errorMessage}")
                    }

                    override fun onBannerLeftApplication(bannerAdView: BannerView?) {}
                }
                load()
            }
        }.getOrNull()
    } ?: return

    DisposableEffect(bannerView) {
        onDispose {
            runCatching { bannerView.destroy() }
        }
    }

    if (bannerLoaded) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { bannerView }
            )
        }
    }
}
