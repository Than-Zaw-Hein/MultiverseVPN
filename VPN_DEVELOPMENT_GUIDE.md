# Android VPN App Development Guide

Comprehensive end-to-end roadmap for building an Android VPN application, including VPS setup, domain configuration, server backend, and Android client architecture.

---

## 1. System Architecture Overview

A complete VPN ecosystem consists of three main components:

```
┌─────────────────────────────────┐
│       Android Client App        │
│ (Jetpack Compose + VpnService)  │
└────────────────┬────────────────┘
                 │ Encrypted Tunnel
                 ▼
┌─────────────────────────────────┐       ┌──────────────────────────────┐
│      VPS (Server Node)          │ <──── │      Domain & DNS            │
│ (WireGuard / Xray / 3X-UI)      │       │ (Cloudflare / Let's Encrypt) │
└────────────────┬────────────────┘       └──────────────────────────────┘
                 │
                 ▼
           Public Internet
```

1. **Android Client**: Intercepts device network traffic via Android's `VpnService` API, encrypts packets, and sends them through the tunnel.
2. **VPS (Virtual Private Server)**: Decrypts traffic, forwards requests to destination servers, and routes replies back through the tunnel.
3. **Domain & DNS**: Resolves hostnames, provides SSL/TLS certificates for encrypted protocols (VLESS, Trojan, HTTPS), and facilitates CDN/reverse-proxying when bypassing strict firewalls.

---

## 2. Prerequisites & Purchases

### A. VPS (Virtual Private Server)
- **Recommended Providers**:
  - **Budget / General**: Hetzner (best value in Europe/US), DigitalOcean, Linode / Akamai, Vultr, OVHcloud.
  - **Optimized Routing for Asia / Strict Firewalls**: BandwagonHost (CN2 GIA), DMIT, LightNode.
- **Specifications Needed**:
  - **OS**: Ubuntu 22.04 LTS or 24.04 LTS (64-bit).
  - **Specs**: 1 vCPU, 1 GB RAM, 20 GB SSD is plenty for 100+ concurrent lightweight connections.
  - **Bandwidth**: 1 Gbps port, minimum 1–2 TB monthly transfer.
  - **Static Public IPv4 address** (and optional IPv6).

### B. Domain Name
- **Registrar**: Namecheap, Cloudflare Registrar, Porkbun, or Spaceship.
- **Domain Type**: Any low-cost TLD (`.com`, `.net`, `.org`, or cheap TLDs like `.xyz`, `.top`).
-   **DNS Management**: Free Cloudflare DNS (allows instant DNS propagation, SSL/TLS management, and proxy/CDN support).

---

## 3. Protocol Selection Guide

Choose your protocol based on your app's core objective:

| Protocol | Performance | Battery Efficiency | Firewall / DPI Bypass | Best For |
| :--- | :--- | :--- | :--- | :--- |
| **WireGuard** | ⚡ Extremely Fast | 🔋 Excellent | ❌ Poor (easily blocked by DPI) | Privacy, Gaming, Streaming in open networks |
| **Xray / VLESS (Reality / Vision)** | ⚡ Fast | 🔋 Good | 🛡️ Superior (mimics regular HTTPS/TLS) | Anti-censorship (Myanmar, Iran, China, Russia) |
| **Shadowsocks (2022)** | ⚡ Very Fast | 🔋 Good | ⚠️ Medium | Anti-censorship, simple setup |
| **OpenVPN** | 🐢 Moderate | 🪫 Heavy | ⚠️ Requires obfs4 plugin | Legacy corporate systems |

> **Recommendation for Modern Apps:**
> - If your target audience is in regions with network censorship, use **Xray / VLESS with Reality** or **Shadowsocks 2022**.
> - For general global privacy and speed, use **WireGuard**.

---

## 4. Step-by-Step Implementation

### Step 1: Domain & DNS Configuration
1. Register a domain (e.g., `multiversevpn.xyz`).
2. Point your domain's nameservers to **Cloudflare**.
3. In Cloudflare DNS, add an **A Record**:
   - **Type**: `A`
   - **Name**: `node1` (or `@` for root)
   - **IPv4 Address**: `<YOUR_VPS_IP>`
   - **Proxy Status**: *DNS Only* (Grey cloud) for WireGuard / Reality; *Proxied* (Orange cloud) only if using WebSocket + CDN.

---

### Step 2: VPS Setup & Hardening

1. **Connect via SSH**:
   ```bash
   ssh root@<YOUR_VPS_IP>
   ```

2. **Update system & enable BBR congestion control** (enhances throughput):
   ```bash
   apt update && apt upgrade -y
   echo "net.core.default_qdisc=fq" >> /etc/sysctl.conf
   echo "net.ipv4.tcp_congestion_control=bbr" >> /etc/sysctl.conf
   sysctl -p
   ```

3. **Deploy a Server Management Panel (Recommended: 3X-UI)**:
   3X-UI provides a web dashboard and REST API to generate VPN configurations (VLESS, VMess, Trojan, Shadowsocks, WireGuard):
   ```bash
   bash <(curl -Ls https://raw.githubusercontent.com/mhsanaei/3x-ui/master/install.sh)
   ```
   - Follow prompts to set port, username, and password.
   - Access the dashboard at `http://<YOUR_VPS_IP>:<PORT>`.
   - Add an inbound with **VLESS + Reality** or **WireGuard**.

---

### Step 3: Android App Architecture

#### Core Technologies
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose + Material 3
- **Architecture**: Clean Architecture / MVVM + MVI (StateFlow)
- **VPN Engine Options**:
  - **For WireGuard**: WireGuard Android SDK (`com.wireguard.android:tunnel`).
  - **For V2Ray / Xray / Shadowsocks**: Embed Go core compiled with Gomobile (`libv2ray` / `xray-core` + `tun2socks`).
  - **For Native Custom Protocols**: Android `android.net.VpnService` + Go/Rust `tun2socks` (e.g., [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel) or [sing-box](https://github.com/SagerNet/sing-box)).

#### Key App Modules
1. **`:app`**: UI, navigation, ViewModels, settings, server selection screen.
2. **`:core-vpn`**: Android `VpnService` lifecycle, notification management, network state monitoring, Kill Switch.
3. **`:core-tunnel`**: Native C/Go libraries (WireGuard / Xray-core / tun2socks) bridging TUN interface to the remote proxy.
4. **`:core-api`**: Remote server list fetching, ping/latency testing, user auth, dynamic config updates.

---

### Step 4: Core Android Components

#### 1. AndroidManifest.xml Requirements
```xml
<!-- Network & Foreground Service permissions -->
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

<application ...>
    <!-- VPN Service Declaration -->
    <service
        android:name=".vpn.MultiverseVpnService"
        android:permission="android.permission.BIND_VPN_SERVICE"
        android:foregroundServiceType="specialUse"
        android:exported="false">
        <intent-filter>
            <action android:name="android.net.VpnService" />
        </intent-filter>
    </service>
</application>
```

#### 2. Requesting User Consent to Start VPN
Android requires explicit user consent via system dialog:
```kotlin
val prepareIntent = VpnService.prepare(context)
if (prepareIntent != null) {
    // Show system permission prompt
    vpnPermissionLauncher.launch(prepareIntent)
} else {
    // Already permitted, start the VPN service
    startVpnService(context)
}
```

#### 3. Establishing the TUN Interface
```kotlin
class MultiverseVpnService : VpnService() {
    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
        
        vpnInterface = Builder()
            .setSession("MultiverseVPN")
            .addAddress("10.0.0.2", 24)
            .addDnsServer("1.1.1.1")
            .addDnsServer("8.8.8.8")
            .addRoute("0.0.0.0", 0) // Route all traffic through tunnel
            .setMtu(1500)
            .setBlocking(false)
            .establish()

        // Pass vpnInterface.fd to your native VPN engine (tun2socks / WireGuard / Xray)
        return START_STICKY
    }

    override fun onDestroy() {
        vpnInterface?.close()
        super.onDestroy()
    }
}
```

---

## 5. Development Roadmap & Milestones

- [ ] **Phase 1**: Acquire VPS and domain, configure Cloudflare DNS.
- [ ] **Phase 2**: Deploy VPN server (3X-UI or WireGuard) and test with standard client apps (v2rayNG, WireGuard).
- [ ] **Phase 3**: Initialize Android Studio project with Kotlin & Jetpack Compose.
- [ ] **Phase 4**: Integrate core VPN engine (e.g., `sing-box-lib` or WireGuard SDK).
- [ ] **Phase 5**: Build UI (Connect/Disconnect button, Server Switcher, Latency Ping, Data Transfer Stats).
- [ ] **Phase 6**: Advanced features (Split Tunneling, Kill Switch, Auto-reconnect, Quick Settings Tile).
- [ ] **Phase 7**: Security testing (DNS leaks, WebRTC leaks, IPv6 leaks) & Play Store submission.
