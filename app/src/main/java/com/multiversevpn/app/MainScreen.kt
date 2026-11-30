package com.multiversevpn.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdView
import com.multiversevpn.app.ProfileStore.Profile

val PaperColor = Color(0xFFF7F8F3)
val InkColor = Color(0xFF143A3C)
val MutedColor = Color(0xFF536968)
val LineColor = Color(0xFFD8DFD8)
val MintColor = Color(0xFFC1EFA7)
val CardBackground = Color(0xFF143A3C)
val CaptionColor = Color(0xFFC2DBD2)
val EndpointColor = Color(0xFFD3E1DC)
val WarningColor = Color(0xFFFFDFC6)

@Composable
fun MainScreen(
    uiState: VpnUiState,
    adView: AdView?,
    onConnectClicked: () -> Unit,
    onDisconnectClicked: () -> Unit,
    onProfileSelected: (Profile) -> Unit,
    onRefreshCatalogClicked: () -> Unit,
    onShowAppIdClicked: () -> Unit,
    onToggleVipClicked: () -> Unit,
    onMenuClicked: () -> Unit
) {
    Scaffold(
        containerColor = PaperColor,
        bottomBar = {
            if (!uiState.isVipSubscribed && adView != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PaperColor)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(factory = { adView })
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            BrandHeader(
                isVip = uiState.isVipSubscribed,
                onToggleVipClicked = onToggleVipClicked,
                onMenuClicked = onMenuClicked
            )

            ConnectionCard(
                uiState = uiState,
                onConnectClicked = onConnectClicked,
                onDisconnectClicked = onDisconnectClicked
            )

            if (!uiState.isVipSubscribed) {
                VipBannerCard(onToggleVipClicked = onToggleVipClicked)
            }

            ServerLocationsSection(
                uiState = uiState,
                onProfileSelected = onProfileSelected
            )

            if (uiState.isCatalogConfigured) {
                ServerSyncSection(
                    uiState = uiState,
                    onRefreshCatalogClicked = onRefreshCatalogClicked,
                    onShowAppIdClicked = onShowAppIdClicked
                )
            }
        }
    }
}

@Composable
fun BrandHeader(
    isVip: Boolean,
    onToggleVipClicked: () -> Unit,
    onMenuClicked: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onMenuClicked() }
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_menu_burger),
                    contentDescription = "Menu",
                    modifier = Modifier.size(24.dp)
                )
            }
            Image(
                painter = painterResource(id = R.drawable.ic_multiverse),
                contentDescription = null,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = "Multiverse VPN",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor,
                letterSpacing = (-0.025).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isVip) Color(0xFFFFD700) else Color(0xFFFFF8E1),
            modifier = Modifier.clickable { onToggleVipClicked() }
        ) {
            Text(
                text = if (isVip) "👑 VIP Active" else "👑 Go VIP",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isVip) Color(0xFF3E2723) else Color(0xFFE65100),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun VipBannerCard(onToggleVipClicked: () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleVipClicked() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "👑 Upgrade to VIP — $3.99 / mo",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF5D4037)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Ad-Free • Unlimited High Speed • All Servers",
                    fontSize = 12.sp,
                    color = Color(0xFF795548)
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFFB300)
            ) {
                Text(
                    text = "Get VIP",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun ConnectionCard(
    uiState: VpnUiState,
    onConnectClicked: () -> Unit,
    onDisconnectClicked: () -> Unit
) {
    val state = uiState.connectionState
    val busy = isActiveState(state)
    val selected = uiState.selectedProfile
    val hasKey = uiState.profiles.any { it.profile == selected && it.hasKey }
    val error = "error" == state && (uiState.activeProfileId.isEmpty() || selected.id == uiState.activeProfileId)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            GlobeArtComposable(
                modifier = Modifier
                    .size(118.dp)
                    .align(Alignment.TopEnd)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(19.dp)
            ) {
                Text(
                    text = "VPN CONNECTION",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CaptionColor,
                    letterSpacing = 1.3.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                var headline = "Disconnected"
                if ("connected" == state) headline = "Connected"
                if ("connecting" == state) headline = "Connecting…"
                if ("disconnecting" == state) headline = "Disconnecting…"
                if (error) headline = "Connection failed"

                Text(
                    text = headline,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = (-0.03).sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = ProfileStore.label(androidx.compose.ui.platform.LocalContext.current, selected.id),
                    fontSize = 15.sp,
                    color = EndpointColor
                )

                Spacer(modifier = Modifier.height(4.dp))

                val isVip = uiState.isVipSubscribed
                val hasTime = uiState.isTimeValid
                val timeStatus = when {
                    isVip -> "👑 VIP Member · Unlimited Ad-Free Access"
                    hasTime -> "VPN Time: ${uiState.remainingTimeText}"
                    else -> "Access: Watch ad for 1 hr access"
                }
                Text(
                    text = timeStatus,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isVip || hasTime) MintColor else WarningColor
                )

                if (error && uiState.message.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.message,
                        fontSize = 14.sp,
                        color = WarningColor
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                var actionText = if (hasKey) {
                    if (isVip || hasTime) "Connect" else "Watch Ad to Connect (1 Hr)"
                } else {
                    "Add outline access key"
                }
                if (busy) actionText = if ("connecting" == state) "Cancel connection" else "Disconnect"

                Button(
                    onClick = {
                        if (busy) onDisconnectClicked() else onConnectClicked()
                    },
                    enabled = "disconnecting" != state,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintColor,
                        contentColor = InkColor
                    ),
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = actionText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun ServerLocationsSection(
    uiState: VpnUiState,
    onProfileSelected: (Profile) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Server locations",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = InkColor
        )
        Text(
            text = "Choose a server location to connect.",
            fontSize = 14.sp,
            color = MutedColor
        )

        Spacer(modifier = Modifier.height(4.dp))

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
        ) {
            Column {
                uiState.profiles.forEachIndexed { index, profileItem ->
                    if (index > 0) {
                        HorizontalDivider(color = LineColor, thickness = 1.dp)
                    }
                    ServerLocationItem(
                        itemState = profileItem,
                        connectionState = uiState.connectionState,
                        onProfileSelected = onProfileSelected
                    )
                }
            }
        }
    }
}

@Composable
fun ServerLocationItem(
    itemState: ProfileItemUiState,
    connectionState: String,
    onProfileSelected: (Profile) -> Unit
) {
    val chosen = itemState.isSelected
    val busy = isActiveState(connectionState)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .background(if (chosen) Color(0xFFEDF5E9) else Color.White)
            .clickable {
                if (!busy) {
                    onProfileSelected(itemState.profile)
                }
            }
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (chosen) Color(0xFFDFEBDB) else PaperColor),
            contentAlignment = Alignment.Center
        ) {
            Text(text = itemState.profile.flag, fontSize = 22.sp)
        }

        Spacer(modifier = Modifier.width(11.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = itemState.displayName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = InkColor
            )
            Text(
                text = "Key ready",
                fontSize = 12.sp,
                color = MutedColor
            )
        }

        Surface(
            shape = RoundedCornerShape(7.dp),
            color = if ("VIP" == itemState.profile.tier) Color(0xFFF6EED8) else Color(0xFFDEEDDD)
        ) {
            Text(
                text = itemState.profile.tier,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if ("VIP" == itemState.profile.tier) Color(0xFF6B551F) else Color(0xFF316442),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        val ping = itemState.pingMs
        val pingBg = if (ping < 50) Color(0xFFE8F5E9) else if (ping < 100) Color(0xFFF1F8E9) else Color(0xFFFFF3E0)
        val pingFg = if (ping < 50) Color(0xFF1B5E20) else if (ping < 100) Color(0xFF33691E) else Color(0xFFE65100)

        Surface(
            shape = RoundedCornerShape(7.dp),
            color = pingBg
        ) {
            Text(
                text = "📶 $ping ms",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = pingFg,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (chosen) InkColor else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            if (chosen) {
                Text(text = "✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ServerSyncSection(
    uiState: VpnUiState,
    onRefreshCatalogClicked: () -> Unit,
    onShowAppIdClicked: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Server sync",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = InkColor
            )

            val status = if (uiState.isSyncingCatalog) "Refreshing servers…" else uiState.catalogStatus
            if (status.isNotEmpty()) {
                Text(
                    text = status,
                    fontSize = 13.sp,
                    color = MutedColor
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRefreshCatalogClicked,
                    enabled = !uiState.isSyncingCatalog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEDF5E9),
                        contentColor = InkColor
                    ),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text(text = "Refresh", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }

                val uid = ServerCatalog.installationUserId(androidx.compose.ui.platform.LocalContext.current)
                OutlinedButton(
                    onClick = onShowAppIdClicked,
                    enabled = !uid.isNullOrEmpty(),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text(text = "Show app ID", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = InkColor)
                }
            }
        }
    }
}

private fun isActiveState(state: String?): Boolean {
    return "connecting" == state || "connected" == state || "disconnecting" == state
}
