package com.multiversevpn.app

import android.content.Context
import com.multiversevpn.app.ProfileStore.Profile

class VpnRepository(private val context: Context) {

    fun getSelectedProfile(): Profile {
        return ProfileStore.selected(context)
    }

    fun selectProfile(profile: Profile) {
        ProfileStore.select(context, profile)
    }

    fun getAvailableProfiles(): List<ProfileItemUiState> {
        val selected = getSelectedProfile()
        return Profile.entries
            .filter { ProfileStore.hasKey(context, it.id) }
            .map { profile ->
                ProfileItemUiState(
                    profile = profile,
                    displayName = ProfileStore.displayName(context, profile),
                    isSelected = profile == selected,
                    hasKey = ProfileStore.hasKey(context, profile.id),
                    pingMs = ServerCatalog.ping(context, profile.id)
                )
            }
    }

    fun isCatalogConfigured(): Boolean {
        return ServerCatalog.configured(context)
    }

    fun getCatalogStatus(): String {
        return ServerCatalog.status(context)
    }

    fun refreshCatalog(done: Runnable) {
        ServerCatalog.refresh(context, done)
    }

    fun isVipSubscribed(): Boolean {
        return MainActivity.isVipSubscribed(context) || ServerCatalog.isUserVipFromFirestore(context)
    }

    fun setVipSubscribed(subscribed: Boolean) {
        MainActivity.setVipSubscribed(context, subscribed)
    }

    fun isVpnTimeValid(): Boolean {
        return MainActivity.isVpnTimeValid(context)
    }

    fun getFormattedRemainingTime(): String {
        return MainActivity.getFormattedRemainingTime(context)
    }

    fun addVpnTime(durationMs: Long) {
        MainActivity.addVpnTime(context, durationMs)
    }

    fun clearVpnTime() {
        MainActivity.clearVpnTime(context)
    }

    fun setAdShowingState(isShowing: Boolean, rewardEarned: Boolean = false) {
        MainActivity.setAdShowingState(context, isShowing, rewardEarned)
    }

    fun wasAdShowingWithoutReward(): Boolean {
        return MainActivity.wasAdShowingWithoutReward(context)
    }

    fun clearAdShowingState() {
        MainActivity.clearAdShowingState(context)
    }
}
