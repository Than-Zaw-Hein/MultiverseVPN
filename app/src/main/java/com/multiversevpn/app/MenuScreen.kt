package com.multiversevpn.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val MenuHeaderColor = Color(0xFF3F5A8E)
val ApplicationHeaderColor = Color(0xFF6E85A4)
val MenuItemTextColor = Color(0xFF2C3E50)
val MenuGreenButtonColor = Color(0xFF8CBE4B)
val MenuChevronColor = Color(0xFF88A855)

@Composable
fun MenuScreen(
    onBackClicked: () -> Unit,
    onRateAppClicked: () -> Unit,
    onShareAppClicked: () -> Unit,
    onDownloadFullVersionClicked: () -> Unit,
    onSettingsClicked: () -> Unit,
    onFaqSupportClicked: () -> Unit
) {
    BackHandler {
        onBackClicked()
    }

    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showTermsOfUseDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = PaperColor,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp, start = 8.dp, end = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = onBackClicked,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_back_arrow),
                        contentDescription = "Back",
                        tint = MenuHeaderColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Text(
                    text = "Menu",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = MenuHeaderColor
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Application",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = ApplicationHeaderColor
                )

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {

                        MenuItemRow(
                            iconResId = R.drawable.ic_star_rate,
                            label = "Rate the app",
                            onClick = onRateAppClicked
                        )

                        HorizontalDivider(color = LineColor, thickness = 1.dp)

                        MenuItemRow(
                            iconResId = R.drawable.ic_share_app,
                            label = "Share",
                            onClick = onShareAppClicked
                        )

                        HorizontalDivider(color = LineColor, thickness = 1.dp)

                        MenuItemRow(
                            iconResId = R.drawable.ic_about_info,
                            label = "About",
                            onClick = { showAboutDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showAboutDialog) {
        AboutDialog(
            onDismiss = { showAboutDialog = false },
            onPrivacyPolicyClicked = {
                showAboutDialog = false
                showPrivacyPolicyDialog = true
            },
            onTermsOfUseClicked = {
                showAboutDialog = false
                showTermsOfUseDialog = true
            }
        )
    }

    if (showPrivacyPolicyDialog) {
        PrivacyPolicyDialog(
            onDismiss = { showPrivacyPolicyDialog = false }
        )
    }

    if (showTermsOfUseDialog) {
        TermsOfUseDialog(
            onDismiss = { showTermsOfUseDialog = false }
        )
    }
}

@Composable
fun MenuItemRow(
    iconResId: Int,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = iconResId),
            contentDescription = label,
            tint = MenuItemTextColor,
            modifier = Modifier.size(22.dp)
        )

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = MenuItemTextColor,
            modifier = Modifier.weight(1f)
        )

        Icon(
            painter = painterResource(id = R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MenuChevronColor,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun AboutDialog(
    onDismiss: () -> Unit,
    onPrivacyPolicyClicked: () -> Unit,
    onTermsOfUseClicked: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_multiverse),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "About Multiverse VPN",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Version 0.1.0\nMultiverse VPN provides fast, secure, and private internet access worldwide.",
                    fontSize = 14.sp,
                    color = MutedColor
                )

                HorizontalDivider(color = LineColor, thickness = 1.dp)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PaperColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPrivacyPolicyClicked() }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🔒 Privacy Policy",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkColor,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = MenuChevronColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PaperColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTermsOfUseClicked() }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📜 Terms of Use",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkColor,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = MenuChevronColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.Bold, color = InkColor)
            }
        }
    )
}

@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Privacy Policy", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = InkColor)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "1. Strict No-Logs Policy\nMultiverse VPN does not track, record, or store your browsing activity, IP addresses, or DNS queries.\n\n" +
                            "2. Minimal Technical Data\nWe process only non-identifying operational metrics required to maintain stable server connections.\n\n" +
                            "3. Analytics & Ads\nThird-party services like Google AdMob & Firebase Analytics process anonymized usage data in compliance with their privacy guidelines.\n\n" +
                            "4. Security & Encryption\nAll traffic between your device and our servers is encrypted using industry-standard Outline / Shadowsocks protocols.",
                    fontSize = 14.sp,
                    color = MutedColor
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK", fontWeight = FontWeight.Bold, color = InkColor)
            }
        }
    )
}

@Composable
fun TermsOfUseDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Terms of Use", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = InkColor)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "1. Acceptance of Terms\nBy downloading or using Multiverse VPN, you agree to these Terms of Use and our Privacy Policy.\n\n" +
                            "2. Permitted Use\nYou agree to use the service for lawful purposes only. Illegal activities, hacking, software piracy, and distribution of harmful content are strictly prohibited.\n\n" +
                            "3. Disclaimer of Warranties\nThe service is provided on an 'AS IS' and 'AS AVAILABLE' basis without warranties of any kind.\n\n" +
                            "4. Service Updates\nWe reserve the right to modify or discontinue features, server locations, or subscription terms at any time.",
                    fontSize = 14.sp,
                    color = MutedColor
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK", fontWeight = FontWeight.Bold, color = InkColor)
            }
        }
    )
}
