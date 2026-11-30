package com.multiversevpn.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.multiversevpn.app.ProfileStore.Profile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VpnRepository(application)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _uiState = MutableStateFlow(VpnUiState())
    val uiState: StateFlow<VpnUiState> = _uiState.asStateFlow()

    private var lastCatalogRequest = -1L
    private var isSyncingCatalog = false
    var pendingAdOnConnect = false
    var pendingInterstitialOnConnect = false

    private val refreshRunnable = object : Runnable {
        override fun run() {
            updateUiState()
            mainHandler.postDelayed(this, 1000)
        }
    }

    init {
        refreshCatalog()
        startPolling()
    }

    fun startPolling() {
        mainHandler.removeCallbacks(refreshRunnable)
        mainHandler.post(refreshRunnable)
    }

    fun stopPolling() {
        mainHandler.removeCallbacks(refreshRunnable)
    }

    override fun onCleared() {
        stopPolling()
        super.onCleared()
    }

    fun updateUiState() {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val state = TunnelService.state
            val activeId = TunnelService.profileId
            val message = TunnelService.message
            val activeProfile = Profile.find(activeId)

            var selected = repository.getSelectedProfile()
            if (isActiveState(state) && activeProfile != null) {
                selected = activeProfile
            }

            val isVip = repository.isVipSubscribed()
            val isActive = isActiveState(state)

            if (!isActive && !isVip) {
                repository.clearVpnTime()
            }

            val validTime = isVip || (isActive && repository.isVpnTimeValid())
            val remainingText = if (isVip) "Unlimited VIP Access" else repository.getFormattedRemainingTime()

            // Disconnect check if expired
            if (isActive && state == "connected") {
                if (!validTime && !pendingAdOnConnect) {
                    repository.clearVpnTime()
                    TunnelService.disconnect(context)
                }
            }

            val profiles = Profile.entries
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

            _uiState.update { current ->
                current.copy(
                    connectionState = state,
                    activeProfileId = activeId,
                    message = message,
                    selectedProfile = selected,
                    profiles = profiles,
                    isTimeValid = validTime,
                    remainingTimeText = remainingText,
                    catalogStatus = repository.getCatalogStatus(),
                    isCatalogConfigured = repository.isCatalogConfigured(),
                    isSyncingCatalog = isSyncingCatalog,
                    isVipSubscribed = isVip
                )
            }
        }
    }

    fun checkAdStateOnResume() {
        val context = getApplication<Application>()
        if (repository.wasAdShowingWithoutReward() && !repository.isVpnTimeValid()) {
            repository.clearAdShowingState()
            if (isActiveState(TunnelService.state)) {
                repository.clearVpnTime()
                TunnelService.disconnect(context)
            }
        } else if (repository.isVpnTimeValid()) {
            repository.clearAdShowingState()
        }
    }

    fun toggleVipSubscription() {
        val current = repository.isVipSubscribed()
        repository.setVipSubscribed(!current)
        updateUiState()
    }

    fun selectProfile(profile: Profile) {
        val state = TunnelService.state
        if (isActiveState(state)) return
        repository.selectProfile(profile)
        updateUiState()
    }

    fun refreshCatalog() {
        if (isSyncingCatalog) return
        isSyncingCatalog = true
        lastCatalogRequest = SystemClock.elapsedRealtime()
        updateUiState()

        repository.refreshCatalog {
            isSyncingCatalog = false
            updateUiState()
        }
    }

    fun checkAutoSyncOnResume() {
        val autoSyncIntervalMs = 60_000L
        if (repository.isCatalogConfigured() && (lastCatalogRequest == -1L ||
                    SystemClock.elapsedRealtime() - lastCatalogRequest >= autoSyncIntervalMs)
        ) {
            refreshCatalog()
        }
    }

    fun grantVpnTime(durationMs: Long = MainActivity.ONE_HOUR_MS) {
        repository.addVpnTime(durationMs)
        updateUiState()
    }

    fun clearVpnTime() {
        repository.clearVpnTime()
        updateUiState()
    }

    fun setAdShowingState(isShowing: Boolean, rewardEarned: Boolean = false) {
        repository.setAdShowingState(isShowing, rewardEarned)
    }

    fun clearAdShowingState() {
        repository.clearAdShowingState()
    }

    fun wasAdShowingWithoutReward(): Boolean {
        return repository.wasAdShowingWithoutReward()
    }

    fun disconnectVpn() {
        val context = getApplication<Application>()
        repository.clearVpnTime()
        TunnelService.disconnect(context)
        updateUiState()
    }

    private fun isActiveState(state: String?): Boolean {
        return "connecting" == state || "connected" == state || "disconnecting" == state
    }
}
