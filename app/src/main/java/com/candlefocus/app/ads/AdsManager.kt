package com.candlefocus.app.ads

import android.app.Activity
import android.util.Log
import com.candlefocus.app.BuildConfig
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AdMob + Google's consent form (UMP, required in the EEA, UK and Switzerland).
 *
 * Rule for this app: ads never appear while a candle burns. Only a small banner on the
 * Insights and Shop tabs. No full-screen ads that could break someone's focus.
 */
class AdsManager(private val activity: Activity) {
    private val consentInfo: ConsentInformation = UserMessagingPlatform.getConsentInformation(activity)
    private val started = AtomicBoolean(false)

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    /** When true, Profile shows a "Privacy options" button (UMP requirement). */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    val bannerId: String get() = BuildConfig.AD_BANNER_ID

    fun gatherConsentThenStart() {
        consentInfo.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { err ->
                    if (err != null) Log.w(TAG, "Consent form: ${err.message}")
                    _privacyOptionsRequired.value = consentInfo.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    startIfAllowed()
                }
            },
            { err -> Log.w(TAG, "Consent update failed: ${err.message}"); startIfAllowed() },
        )
        startIfAllowed()
    }

    fun showPrivacyOptions() {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { err -> if (err != null) Log.w(TAG, "Privacy options: ${err.message}") }
    }

    private fun startIfAllowed() {
        if (!consentInfo.canRequestAds() || started.getAndSet(true)) return
        if (!bannerId.startsWith("ca-app-pub-") || bannerId.startsWith("ca-app-pub-0000000000000000")) {
            Log.i(TAG, "Ad ids are placeholders, ads stay off. See docs/SETUP.md")
            return
        }
        MobileAds.initialize(activity) {}
        _ready.value = true
    }

    private companion object { const val TAG = "Ads" }
}
