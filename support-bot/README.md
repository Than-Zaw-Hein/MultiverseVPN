# MultiverseVPN Support & Payment Verification Bot (`@MultiverseVPNAssist_bot`)

Allows users to send payment screenshots (KBZPay, WavePay, USDT) along with their App ID. The bot forwards the screenshot directly to the Admin with **[Approve VIP]** and **[Reject]** buttons. Clicking **[Approve VIP]** updates Firestore instantly!

---

## 🚀 Setup Guide

1. **Create Bot via @BotFather**:
   - Message `@BotFather` on Telegram ➔ Send `/newbot`.
   - Name: `MultiverseVPN Payment Support`
   - Username: `MultiverseVPNAssist_bot` *(Telegram requires bots to end with `bot`)*.
   - Copy the HTTP API Token.

2. **Configure `.env`**:
   - Create a `.env` file in `support-bot/`:
     ```env
     SUPPORT_BOT_TOKEN=YOUR_NEW_BOT_TOKEN_HERE
     ADMIN_TELEGRAM_ID=1638479624
     ```

3. **Install & Run**:
   ```bash
   cd support-bot
   npm install
   npm start
   ```
