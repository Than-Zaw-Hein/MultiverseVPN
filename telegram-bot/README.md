# MultiverseVPN Telegram VIP Bot

A complete production Telegram Bot for handling **MultiverseVPN VIP Subscriptions**, payment submissions (KBZPay, WavePay, Crypto), instant admin VIP approvals, and VIP Redeem Codes!

---

## 🌟 Key Features

1. **Direct App Linking (`/start vip_<APP_ID>`)**:
   - Opens directly from the Android App with the user's `USER_APP_ID` automatically linked.
2. **Interactive Plans & Payment Guide**:
   - Shows 1 Month, 3 Months, and 1 Year VIP plans with local payment details (KBZPay, WavePay, Crypto USDT).
3. **Admin VIP Activation Commands**:
   - `/grant <APP_ID> [days]` — Grants VIP access directly in Firestore (`vpnAccess/{APP_ID}`)!
   - `/revoke <APP_ID>` — Revokes VIP access.
   - `/check <APP_ID>` — Queries VIP status and expiration date.
4. **VIP Redeem Code Engine**:
   - `/gencode [days] [count]` — Generates unique redeem codes (e.g., `MV-VIP-98A7-30D`).
   - `/redeem <code> <APP_ID>` — Users redeem code to activate VIP instantly.

---

## 🚀 How to Setup and Run

### Step 1: Create a Telegram Bot via @BotFather
1. Open Telegram and search for `@BotFather`.
2. Send `/newbot`.
3. Give your bot a name (e.g., `MultiverseVPN VIP Bot`) and username (e.g., `MultiverseVPNBot`).
4. Copy the **HTTP API Bot Token** provided.

### Step 2: Configure Environment Variables
1. Navigate to the `telegram-bot` folder:
   ```bash
   cd telegram-bot
   ```
2. Create a `.env` file (or copy `.env.example`):
   ```bash
   cp .env.example .env
   ```
3. Edit `.env` and paste your Bot Token and Admin Telegram ID:
   ```env
   TELEGRAM_BOT_TOKEN=1234567890:ABCdefGhIJKlmNoPQRsTUVwxyZ
   ADMIN_TELEGRAM_ID=123456789
   FIREBASE_PROJECT_ID=multiversevpn-c8b5e
   ```

### Step 3: Install & Start Bot
```bash
npm install
npm start
```

---

## 📲 Android App Integration

To let users open the Telegram Bot directly from the Android App with 1 tap:
- Update your bot username in `MainActivity.kt`: `@MultiverseVPNBot`
- Tapping **"Open Telegram Bot"** in the app opens: `https://t.me/MultiverseVPNBot?start=vip_<APP_ID>`
