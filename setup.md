# 🛠️ MultiverseVPN — Complete Setup & Deployment Guide

This guide details how to set up, run, and deploy all components of the MultiverseVPN ecosystem.

---

## 📋 Prerequisites

1. **Android Studio** (Koala / Ladybug or newer) with Android SDK & Emulator.
2. **Node.js** (v18+ recommended) & npm.
3. **Python 3** (for running the local web server).
4. **Firebase Project** (`multiversevpn-c8b5e`) with Cloud Firestore enabled.

---

## 📱 1. Android App Setup

1. Open the project root folder in Android Studio (`D:\Development\TZH Project\MultiverseVPN`).
2. Ensure **`app/google-services.json`** is present in the `app/` module.
3. Build and run the app on an Android Emulator or physical device:
   ```bash
   ./gradlew app:assembleDebug
   ```
4. **App ID & Telegram Link**:
   - Tap **"Show App ID"** in the app to view your installation ID.
   - Tap **"Open Telegram Bot"** to test deep linking to `@MultiverseVPN_bot`.

---

## 🌐 2. Web Dashboard Setup

The web dashboard allows you to manage servers, view user analytics, and manage VIP subscriptions.

### **Run Locally:**
1. Open terminal in the project root.
2. Start the local static server:
   ```bash
   python -m http.server 8080 --directory web
   ```
3. Open your browser to 👉 **[http://localhost:8080](http://localhost:8080)**.

### **Deploy to Firebase Hosting:**
```bash
npx firebase-tools login
npx firebase-tools init hosting # Select 'web' as public directory
npx firebase-tools deploy --only hosting
```

---

## 🤖 3. Telegram Bots Setup

MultiverseVPN uses two Telegram bots:
1. **`@MultiverseVPN_bot`** (Main Subscription & Redeem Code Bot)
2. **`@MultiverseVPNAssist_bot`** (Payment Screenshot Verification Bot)

### **A. Main Bot (`/telegram-bot`)**
1. Navigate to the `telegram-bot` folder:
   ```bash
   cd telegram-bot
   ```
2. Check `.env` configuration:
   ```env
   TELEGRAM_BOT_TOKEN=9241122619:AAFeAEqLE9yC-Z4Mp0Ntp7baVpWwjitCKvA
   ADMIN_TELEGRAM_ID=1638479624
   FIREBASE_PROJECT_ID=multiversevpn-c8b5e
   ```
3. Install dependencies and start:
   ```bash
   npm install
   npm start
   ```

### **B. Support Bot (`/support-bot`)**
1. Navigate to the `support-bot` folder:
   ```bash
   cd support-bot
   ```
2. Check `.env` configuration:
   ```env
   SUPPORT_BOT_TOKEN=9106889250:AAG2QQi410YxyCIUG3yKDDiDlEWMeUBhyd0
   ADMIN_TELEGRAM_ID=1638479624
   ```
3. Install dependencies and start:
   ```bash
   npm install
   npm start
   ```

---

## 🧪 4. Testing the Full Workflow

1. **Server Catalog**: View servers in the Android app and Web Dashboard.
2. **Analytics**: Connect the VPN in the app for >1 minute and watch **Connected Time** update live on the Web Dashboard.
3. **Telegram Payment Flow**:
   - Open `@MultiverseVPN_bot` ➔ Send `/start`.
   - Tap **"💳 Payment Methods"** (Shows KBZPay / WavePay: `09784066458` / `Than Zaw Hein`).
   - Open `@MultiverseVPNAssist_bot` ➔ Send your App ID (`/app <APP_ID>`) ➔ Send a payment screenshot.
   - Admin receives the screenshot with **[Approve VIP]** buttons.
   - Clicking **[Approve VIP]** activates VIP in Firestore instantly!
4. **Redeem Codes**:
   - Generate codes in the Web Dashboard or via Telegram (`/gencode 30 1`).
   - Redeem inside the app via **"Go VIP ➔ Redeem VIP Code"**.
