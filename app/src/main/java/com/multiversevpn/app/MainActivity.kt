package com.multiversevpn.app

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.firebase.analytics.FirebaseAnalytics
import com.multiversevpn.app.ProfileStore.Profile

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by lazy {
        ViewModelProvider(this)[MainViewModel::class.java]
    }

    private var consentProfile: Profile? = null
    private var firebaseAnalytics: FirebaseAnalytics? = null
    private var adView: AdView? = null
    private var interstitialAd: InterstitialAd? = null
    private var isLoadingAd = false
    private var rewardedAd: RewardedAd? = null
    private var isLoadingRewardedAd = false
    private var userEarnedReward = false

    companion object {
        private const val VPN_CONSENT = 10
        const val PREF_VPN_TIME = "vpn_time_prefs"
        const val KEY_EXPIRY_MS = "expiry_ms"
        const val KEY_AD_SHOWING = "is_ad_showing"
        const val KEY_REWARD_EARNED = "user_earned_reward"
        const val KEY_VIP_SUBSCRIBED = "is_vip_subscribed"
        const val ONE_HOUR_MS = 3_600_000L

        @JvmStatic
        fun isVipSubscribed(context: Context): Boolean {
            return context.getSharedPreferences(PREF_VPN_TIME, MODE_PRIVATE)
                .getBoolean(KEY_VIP_SUBSCRIBED, false) || ServerCatalog.isUserVipFromFirestore(context)
        }

        @JvmStatic
        fun setVipSubscribed(context: Context, subscribed: Boolean) {
            context.getSharedPreferences(PREF_VPN_TIME, MODE_PRIVATE).edit {
                putBoolean(KEY_VIP_SUBSCRIBED, subscribed)
            }
        }

        @JvmStatic
        fun setAdShowingState(context: Context, isShowing: Boolean, rewardEarned: Boolean = false) {
            context.getSharedPreferences(PREF_VPN_TIME, MODE_PRIVATE).edit {
                putBoolean(KEY_AD_SHOWING, isShowing)
                putBoolean(KEY_REWARD_EARNED, rewardEarned)
            }
        }

        @JvmStatic
        fun wasAdShowingWithoutReward(context: Context): Boolean {
            val prefs = context.getSharedPreferences(PREF_VPN_TIME, MODE_PRIVATE)
            val isShowing = prefs.getBoolean(KEY_AD_SHOWING, false)
            val rewardEarned = prefs.getBoolean(KEY_REWARD_EARNED, false)
            return isShowing && !rewardEarned
        }

        @JvmStatic
        fun clearAdShowingState(context: Context) {
            context.getSharedPreferences(PREF_VPN_TIME, MODE_PRIVATE).edit {
                putBoolean(KEY_AD_SHOWING, false)
                putBoolean(KEY_REWARD_EARNED, false)
            }
        }

        @JvmStatic
        fun getVpnAccessExpiry(context: Context): Long {
            return context.getSharedPreferences(PREF_VPN_TIME, MODE_PRIVATE)
                .getLong(KEY_EXPIRY_MS, 0)
        }

        @JvmStatic
        fun addVpnTime(context: Context, durationMs: Long) {
            val current = getVpnAccessExpiry(context)
            val now = System.currentTimeMillis()
            val base = maxOf(current, now)
            val newExpiry = base + durationMs
            context.getSharedPreferences(PREF_VPN_TIME, MODE_PRIVATE).edit {
                putLong(KEY_EXPIRY_MS, newExpiry)
            }
        }

        @JvmStatic
        fun clearVpnTime(context: Context) {
            context.getSharedPreferences(PREF_VPN_TIME, MODE_PRIVATE).edit {
                putLong(KEY_EXPIRY_MS, 0L)
                remove(KEY_EXPIRY_MS)
            }
        }

        @JvmStatic
        fun isVpnTimeValid(context: Context): Boolean {
            return isVipSubscribed(context) || System.currentTimeMillis() < getVpnAccessExpiry(context)
        }

        @JvmStatic
        fun getFormattedRemainingTime(context: Context): String {
            val remainingMs = getVpnAccessExpiry(context) - System.currentTimeMillis()
            if (remainingMs <= 0) return "0m remaining"
            val totalSecs = remainingMs / 1000
            var minutes = totalSecs / 60
            val seconds = totalSecs % 60
            val hours = minutes / 60
            minutes %= 60
            return if (hours > 0) {
                String.format(java.util.Locale.getDefault(), "%dh %02dm remaining", hours, minutes)
            } else {
                String.format(
                    java.util.Locale.getDefault(),
                    "%dm %02ds remaining",
                    minutes,
                    seconds
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            consentProfile = Profile.find(savedInstanceState.getString("consentProfile"))
        }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        firebaseAnalytics = FirebaseAnalytics.getInstance(this)

        val requestConfiguration = RequestConfiguration.Builder()
            .build()
        MobileAds.setRequestConfiguration(requestConfiguration)
        MobileAds.initialize(this) {}
        loadInterstitialAd()
        loadRewardedAd()

        val ad = AdView(this)
        ad.setAdUnitId(getString(R.string.admob_banner_id))
        ad.setAdSize(AdSize.BANNER)
        this.adView = ad
        val bannerAdRequest = AdRequest.Builder().build()
        ad.loadAd(bannerAdRequest)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var showMenuScreen by remember { mutableStateOf(false) }

            LaunchedEffect(uiState.connectionState) {
                checkPendingAds(uiState)
            }

            if (showMenuScreen) {
                MenuScreen(
                    onBackClicked = { showMenuScreen = false },
                    onRateAppClicked = { rateApp() },
                    onShareAppClicked = { shareApp() },
                    onDownloadFullVersionClicked = {
                        showMenuScreen = false
                        openVipDialog()
                    },
                    onSettingsClicked = {
                        showInstallationId()
                    },
                    onFaqSupportClicked = {
                        val uid = ServerCatalog.installationUserId(this@MainActivity)
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/MultiverseVPN_bot?start=help_$uid"))
                        try {
                            startActivity(intent)
                        } catch (e: Exception) {
                            say("Could not open Telegram. Please install Telegram app.")
                        }
                    }
                )
            } else {
                MainScreen(
                    uiState = uiState,
                    adView = adView,
                    onConnectClicked = { onConnectClicked() },
                    onDisconnectClicked = { viewModel.disconnectVpn() },
                    onProfileSelected = { profile -> viewModel.selectProfile(profile) },
                    onRefreshCatalogClicked = { viewModel.refreshCatalog() },
                    onShowAppIdClicked = { showInstallationId() },
                    onToggleVipClicked = { openVipDialog() },
                    onMenuClicked = { showMenuScreen = true }
                )
            }
        }
    }

    private fun checkPendingAds(uiState: VpnUiState) {
        if (uiState.isVipSubscribed) {
            viewModel.pendingAdOnConnect = false
            viewModel.pendingInterstitialOnConnect = false
            return
        }
        if (uiState.connectionState == "connected") {
            if (viewModel.pendingAdOnConnect) {
                viewModel.pendingAdOnConnect = false
                showRewardedAdAfterConnect()
            } else if (viewModel.pendingInterstitialOnConnect) {
                viewModel.pendingInterstitialOnConnect = false
                showInterstitialAdAfterConnect()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        consentProfile?.let { outState.putString("consentProfile", it.id) }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkAdStateOnResume()
        viewModel.checkAutoSyncOnResume()
        adView?.resume()
        viewModel.startPolling()
        ServerCatalog.recordUserActivity(this)
    }

    override fun onPause() {
        adView?.pause()
        viewModel.stopPolling()
        super.onPause()
    }

    override fun onDestroy() {
        adView?.destroy()
        super.onDestroy()
    }

    private fun showInstallationId() {
        val uid = ServerCatalog.installationUserId(this)
        if (uid.isNullOrEmpty()) {
            say("Refresh the server list to get your app ID.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("App installation ID")
            .setMessage("Share this ID with your server operator or Telegram Bot to request VIP access for this installation.\n\n$uid")
            .setNegativeButton("Close", null)
            .setNeutralButton("Open Telegram Bot") { _, _ ->
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/MultiverseVPN_bot?start=vip_$uid"))
                try {
                    startActivity(intent)
                } catch (e: Exception) {
                    say("Could not open Telegram. Please install Telegram app.")
                }
            }
            .setPositiveButton("Copy ID") { _, _ ->
                val clipboard = getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(
                    ClipData.newPlainText(
                        "Multiverse VPN installation ID",
                        uid
                    )
                )
                if (Build.VERSION.SDK_INT < 33) say("App ID copied.")
            }.show()
    }

    private fun openVipDialog() {
        val uid = ServerCatalog.installationUserId(this)
        val isVip = isVipSubscribed(this) || ServerCatalog.isUserVipFromFirestore(this)

        if (isVip) {
            AlertDialog.Builder(this)
                .setTitle("👑 VIP Active Member")
                .setMessage("You are currently enjoying full VIP privileges!\n\n• Access to all High-Speed VIP Servers\n• Zero Ad Interruptions\n• Unlimited Tunnel Time\n\nYour Installation App ID:\n$uid")
                .setPositiveButton("OK", null)
                .setNeutralButton("Copy App ID") { _, _ ->
                    val clipboard = getSystemService(ClipboardManager::class.java)
                    clipboard.setPrimaryClip(ClipData.newPlainText("Multiverse VPN installation ID", uid))
                    say("App ID copied.")
                }
                .show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("👑 Upgrade to MultiverseVPN VIP")
            .setMessage("Get unlimited high-speed access to Singapore VIP, Japan VIP, US VIP servers with ZERO ads!\n\nChoose an option to activate your VIP subscription:")
            .setNegativeButton("Close", null)
            .setNeutralButton("🤖 Open Telegram Bot") { _, _ ->
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/MultiverseVPN_bot?start=vip_$uid"))
                try {
                    startActivity(intent)
                } catch (e: Exception) {
                    say("Could not open Telegram. Please install Telegram app.")
                }
            }
            .setPositiveButton("🎁 Redeem VIP Code") { _, _ ->
                openRedeemCodeDialog()
            }
            .show()
    }

    private fun openRedeemCodeDialog() {
        val input = EditText(this)
        input.hint = "e.g. MV-VIP-98A7-30D"
        input.setSingleLine()
        val container = FrameLayout(this)
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )
        params.leftMargin = 48
        params.rightMargin = 48
        input.layoutParams = params
        container.addView(input)

        AlertDialog.Builder(this)
            .setTitle("🎁 Redeem VIP Code")
            .setMessage("Paste your VIP Redeem Code below:")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Activate VIP") { _, _ ->
                val code = input.text.toString().trim()
                if (code.isEmpty()) {
                    say("Please enter a valid code.")
                    return@setPositiveButton
                }
                say("Validating code...")
                ServerCatalog.redeemVipCode(this, code) { success, msg ->
                    say(msg)
                    if (success) {
                        viewModel.refreshCatalog()
                    }
                }
            }
            .show()
    }

    private fun loadInterstitialAd() {
        if (isLoadingAd || interstitialAd != null) return
        isLoadingAd = true
        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(
            this, getString(R.string.admob_interstitial_id), adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoadingAd = false
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    interstitialAd = null
                    isLoadingAd = false
                }
            })
    }

    private fun loadRewardedAd() {
        if (isLoadingRewardedAd || rewardedAd != null) return
        isLoadingRewardedAd = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            this, getString(R.string.admob_rewarded_id), adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    isLoadingRewardedAd = false
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    rewardedAd = null
                    isLoadingRewardedAd = false
                }
            })
    }

    private fun showRewardedAdAfterConnect() {
        val ad = rewardedAd
        if (ad != null) {
            userEarnedReward = false
            viewModel.setAdShowingState(isShowing = true, rewardEarned = false)
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    val rewardSuccess =
                        userEarnedReward || !viewModel.wasAdShowingWithoutReward()
                    viewModel.clearAdShowingState()
                    rewardedAd = null
                    loadRewardedAd()
                    if (rewardSuccess) {
                        say("1 hour VPN access granted!")
                        viewModel.updateUiState()
                    } else {
                        viewModel.disconnectVpn()
                        say("Watch the full ad to use the VPN.")
                        viewModel.updateUiState()
                    }
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    viewModel.clearAdShowingState()
                    rewardedAd = null
                    loadRewardedAd()
                    viewModel.grantVpnTime(ONE_HOUR_MS)
                    say("Ad unavailable. 1 hour VPN access granted!")
                    viewModel.updateUiState()
                }
            }
            ad.show(this) {
                userEarnedReward = true
                viewModel.grantVpnTime(ONE_HOUR_MS)
                viewModel.setAdShowingState(isShowing = true, rewardEarned = true)
            }
        } else {
            viewModel.clearAdShowingState()
            loadRewardedAd()
            viewModel.grantVpnTime(ONE_HOUR_MS)
            say("Ad loading... 1 hour VPN access granted!")
            viewModel.updateUiState()
        }
    }

    private fun logConnectAnalytics() {
        val analytics = firebaseAnalytics ?: return
        val selected = viewModel.uiState.value.selectedProfile
        val bundle = Bundle()
        bundle.putString("profile_id", selected.id)
        bundle.putString("profile_name", ProfileStore.displayName(this, selected))
        analytics.logEvent("vpn_connect", bundle)

        val contentBundle = Bundle()
        contentBundle.putString(FirebaseAnalytics.Param.ITEM_ID, selected.id)
        contentBundle.putString(FirebaseAnalytics.Param.CONTENT_TYPE, "vpn_profile")
        analytics.logEvent(FirebaseAnalytics.Event.SELECT_CONTENT, contentBundle)
    }

    private fun showInterstitialAdAfterConnect() {
        val ad = interstitialAd
        if (ad != null) {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    interstitialAd = null
                    loadInterstitialAd()
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    interstitialAd = null
                    loadInterstitialAd()
                }
            }
            ad.show(this)
        } else {
            loadInterstitialAd()
        }
    }

    private fun onConnectClicked() {
        logConnectAnalytics()
        if (viewModel.uiState.value.isVipSubscribed) {
            viewModel.pendingAdOnConnect = false
            viewModel.pendingInterstitialOnConnect = false
        } else if (viewModel.uiState.value.isTimeValid) {
            viewModel.pendingInterstitialOnConnect = true
        } else {
            viewModel.pendingAdOnConnect = true
        }
        requestConnection()
    }

    private fun requestConnection() {
        if (consentProfile != null) return
        val selected = viewModel.uiState.value.selectedProfile
        try {
            val intent = VpnService.prepare(this)
            if (intent != null) {
                consentProfile = selected
                startActivityForResult(intent, VPN_CONSENT)
            } else {
                TunnelService.connect(this, selected.id)
            }
        } catch (e: RuntimeException) {
            consentProfile = null
            say("Android could not start the VPN connection.")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != VPN_CONSENT) return
        val profile = consentProfile
        consentProfile = null
        if (resultCode == RESULT_OK && profile != null && ProfileStore.hasKey(this, profile.id)) {
            try {
                TunnelService.connect(this, profile.id)
            } catch (e: RuntimeException) {
                say("Android could not start the VPN connection.")
            }
        } else if (resultCode != RESULT_OK) {
            say("VPN permission was declined.")
        }
    }

    private fun rateApp() {
        val uri = Uri.parse("market://details?id=$packageName")
        val goToMarket = Intent(Intent.ACTION_VIEW, uri)
        goToMarket.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        try {
            startActivity(goToMarket)
        } catch (e: Exception) {
            try {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                    )
                )
            } catch (ex: Exception) {
                say("Could not open Play Store.")
            }
        }
    }

    private fun shareApp() {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(
                Intent.EXTRA_TEXT,
                "Check out Multiverse VPN - Fast & Secure VPN: https://play.google.com/store/apps/details?id=$packageName"
            )
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, "Share Multiverse VPN")
        try {
            startActivity(shareIntent)
        } catch (e: Exception) {
            say("Could not launch share sheet.")
        }
    }

    private fun say(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
