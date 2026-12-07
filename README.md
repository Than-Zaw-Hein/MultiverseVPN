# 🌌 MultiverseVPN — Android VPN & Ecosystem

MultiverseVPN is a complete, production-ready, open-architecture VPN ecosystem consisting of a **Jetpack Compose Android Client**, a **Cloud Firestore Database**, a **Web Admin Dashboard & Portal**, and **Two Automated Telegram Bots** for VIP subscriptions, payment verification, and redeem code management.

---

## 🏛️ System Architecture

```
┌─────────────────────────────────┐
│       Android Client App        │ ◄─── Deep Link (t.me/MultiverseVPN_bot)
│ (Jetpack Compose + VpnService)  │
└────────────────┬────────────────┘
                 │ Real-time Sync & Telemetry
                 ▼
┌─────────────────────────────────┐       ┌──────────────────────────────┐
│     Google Cloud Firestore      │ <───> │ Web Admin Dashboard          │
│ (servers, appConfig, vpnAccess) │       │ (http://localhost:8080)      │
└────────────────┬────────────────┘       └──────────────────────────────┘
                 │
                 ▲
┌────────────────┴────────────────┐       ┌──────────────────────────────┐
│ Main Telegram Bot               │       │ Support & Payment Bot        │
│ (@MultiverseVPN_bot)            │       │ (@MultiverseVPNAssist_bot)   │
└─────────────────────────────────┘       └──────────────────────────────┘
```

---

## 📁 Project Structure

* **`/app`** — Android Client App built with Jetpack Compose, Material 3, and Android `VpnService`.
* **`/web`** — Web Admin Dashboard & Portal (HTML, CSS, JavaScript, Firebase Web SDK).
* **`/telegram-bot`** — Main Telegram Bot (`@MultiverseVPN_bot`) handling VIP plans, pricing (8,000 MMK / $3.99 up to 65,000 MMK / $29.99), and redeem code generation.
* **`/support-bot`** — Payment Verification Bot (`@MultiverseVPNAssist_bot`) handling user payment screenshots with 1-click Admin approval buttons.

---

## 🌟 Key Features

1. **Android Client (`/app`)**:
   - Modern Material 3 Jetpack Compose UI with dark/light themes.
   - Real-time server catalog sync with Cloud Firestore.
   - Active user telemetry reporting (`userStats`: device model, OS version, session count, connected duration).
   - VIP Subscription & Redeem Code activation directly inside the app.
   - 1-tap redirect to Telegram Bot with App ID pre-linked (`t.me/MultiverseVPN_bot?start=vip_<APP_ID>`).

2. **Web Dashboard (`/web`)**:
   - Manage servers (`servers`), global config (`appConfig/global`), and user VIP access (`vpnAccess`).
   - Real-time Analytics & Usage dashboard (Total users, active today, total sessions, live connected time).
   - VIP Redeem Codes generator.
   - One-click Firestore database auto-seeder.

3. **Telegram Bots (`/telegram-bot` & `/support-bot`)**:
   - Automated payment processing and verification.
   - Admin instant approval (`/grant`), revocation (`/revoke`), and status checking (`/check`).
   - Redeem code generation (`/gencode`) and redemption (`/redeem`).
   - Payment screenshot verification with 1-click admin approval.

---

## 🚀 Getting Started

See [setup.md](file:///D:/Development/TZH%20Project/MultiverseVPN/setup.md) for detailed step-by-step installation and running instructions.
