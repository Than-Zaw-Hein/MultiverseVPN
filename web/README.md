# MultiverseVPN Web Application & Firestore Portal

A web application designed for **MultiverseVPN** to manage VPN server nodes, global app configuration, and user VIP access in Google Cloud Firestore.

---

## 🌟 Key Features

1. **VPN Servers Catalog (`servers` Collection)**
   - View, add, edit, toggle, or remove VPN server nodes.
   - Initial pre-configured nodes: `sg-free`, `sg-vip`, `sg-vip-2`, `jp-vip`, `us-vip`.
   - Real-time updates via Firebase Firestore listeners.
   - Copy access keys with 1 click.

2. **Global App Config (`appConfig/global`)**
   - Manage global `free_access_key`.
   - Toggle global `vip_enabled` flag.

3. **User VIP Subscriptions (`vpnAccess/{USER_APP_ID}`)**
   - Query user installation IDs to verify VIP status (`isVip: true/false`).
   - Grant or revoke VIP subscriptions directly.

4. **1-Click Firestore Auto-Seeder & Setup Guide**
   - Built-in visual auto-seeder to automatically populate all initial documents into Cloud Firestore.
   - Comprehensive step-by-step setup guide for Firebase Console.

---

## 🚀 How to Run Locally

Simply open `web/index.html` in any web browser (Chrome, Edge, Firefox, Safari) or serve using a static web server:

```bash
# Option A: Double-click index.html or open with browser

# Option B: Run with npx http-server
npx http-server web -p 8080
```

---

## ☁️ Deploying to Firebase Hosting

To host this web application on Firebase:

1. Initialize Firebase Hosting in the root project directory:
   ```bash
   npx firebase-tools init hosting
   ```
   - Select public directory: `web`
   - Configure as single-page app: `No`

2. Deploy:
   ```bash
   npx firebase-tools deploy --only hosting
   ```

Your web dashboard will be live at: `https://multiversevpn-c8b5e.web.app`

---

## 📁 Data Model Reference

### Collection: `servers`
- Document `sg-free`:
  - `name`: `"Singapore Free"`
  - `access_key`: `"ss://Y2hhY2hhMjAtaWV0Zi-..."`
  - `ping_ms`: `35`
  - `enabled`: `true`

### Collection: `appConfig`
- Document `global`:
  - `free_access_key`: `"ss://Y2hhY2hhMjAtaWV0Zi-..."`
  - `vip_enabled`: `true`

### Collection: `vpnAccess`
- Document `<USER_APP_ID>`:
  - `isVip`: `true`
