/**
 * MultiverseVPN - Payment Verification & Support Bot (@MultiverseVPNAssist_bot)
 *
 * Users send payment screenshots + App ID.
 * Bot forwards to Admin with [Approve 30D / 90D / 365D] / [Reject] buttons.
 * Includes interactive FAQ & Troubleshooting center!
 */
const http = require('http');

const PORT = process.env.PORT || 3000;
http.createServer((req, res) => {
  res.writeHead(200, { 'Content-Type': 'text/plain' });
  res.end('MultiverseVPN Support Bot is running\n');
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

const firebaseApp = initializeApp(firebaseConfig);
const db = getFirestore(firebaseApp);
console.log('[FIREBASE] Support Bot connected to Firestore project: multiversevpn-c8b5e');

const token = process.env.SUPPORT_BOT_TOKEN;
const adminId = process.env.ADMIN_TELEGRAM_ID ? parseInt(process.env.ADMIN_TELEGRAM_ID, 10) : null;

if (!token) {
    console.error('[ERROR] SUPPORT_BOT_TOKEN is missing in .env file!');
    process.exit(1);
}

const bot = new TelegramBot(token, { polling: true });
console.log('[BOT] MultiverseVPN Support & Payment Bot is online...');

// Temporary session store
const userState = {};

// /start
bot.onText(/\/start(?:\s+(.+))?/, (msg, match) => {
    const chatId = msg.chat.id;
    const parameter = match[1] ? match[1].trim() : '';

    let appId = '';
    if (parameter.startsWith('app_') || parameter.startsWith('vip_') || parameter.startsWith('help_')) {
        appId = parameter.replace(/^(app_|vip_|help_)/, '').trim();
    } else if (parameter) {
        appId = parameter;
    }

    if (appId) {
        userState[chatId] = { appId: appId };
    }

    const text = `🤖 *MultiverseVPN Support & Payment Bot* 🛡️\n\n${appId ? `✅ *App ID Linked:* \`${appId}\`\n\n` : ''}Choose an option below or send your payment screenshot to verify VIP access:`;

    const inlineKeyboard = [
        [{ text: '❓ FAQ & Troubleshooting', callback_data: 'faq_menu' }],
        [{ text: '🔑 Check VIP Status', callback_data: 'check_status' }]
    ];

    bot.sendMessage(chatId, text, {
        parse_mode: 'Markdown',
        reply_markup: { inline_keyboard: inlineKeyboard }
    });
});

// /app <APP_ID>
bot.onText(/\/app(?:\s+(.+))?/, (msg, match) => {
    const chatId = msg.chat.id;
    const appId = match[1] ? match[1].trim() : '';

    if (!appId) {
        bot.sendMessage(chatId, `⚠️ *Usage:* \`/app <YOUR_APP_ID>\``, { parse_mode: 'Markdown' });
        return;
    }

    userState[chatId] = { appId: appId };
    bot.sendMessage(chatId, `✅ *App ID saved:* \`${appId}\`\n\n📸 Now send your **Payment Screenshot** so Admin can approve your VIP pass!`, { parse_mode: 'Markdown' });
});

// /faq command
bot.onText(/\/faq/, (msg) => {
    sendFaqMenu(msg.chat.id);
});

// /check [APP_ID]
bot.onText(/\/check(?:\s+(.+))?/, async (msg, match) => {
    const chatId = msg.chat.id;
    let appId = match[1] ? match[1].trim() : (userState[chatId] ? userState[chatId].appId : '');

    if (!appId) {
        bot.sendMessage(chatId, `⚠️ *Usage:* \`/check <YOUR_APP_ID>\`\n\nExample: \`/check dev-1fff931d2a2cfb02\``, { parse_mode: 'Markdown' });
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

function sendFaqMenu(chatId) {
    const text = `❓ *MultiverseVPN FAQ & Troubleshooting Center*\n\nSelect a question below to view step-by-step guidance:`;
    const keyboard = [
        [{ text: '🚀 How to connect to VPN?', callback_data: 'faq_connect' }],
        [{ text: '👑 How to buy & activate VIP?', callback_data: 'faq_vip' }],
        [{ text: '🎁 How to redeem a VIP Code?', callback_data: 'faq_redeem' }],
        [{ text: '📶 Connection slow or failing?', callback_data: 'faq_slow' }],
        [{ text: '🔒 Privacy & No-Logs Policy', callback_data: 'faq_privacy' }]
    ];
    bot.sendMessage(chatId, text, {
        parse_mode: 'Markdown',
        reply_markup: { inline_keyboard: keyboard }
    });
}

// Handle incoming photos (Payment Screenshots)
bot.on('photo', async (msg) => {
    const chatId = msg.chat.id;
    const state = userState[chatId];

    if (!state || !state.appId) {
        bot.sendMessage(chatId, `⚠️ Please send your **App ID** first using:\n\`/app <YOUR_APP_ID>\`\n\nThen send your payment screenshot again.`, { parse_mode: 'Markdown' });
        return;
    }

    const photoArray = msg.photo;
    const fileId = photoArray[photoArray.length - 1].file_id;
    const appId = state.appId;

    bot.sendMessage(chatId, `⏳ Payment screenshot received! Forwarding to Admin for verification...`, { parse_mode: 'Markdown' });

    if (adminId) {
        const caption = `📸 *New VIP Payment Proof Received!*\n\n👤 Telegram User: @${msg.from.username || msg.from.first_name} (\`${chatId}\`)\n📱 App ID: \`${appId}\`\n\n*Choose Duration to Approve:*`;

        const inlineKeyboard = [
            [
                { text: '✅ 1 Mo (30D)', callback_data: `approve_30_${appId}_${chatId}` },
                { text: '✅ 3 Mo (90D)', callback_data: `approve_90_${appId}_${chatId}` }
            ],
            [
                { text: '✅ 1 Yr (365D)', callback_data: `approve_365_${appId}_${chatId}` },
                { text: '❌ Reject', callback_data: `reject_${appId}_${chatId}` }
            ]
        ];

        bot.sendPhoto(adminId, fileId, {
            caption: caption,
            parse_mode: 'Markdown',
            reply_markup: { inline_keyboard: inlineKeyboard }
        }).catch(err => {
            console.error('Failed to forward photo to admin:', err);
        });
    } else {
        bot.sendMessage(chatId, `⚠️ Admin ID not configured in support bot.`);
    }
});

// Handle Callback Query Buttons (Admin Approvals & FAQ Navigation)
bot.on('callback_query', async (query) => {
    const chatId = query.message.chat.id;
    const data = query.data;

    try {
        await bot.answerCallbackQuery(query.id);

        if (data === 'faq_menu') {
            sendFaqMenu(chatId);
        } else if (data === 'check_status') {
            const appId = userState[chatId] ? userState[chatId].appId : '';
            if (appId) {
                bot.sendMessage(chatId, `/check ${appId}`);
            } else {
                bot.sendMessage(chatId, `Please set your App ID first using: \`/app <YOUR_APP_ID>\``, { parse_mode: 'Markdown' });
            }
        } else if (data === 'faq_connect') {
            const answer = `🚀 *How to Connect to MultiverseVPN:*\n\n1. Open the MultiverseVPN App on your Android device.\n2. Choose a server location from the list (e.g. Singapore or Japan VIP).\n3. Tap the **Connect** button.\n4. Grant Android VPN Permission if prompted.`;
            bot.sendMessage(chatId, answer, { parse_mode: 'Markdown', reply_markup: { inline_keyboard: [[{ text: '🔙 Back to FAQ', callback_data: 'faq_menu' }]] } });
        } else if (data === 'faq_vip') {
            const answer = `👑 *How to Buy & Activate VIP:*\n\n1. Open MultiverseVPN app ➔ Tap Menu ➔ Copy your App ID.\n2. Send payment via KBZPay, WavePay, or USDT.\n3. Send command: \`/app <YOUR_APP_ID>\` to this bot.\n4. Send your Payment Screenshot to this bot.\n5. Admin approves and VIP activates instantly!`;
            bot.sendMessage(chatId, answer, { parse_mode: 'Markdown', reply_markup: { inline_keyboard: [[{ text: '🔙 Back to FAQ', callback_data: 'faq_menu' }]] } });
        } else if (data === 'faq_redeem') {
            const answer = `🎁 *How to Redeem a VIP Code:*\n\n1. Copy your 16-character VIP code (e.g. MV-VIP-XXXX-30D).\n2. Send command: \`/redeem <CODE> <YOUR_APP_ID>\` to @MultiverseVPN_bot.\n3. Or open the app ➔ Tap Menu ➔ Redeem VIP Code ➔ Paste code.`;
            bot.sendMessage(chatId, answer, { parse_mode: 'Markdown', reply_markup: { inline_keyboard: [[{ text: '🔙 Back to FAQ', callback_data: 'faq_menu' }]] } });
        } else if (data === 'faq_slow') {
            const answer = `📶 *Connection Slow or Failing? Try These Steps:*\n\n1. Tap **Refresh** under Server Sync in the app to fetch the latest server keys.\n2. Switch to a lower ping server (e.g. Singapore VIP 2).\n3. Turn Airplane mode ON/OFF to reset your mobile data IP.\n4. Re-open the MultiverseVPN app and tap Connect.`;
            bot.sendMessage(chatId, answer, { parse_mode: 'Markdown', reply_markup: { inline_keyboard: [[{ text: '🔙 Back to FAQ', callback_data: 'faq_menu' }]] } });
        } else if (data === 'faq_privacy') {
            const answer = `🔒 *Privacy & Security Guarantee:*\n\nMultiverseVPN uses high-grade Outline/Shadowsocks encryption (AES-256 / ChaCha20-Poly1305).\n\nWe strictly follow a **No-Logs Policy**. We do NOT record, log, or store your browsing history, DNS queries, or online activity.`;
            bot.sendMessage(chatId, answer, { parse_mode: 'Markdown', reply_markup: { inline_keyboard: [[{ text: '🔙 Back to FAQ', callback_data: 'faq_menu' }]] } });
        } else if (data.startsWith('approve_') || data.startsWith('reject_')) {
            if (adminId && chatId !== adminId) {
                return;
            }

            const parts = data.split('_');
            const action = parts[0];

            if (action === 'approve') {
                const days = parseInt(parts[1], 10) || 30;
                const appId = parts[2];
                const userChatId = parseInt(parts[3], 10);

                const expiryDate = new Date(Date.now() + days * 24 * 60 * 60 * 1000);

                await setDoc(doc(db, 'vpnAccess', appId), {
                    isVip: true,
                    grantedAt: serverTimestamp(),
                    expiryDate: expiryDate.toISOString(),
                    grantedVia: 'TelegramSupportBot'
                }, { merge: true });

                await setDoc(doc(db, 'userStats', appId), {
                    isVip: true
                }, { merge: true });

                bot.sendMessage(userChatId, `🎉 *PAYMENT APPROVED!* 🎉\n\nYour VIP pass is now active for **${days} Days** (Valid until ${expiryDate.toLocaleDateString()})!\n\n🚀 Open your MultiverseVPN app and enjoy high-speed VIP servers.`, { parse_mode: 'Markdown' });

                bot.editMessageCaption(`✅ *APPROVED BY ADMIN (${days} Days)*\n\nApp ID: \`${appId}\`\nUser Chat ID: \`${userChatId}\``, {
                    chat_id: chatId,
                    message_id: query.message.message_id,
                    parse_mode: 'Markdown'
                });
            } else if (action === 'reject') {
                const appId = parts[1];
                const userChatId = parseInt(parts[2], 10);

                bot.sendMessage(userChatId, `❌ *Payment Rejected*\n\nYour payment screenshot could not be verified. Please check your transaction ID or contact support.`, { parse_mode: 'Markdown' });

                bot.editMessageCaption(`❌ *REJECTED BY ADMIN*\n\nApp ID: \`${appId}\`\nUser Chat ID: \`${userChatId}\``, {
                    chat_id: chatId,
                    message_id: query.message.message_id,
                    parse_mode: 'Markdown'
                });
            }
        }
    } catch (err) {
        console.error('Support bot callback query error:', err);
    }
});
