# MultiverseVPN — Complete Setup & Deployment Guide

Welcome to the **MultiverseVPN** project documentation. This guide covers project architecture, Firebase Firestore setup, Android Jetpack Compose app configuration, Telegram Bot deployment, and VPS production hosting.

---

## 1. Project Architecture

MultiverseVPN is built with modern, production-grade architecture:
- **Android App (`:app`)**: Built with **Jetpack Compose**, **Material 3**, **MVVM Architecture** (`StateFlow`, `AndroidViewModel`), **Google Mobile Ads (Banner & Rewarded Ads for 1-hour access)**, **Firebase Analytics**, and **Cloud Firestore**.
- **Telegram Bots (`telegram-bot/`, `support-bot/`)**: Node.js bots using `node-telegram-bot-api` and Firebase Firestore for automated VIP subscriptions, redeem codes, and payment verification with 1-month, 3-month, and 12-month approval buttons.
- **Web Admin Portal (`web/`)**: HTML/JS dashboard for managing server catalogs, analytics, global app config, user VIP subscriptions, and redeem code generation.

---

## 2. Firebase & Cloud Firestore Setup

1. Go to the [Firebase Console](https://console.firebase.google.com/) and open your project (`multiversevpn-c8b5e`).
2. Go to **Build** ➔ **Firestore Database** and click **Create database**.
3. Create the following collections and documents:

### A. `appConfig` Collection
- **Document ID:** `global`
- **Fields:**
  - `free_access_key` (String): `ss://...` (Outline free server access key)
  - `vip_enabled` (Boolean): `true`
  - `telegram_bot_username` (String): `MultiverseVPN_bot`

### B. `servers` Collection
Add documents for each server location (e.g. `sg-free`, `sg-vip`, `jp-vip`, `us-vip`):
- **Fields per document:**
  - `name` (String): e.g., `Singapore VIP`
  - `access_key` (String): Outline `ss://...` key
  - `ping_ms` (Number): e.g., `22`
  - `enabled` (Boolean): `true`

### C. `vpnAccess` Collection
- **Document ID:** `<USER_APP_ID>` (Generated uniquely per device)
- **Fields:**
  - `isVip` (Boolean): `true`
  - `expiryDate` (String / ISO Timestamp)

---

## 3. Android App Development & Build

1. Open the project in **Android Studio**.
2. Place your `google-services.json` file in the `app/` directory.
3. Build and run debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```

---

## 4. Telegram Bots Setup & Local Testing

1. Navigate to bot folders and install dependencies:
   ```bash
   cd telegram-bot
   npm install

   cd ../support-bot
   npm install
   ```
2. Configure `.env` files in both `telegram-bot/` and `support-bot/`:
   ```env
   TELEGRAM_BOT_TOKEN=your_bot_token_here
   SUPPORT_BOT_TOKEN=your_support_bot_token_here
   ADMIN_TELEGRAM_ID=your_telegram_user_id
   ```
3. Run bots locally:
   ```bash
   # Telegram VIP Bot
   node telegram-bot/bot.js

   # Support Payment Bot
   node support-bot/bot.js
   ```

---

## 5. VPS Production Deployment (24/7 Hosting)

To run your bots and Web Admin Portal on an Ubuntu VPS:

1. **Install Node.js & PM2:**
   ```bash
   sudo apt update && sudo apt install nodejs npm git -y
   sudo npm install -g pm2 serve
   ```
2. **Clone Project on VPS:**
   ```bash
   git clone https://github.com/your-username/multiversevpn.git
   cd multiversevpn
   ```
3. **Start Services with PM2:**
   ```bash
   # Start Telegram VIP Bot
   cd telegram-bot && npm install && pm2 start bot.js --name "vip-bot"

   # Start Support Payment Bot
   cd ../support-bot && npm install && pm2 start bot.js --name "support-bot"

   # Start Web Admin Portal on port 8080
   cd ../web && pm2 start "serve -s . -l 8080" --name "admin-web"

   # Save & Setup Auto-Restart on Reboot
   pm2 save
   pm2 startup
   ```
