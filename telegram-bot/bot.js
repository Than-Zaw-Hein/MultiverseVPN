/**
 * MultiverseVPN - Telegram VIP Subscription & Management Bot
 *
 * Configured with Firebase Client SDK (Zero credential setup needed)
 * Project: multiversevpn-c8b5e
 */
const http = require('http');

const PORT = process.env.PORT || 3000;
http.createServer((req, res) => {
  res.writeHead(200, { 'Content-Type': 'text/plain' });
  res.end('MultiverseVPN Bot is running\n');
}).listen(PORT, '0.0.0.0', () => {
  console.log(`[SERVER] Health check listening on port ${PORT}`);
});


require('dotenv').config();
const TelegramBot = require('node-telegram-bot-api');
const { initializeApp } = require('firebase/app');
const {
    getFirestore,
    doc,
    setDoc,
    getDoc,
    updateDoc,
    writeBatch,
    serverTimestamp
} = require('firebase/firestore');

// Firebase Web SDK Configuration
const firebaseConfig = {
    apiKey: "AIzaSyALF-whQYjMNr9svSTfJkvzrS-9yxaEsoo",
    authDomain: "multiversevpn-c8b5e.firebaseapp.com",
    projectId: "multiversevpn-c8b5e",
    storageBucket: "multiversevpn-c8b5e.firebasestorage.app",
    messagingSenderId: "152632100816",
    appId: "1:152632100816:web:0675d2ede09abe48b3dbd5"
};

// 1. Initialize Firebase
const firebaseApp = initializeApp(firebaseConfig);
const db = getFirestore(firebaseApp);
console.log('[FIREBASE] Connected to Firestore project: multiversevpn-c8b5e');

// 2. Initialize Telegram Bot
const token = process.env.TELEGRAM_BOT_TOKEN;
if (!token) {
    console.error('[ERROR] TELEGRAM_BOT_TOKEN is missing in .env file!');
    process.exit(1);
}

const adminId = process.env.ADMIN_TELEGRAM_ID ? parseInt(process.env.ADMIN_TELEGRAM_ID, 10) : null;
const bot = new TelegramBot(token, { polling: true });

console.log('[BOT] MultiverseVPN Telegram Bot (@MultiverseVPN_bot) is online and ready...');

// User Session State Store
const userSessions = {};

// ==========================================================================
// User Commands & Deep Link Handlers
// ==========================================================================

// /start or /start vip_<APP_ID>
bot.onText(/\/start(?:\s+(.+))?/, async (msg, match) => {
    const chatId = msg.chat.id;
    const parameter = match[1] ? match[1].trim() : '';

    let appId = '';
    if (parameter.startsWith('vip_')) {
        appId = parameter.replace('vip_', '').trim();
    } else if (parameter) {
        appId = parameter;
    }

    if (appId) {
        userSessions[chatId] = { appId: appId };
    }

    const welcomeMessage = `
🌌 *Welcome to MultiverseVPN VIP Bot!* 🚀

Get unlimited high-speed access to all premium VIP server locations (Singapore VIP, Japan VIP, US VIP) with ZERO ad interruptions!

${appId ? `✅ *Your Linked App ID:* \`${appId}\`\n` : '📌 *Note:* Open your MultiverseVPN App ➔ Tap "Show App ID" ➔ Click "Open Telegram Bot" to automatically link your App ID.'}

👇 *Choose an option below to get started:*`;

    const inlineKeyboard = [
        [
            { text: '👑 VIP Plans & Pricing', callback_data: 'view_plans' },
            { text: '💳 Payment Methods', callback_data: 'view_payment' }
        ],
        [
            { text: '🔑 Check VIP Status', callback_data: 'check_status' },
            { text: '🎁 Redeem Code', callback_data: 'redeem_code' }
        ],
        [
            { text: '💬 Contact Admin / Support', url: 'https://t.me/MultiverseVPNAssist_bot' }
        ]
    ];

    bot.sendMessage(chatId, welcomeMessage, {
        parse_mode: 'Markdown',
        reply_markup: { inline_keyboard: inlineKeyboard }
    });
});

// /vip <APP_ID>
bot.onText(/\/vip(?:\s+(.+))?/, async (msg, match) => {
    const chatId = msg.chat.id;
    const appId = match[1] ? match[1].trim() : '';

    if (!appId) {
        bot.sendMessage(chatId, `⚠️ *Usage:* \`/vip <YOUR_APP_ID>\`\n\nExample: \`/vip dev-1fff931d2a2cfb02\``, { parse_mode: 'Markdown' });
        return;
    }

    userSessions[chatId] = { appId: appId };
    showPaymentMenu(chatId, appId);
});

// /redeem <code> [APP_ID]
bot.onText(/\/redeem(?:\s+(\S+))?(?:\s+(.+))?/, async (msg, match) => {
    const chatId = msg.chat.id;
    const code = match[1] ? match[1].trim().toUpperCase() : '';
    let appId = match[2] ? match[2].trim() : (userSessions[chatId] ? userSessions[chatId].appId : '');

    if (!code) {
        bot.sendMessage(chatId, `⚠️ *Usage:* \`/redeem <CODE> <YOUR_APP_ID>\`\n\nExample: \`/redeem MV-VIP-98A7-30D dev-1fff931d2a2cfb02\``, { parse_mode: 'Markdown' });
        return;
    }

    if (!appId) {
        bot.sendMessage(chatId, `Please send your *App ID* along with the redeem code:\n\`/redeem ${code} <YOUR_APP_ID>\``, { parse_mode: 'Markdown' });
        return;
    }

    bot.sendMessage(chatId, `🔄 Validating redeem code \`${code}\`...`, { parse_mode: 'Markdown' });

    try {
        const codeRef = doc(db, 'vipCodes', code);
        const codeSnap = await getDoc(codeRef);

        if (!codeSnap.exists()) {
            bot.sendMessage(chatId, `❌ *Invalid Code:* Code \`${code}\` does not exist.`, { parse_mode: 'Markdown' });
            return;
        }

        const codeData = codeSnap.data();
        if (codeData.used) {
            bot.sendMessage(chatId, `❌ *Code Already Used:* Code \`${code}\` was already redeemed.`, { parse_mode: 'Markdown' });
            return;
        }

        const days = codeData.days || 30;
        const now = new Date();
        const expiryDate = new Date(now.getTime() + days * 24 * 60 * 60 * 1000);

        // Update vpnAccess
        await setDoc(doc(db, 'vpnAccess', appId), {
            isVip: true,
            grantedAt: serverTimestamp(),
            expiryDate: expiryDate.toISOString(),
            grantedVia: 'RedeemCode',
            codeUsed: code
        }, { merge: true });

        // Update userStats
        await setDoc(doc(db, 'userStats', appId), {
            isVip: true
        }, { merge: true });

        // Mark code as used
        await updateDoc(codeRef, {
            used: true,
            usedBy: appId,
            usedAt: serverTimestamp()
        });

        const successText = `🎉 *VIP ACTIVATED SUCCESSFULLY!* 🎉\n\nApp ID: \`${appId}\`\n🗓️ *Duration:* ${days} Days\nValid until: ${expiryDate.toLocaleDateString()}\n\n🚀 Open your MultiverseVPN app and enjoy VIP access!`;
        bot.sendMessage(chatId, successText, { parse_mode: 'Markdown' });

    } catch (err) {
        console.error('Redeem error:', err);
        bot.sendMessage(chatId, `❌ Error redeeming code: ${err.message}`);
    }
});

// /check [APP_ID]
bot.onText(/\/check(?:\s+(.+))?/, async (msg, match) => {
    const chatId = msg.chat.id;
    let appId = match[1] ? match[1].trim() : (userSessions[chatId] ? userSessions[chatId].appId : '');

    if (!appId) {
        bot.sendMessage(chatId, `⚠️ *Usage:* \`/check <YOUR_APP_ID>\`\n\nExample: \`/check dev-1fff931d2a2cfb02\`\n\nOr open the app ➔ Tap "Show App ID" ➔ Click "Open Telegram Bot".`, { parse_mode: 'Markdown' });
        return;
    }

    try {
        const docSnap = await getDoc(doc(db, 'vpnAccess', appId));
        if (docSnap.exists() && docSnap.data().isVip) {
            const data = docSnap.data();
            const expiry = data.expiryDate ? new Date(data.expiryDate).toLocaleDateString() : 'Lifetime Unlimited';
            bot.sendMessage(chatId, `👑 *VIP Status:* ACTIVE ✅\nApp ID: \`${appId}\`\nExpires: ${expiry}`, { parse_mode: 'Markdown' });
        } else {
            bot.sendMessage(chatId, `ℹ️ *VIP Status:* FREE USER\nApp ID \`${appId}\` does not have active VIP subscription yet.`, { parse_mode: 'Markdown' });
        }
    } catch (e) {
        console.error('Check status error:', e);
        bot.sendMessage(chatId, `❌ Query Error: ${e.message}`);
    }
});

// ==========================================================================
// Admin Commands (/grant, /revoke, /gencode)
// ==========================================================================

// /grant <APP_ID> [days]
bot.onText(/\/grant(?:\s+(\S+))?(?:\s+(\d+))?/, async (msg, match) => {
    const chatId = msg.chat.id;
    if (adminId && chatId !== adminId) {
        bot.sendMessage(chatId, `⛔ Unauthorized: This command is reserved for Bot Admin.`);
        return;
    }

    const appId = match[1] ? match[1].trim() : '';
    const days = match[2] ? parseInt(match[2], 10) : 30;

    if (!appId) {
        bot.sendMessage(chatId, `⚠️ *Admin Usage:* \`/grant <APP_ID> [days]\`\n\nExample: \`/grant dev-1fff931d2a2cfb02 30\``, { parse_mode: 'Markdown' });
        return;
    }

    try {
        const expiryDate = new Date(Date.now() + days * 24 * 60 * 60 * 1000);

        await setDoc(doc(db, 'vpnAccess', appId), {
            isVip: true,
            grantedAt: serverTimestamp(),
            expiryDate: expiryDate.toISOString(),
            grantedByAdmin: chatId
        }, { merge: true });

        await setDoc(doc(db, 'userStats', appId), {
            isVip: true
        }, { merge: true });

        bot.sendMessage(chatId, `✅ *VIP Granted Successfully!*\n\nApp ID: \`${appId}\`\nDuration: ${days} Days\nValid Until: ${expiryDate.toLocaleDateString()}`, { parse_mode: 'Markdown' });

    } catch (e) {
        bot.sendMessage(chatId, `❌ Firestore Error: ${e.message}`);
    }
});

// /revoke <APP_ID>
bot.onText(/\/revoke(?:\s+(.+))?/, async (msg, match) => {
    const chatId = msg.chat.id;
    if (adminId && chatId !== adminId) {
        bot.sendMessage(chatId, `⛔ Unauthorized.`);
        return;
    }

    const appId = match[1] ? match[1].trim() : '';
    if (!appId) {
        bot.sendMessage(chatId, `⚠️ *Usage:* \`/revoke <APP_ID>\``, { parse_mode: 'Markdown' });
        return;
    }

    try {
        await setDoc(doc(db, 'vpnAccess', appId), { isVip: false }, { merge: true });
        await setDoc(doc(db, 'userStats', appId), { isVip: false }, { merge: true });
        bot.sendMessage(chatId, `🚫 VIP status revoked for App ID: \`${appId}\``, { parse_mode: 'Markdown' });
    } catch (e) {
        bot.sendMessage(chatId, `❌ Error: ${e.message}`);
    }
});

// /gencode [days] [count]
bot.onText(/\/gencode(?:\s+(\d+))?(?:\s+(\d+))?/, async (msg, match) => {
    const chatId = msg.chat.id;
    if (adminId && chatId !== adminId) {
        bot.sendMessage(chatId, `⛔ Unauthorized.`);
        return;
    }

    const days = match[1] ? parseInt(match[1], 10) : 30;
    const count = match[2] ? parseInt(match[2], 10) : 1;

    const generatedCodes = [];
    const batch = writeBatch(db);

    for (let i = 0; i < count; i++) {
        const randomPart = Math.random().toString(36).substring(2, 7).toUpperCase();
        const code = `MV-VIP-${randomPart}-${days}D`;
        generatedCodes.push(code);

        const ref = doc(db, 'vipCodes', code);
        batch.set(ref, {
            code: code,
            days: days,
            used: false,
            createdAt: serverTimestamp()
        });
    }

    await batch.commit();

    const resultText = `🎁 *Generated ${count} VIP Code(s) (${days} Days):*\n\n` +
        generatedCodes.map(c => `\`${c}\``).join('\n') +
        `\n\nUsers can redeem using: \`/redeem <code> <APP_ID>\``;

    bot.sendMessage(chatId, resultText, { parse_mode: 'Markdown' });
});

// ==========================================================================
// Callback Query Handlers (Buttons)
// ==========================================================================
bot.on('photo', async (msg) => {
    const chatId = msg.chat.id;
    if (adminId && chatId === adminId) return;

    const appId = userSessions[chatId] ? userSessions[chatId].appId : 'UNKNOWN_APP_ID';
    const photo = msg.photo[msg.photo.length - 1].file_id;

    if (!adminId) {
        bot.sendMessage(chatId, '⚠️ Admin ID not configured in bot.');
        return;
    }

    const caption = `📸 *New VIP Payment Receipt!*\n\n📱 *App ID:* \`${appId}\`\n👤 *User:* @${msg.from.username || msg.from.first_name}\n\n*Choose Duration to Approve:*`;

    const adminKeyboard = [
        [
            { text: '✅ 1 Month (30D)', callback_data: `approve_30_${appId}_${chatId}` },
            { text: '✅ 3 Months (90D)', callback_data: `approve_90_${appId}_${chatId}` }
        ],
        [
            { text: '✅ 1 Year (365D)', callback_data: `approve_365_${appId}_${chatId}` },
            { text: '❌ Decline', callback_data: `decline_${chatId}` }
        ]
    ];

    await bot.sendPhoto(adminId, photo, {
        caption: caption,
        parse_mode: 'Markdown',
        reply_markup: { inline_keyboard: adminKeyboard }
    });

    bot.sendMessage(chatId, '✅ *Receipt sent to admin!* Please wait for verification and approval.');
});

bot.on('callback_query', async (query) => {
    const chatId = query.message.chat.id;
    const data = query.data;

    try {
        await bot.answerCallbackQuery(query.id);

        if (data.startsWith('approve_')) {
            const parts = data.split('_');
            const days = parseInt(parts[1], 10);
            const appId = parts[2];
            const userChatId = parts[3] ? parseInt(parts[3], 10) : null;

            const expiryDate = new Date(Date.now() + days * 24 * 60 * 60 * 1000);
            await setDoc(doc(db, 'vpnAccess', appId), {
                isVip: true,
                grantedAt: serverTimestamp(),
                expiryDate: expiryDate.toISOString(),
                grantedVia: 'TelegramBot'
            }, { merge: true });

            await setDoc(doc(db, 'userStats', appId), { isVip: true }, { merge: true });

            if (userChatId) {
                await bot.sendMessage(userChatId, `🎉 *Payment Approved!* Your VIP subscription for *${days} Days* is now active! Open your app to enjoy unlimited access.`, { parse_mode: 'Markdown' });
            }
            await query.editMessageCaption({ caption: `✅ *APPROVED (${days} Days)* for App ID: \`${appId}\``, parse_mode: 'Markdown' });
        } else if (data.startsWith('decline_')) {
            const parts = data.split('_');
            const userChatId = parts[1] ? parseInt(parts[1], 10) : null;
            if (userChatId) {
                await bot.sendMessage(userChatId, '❌ Your VIP payment receipt was declined by admin. Please contact support.');
            }
            await query.editMessageCaption({ caption: '❌ *DECLINED*', parse_mode: 'Markdown' });
        } else if (data === 'view_plans') {
            const plansText = `
⭐ *MultiverseVPN VIP Subscription Plans:*

1️⃣ *1 Month VIP Pass* — 8,000 MMK / $3.99
2️⃣ *3 Months VIP Pass* — 19,000 MMK / $11.99
3️⃣ *1 Year VIP Pass* — 65,000 MMK / $29.99

✨ *VIP Benefits:*
• Access to all high-speed servers (Singapore VIP, Japan VIP, US VIP)
• Zero ads & unlimited connection time
• Priority bandwidth & low ping routing`;

            await bot.sendMessage(chatId, plansText, {
                parse_mode: 'Markdown',
                reply_markup: {
                    inline_keyboard: [
                        [{ text: '💳 Pay Now', callback_data: 'view_payment' }]
                    ]
                }
            });
        } else if (data === 'view_payment') {
            const appId = userSessions[chatId] ? userSessions[chatId].appId : '';
            await showPaymentMenu(chatId, appId);
        } else if (data === 'check_status') {
            const appId = userSessions[chatId] ? userSessions[chatId].appId : '';
            if (appId) {
                await bot.sendMessage(chatId, `/check ${appId}`);
            } else {
                await bot.sendMessage(chatId, `Please send your App ID using: \`/vip <YOUR_APP_ID>\``, { parse_mode: 'Markdown' });
            }
        } else if (data === 'redeem_code') {
            await bot.sendMessage(chatId, `🎁 To redeem a VIP code, send:\n\`/redeem <YOUR_CODE> <YOUR_APP_ID>\``, { parse_mode: 'Markdown' });
        }
    } catch (err) {
        console.error('Callback query error:', err);
    }
});

function showPaymentMenu(chatId, appId) {
    const paymentText = `
💳 Payment Methods for MultiverseVPN VIP:

${appId ? `📌 Target App ID: ${appId}\n` : '⚠️ App ID Status: Not linked yet. (Send /vip <YOUR_APP_ID> or open from app)\n'}
🇲🇲 Myanmar Payment Methods:
• KBZPay: 09784066458 (Name: Than Zaw Hein)
• WavePay: 09784066458 (Name: Than Zaw Hein)
• AYA Pay: 09784066458 (Name: Than Zaw Hein)

🌐 International / Crypto:
• USDT (TRC-20): TXxxYourUsdtAddressHerexxxxxxxx

📝 Instructions for Payment & Verification:
1. Send payment using any method above.
2. Send your Payment Screenshot to our Support Bot: @MultiverseVPNAssist_bot
3. Admin will activate your VIP instantly!
4. Check status anytime with command: /check ${appId || '<YOUR_APP_ID>'}`;

    const replyMarkup = appId ? {
        inline_keyboard: [
            [{ text: '📤 Send Screenshot to Support Bot', url: `https://t.me/MultiverseVPNAssist_bot?start=app_${appId}` }]
        ]
    } : undefined;

    bot.sendMessage(chatId, paymentText, {
        reply_markup: replyMarkup
    });
}
