package com.multiversevpn.app

data class ProfileItemUiState(
    val profile: ServerProfile,
    val displayName: String,
    val isSelected: Boolean,
    val hasKey: Boolean,
    val pingMs: Int
)

data class VpnUiState(
    val connectionState: String = "idle",
    val activeProfileId: String = "",
    val message: String = "",
    val selectedProfile: ServerProfile = ServerProfile.DEFAULT_FREE,
    val profiles: List<ProfileItemUiState> = emptyList(),
    val isTimeValid: Boolean = false,
    val remainingTimeText: String = "0m remaining",
    val catalogStatus: String = "",
    val isCatalogConfigured: Boolean = false,
    val isSyncingCatalog: Boolean = false,
    val isVipSubscribed: Boolean = false
)
