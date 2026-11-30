// ==========================================================================
// MultiverseVPN Web Application & Firestore Controller
// ==========================================================================

import { initializeApp } from "https://www.gstatic.com/firebasejs/10.12.2/firebase-app.js";
import {
    initializeFirestore,
    persistentLocalCache,
    persistentSingleTabManager,
    collection,
    doc,
    setDoc,
    getDoc,
    onSnapshot,
    deleteDoc
} from "https://www.gstatic.com/firebasejs/10.12.2/firebase-firestore.js";

// Firebase Web SDK Configuration for Project: multiversevpn-c8b5e
const firebaseConfig = {
    apiKey: "AIzaSyALF-whQYjMNr9svSTfJkvzrS-9yxaEsoo",
    authDomain: "multiversevpn-c8b5e.firebaseapp.com",
    projectId: "multiversevpn-c8b5e",
    storageBucket: "multiversevpn-c8b5e.firebasestorage.app",
    messagingSenderId: "152632100816",
    appId: "1:152632100816:web:0675d2ede09abe48b3dbd5",
    measurementId: "G-ZYS1M16D67"
};

// Initial Seed Data as defined in project instructions
const DEFAULT_SERVERS = [
    {
        id: "sg-free",
        name: "Singapore Free",
        access_key: "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTp4eDZYRHFGbDZmYlVFWWpIeVljTFda@ne.vsl.qzz.io:443/?outline=1",
        ping_ms: 35,
        enabled: true
    },
    {
        id: "sg-vip",
        name: "Singapore VIP",
        access_key: "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTp4eDZYRHFGbDZmYlVFWWpIeVljTFda@ne.vsl.qzz.io:443/?outline=1",
        ping_ms: 22,
        enabled: true
    },
    {
        id: "sg-vip-2",
        name: "Singapore VIP 2",
        access_key: "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTptaDJVaHJGaTR2WUtvYzB0bEJxUTAy@sg.vsl.qzz.io:443/?outline=1",
        ping_ms: 25,
        enabled: true
    },
    {
        id: "jp-vip",
        name: "Japan VIP",
        access_key: "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTpmVFNpUzZqZThVVzViZW91YUU1cmwz@66.245.219.89:17897/?outline=1",
        ping_ms: 68,
        enabled: true
    },
    {
        id: "us-vip",
        name: "United States VIP",
        access_key: "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTprcmkyeGpYdTQwaVlmUGhqZU1UTlYw@ygn.vsl.qzz.io:443/?outline=1",
        ping_ms: 140,
        enabled: true
    }
];

const DEFAULT_GLOBAL_CONFIG = {
    free_access_key: "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTp4eDZYRHFGbDZmYlVFWWpIeVljTFda@ne.vsl.qzz.io:443/?outline=1",
    vip_enabled: true
};

// Global App State
let app = null;
let db = null;
let localServers = [...DEFAULT_SERVERS];
let isFirestoreConnected = false;
let connectionTimer = null;

// ==========================================================================
// Application Initialization
// ==========================================================================
document.addEventListener("DOMContentLoaded", () => {
    setupTabNavigation();

    // 1. Immediately render initial server list so the UI NEVER gets stuck loading
    renderServers(localServers);
    populateDefaultConfigInputs();

    // 2. Initialize Firebase and Firestore listeners with connection timeout
    initFirebase();
});

function populateDefaultConfigInputs() {
    const keyInput = document.getElementById("configFreeKey");
    if (keyInput && !keyInput.value) {
        keyInput.value = DEFAULT_GLOBAL_CONFIG.free_access_key;
    }
}

function initFirebase() {
    try {
        app = initializeApp(firebaseConfig);

        // Use long polling for robust compatibility across file:// protocol and restrictive proxies
        db = initializeFirestore(app, {
            experimentalForceLongPolling: true
        });

        updateStatusPill("connecting", "Connecting to Firestore...");

        // 3. Fallback connection timer (3 seconds max before switching to local/demo mode if DB isn't created yet)
        connectionTimer = setTimeout(() => {
            if (!isFirestoreConnected) {
                enableLocalFallbackMode("Firestore Database pending creation in console, or running from local file.");
            }
        }, 3000);

        // Listen to live updates from servers collection
        subscribeToServers();
        subscribeToGlobalConfig();
        subscribeToVipUsers();
        subscribeToUserStats();
        subscribeToVipCodes();
    } catch (err) {
        console.warn("Firebase initialization warning (using local mode):", err);
        enableLocalFallbackMode("Firebase initialization pending console database setup.");
    }
}

// ==========================================================================
// Firestore Realtime Listeners & CRUD
// ==========================================================================
function subscribeToServers() {
    try {
        const serversCol = collection(db, "servers");
        onSnapshot(serversCol, (snapshot) => {
            if (connectionTimer) clearTimeout(connectionTimer);
            isFirestoreConnected = true;
            updateStatusPill("online", "Connected to Firestore");
            hideNoticeBanner();

            const servers = [];
            snapshot.forEach((docSnap) => {
                servers.push({
                    id: docSnap.id,
                    ...docSnap.data()
                });
            });

            if (servers.length === 0) {
                // Database created but empty
                localServers = [...DEFAULT_SERVERS];
                renderServers(localServers);
            } else {
                localServers = servers;
                renderServers(servers);
            }
        }, (error) => {
            console.error("Firestore snapshot error:", error);
            if (connectionTimer) clearTimeout(connectionTimer);
            enableLocalFallbackMode(error.message);
        });
    } catch (e) {
        if (connectionTimer) clearTimeout(connectionTimer);
        enableLocalFallbackMode(e.message);
    }
}

function subscribeToGlobalConfig() {
    try {
        const configRef = doc(db, "appConfig", "global");
        onSnapshot(configRef, (docSnap) => {
            if (docSnap.exists()) {
                const data = docSnap.data();
                document.getElementById("configFreeKey").value = data.free_access_key || "";
                document.getElementById("configVipEnabled").checked = data.vip_enabled !== false;
            }
        }, () => {});
    } catch (e) {
        document.getElementById("configFreeKey").value = DEFAULT_GLOBAL_CONFIG.free_access_key;
        document.getElementById("configVipEnabled").checked = DEFAULT_GLOBAL_CONFIG.vip_enabled;
    }
}

function subscribeToVipUsers() {
    try {
        const vpnAccessCol = collection(db, "vpnAccess");
        onSnapshot(vpnAccessCol, (snapshot) => {
            const tableBody = document.getElementById("vipUsersTableBody");
            if (!tableBody) return;

            if (snapshot.empty) {
                tableBody.innerHTML = `
                    <tr>
                        <td colspan="4" class="table-empty">
                            <i class="fa-solid fa-folder-open"></i>
                            <p>No user subscriptions found in <code>vpnAccess</code> collection yet.</p>
                        </td>
                    </tr>`;
                return;
            }

            let html = "";
            const now = new Date();

            snapshot.forEach((docSnap) => {
                const appId = docSnap.id;
                const data = docSnap.data();
                let isVip = data.isVip === true;
                const expiryDateStr = data.expiryDate;

                let expiryDisplay = "Permanent / Lifetime";
                if (expiryDateStr) {
                    const expiryDate = new Date(expiryDateStr);
                    const isExpired = now > expiryDate;
                    const dateFormatted = expiryDate.toLocaleDateString() + " " + expiryDate.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });

                    if (isExpired) {
                        isVip = false; // Show expired status in web UI as well
                        expiryDisplay = `<span style="color: #ef4444; font-weight: 600;">Expired (${dateFormatted})</span>`;
                    } else {
                        expiryDisplay = `<span style="color: #34d399; font-weight: 600;">${dateFormatted}</span>`;
                    }
                } else if (!isVip) {
                    expiryDisplay = "N/A (Free)";
                }

                html += `
                    <tr>
                        <td><code class="code-font">${escapeHtml(appId)}</code></td>
                        <td>
                            <span class="badge ${isVip ? 'vip' : 'free'}">
                                ${isVip ? 'ACTIVE VIP' : 'EXPIRED / FREE'}
                            </span>
                        </td>
                        <td>${expiryDisplay}</td>
                        <td>
                            <button class="btn btn-sm secondary" onclick="toggleVipStatus('${escapeJsString(appId)}', ${!isVip})">
                                <i class="fa-solid fa-sync"></i> Toggle Status
                            </button>
                            <button class="btn btn-sm danger-btn" onclick="deleteVipUser('${escapeJsString(appId)}')">
                                <i class="fa-solid fa-trash"></i> Delete
                            </button>
                        </td>
                    </tr>`;
            });
            tableBody.innerHTML = html;
        }, () => {});
    } catch (e) {
        console.warn("VIP users snapshot fallback:", e);
    }
}

function subscribeToVipCodes() {
    try {
        const vipCodesCol = collection(db, "vipCodes");
        onSnapshot(vipCodesCol, (snapshot) => {
            const tableBody = document.getElementById("vipCodesTableBody");
            if (!tableBody) return;

            if (snapshot.empty) {
                tableBody.innerHTML = `
                    <tr>
                        <td colspan="5" class="table-empty">
                            <i class="fa-solid fa-ticket"></i>
                            <p>No redeem codes generated yet.</p>
                        </td>
                    </tr>`;
                return;
            }

            let html = "";
            snapshot.forEach((docSnap) => {
                const code = docSnap.id;
                const data = docSnap.data();
                const used = data.used === true;
                const days = data.days || 30;
                const usedBy = data.usedBy || "-";

                html += `
                    <tr>
                        <td><code class="code-font">${escapeHtml(code)}</code></td>
                        <td>${days} Days</td>
                        <td>
                            <span class="badge ${used ? 'free' : 'vip'}">
                                ${used ? 'USED' : 'AVAILABLE'}
                            </span>
                        </td>
                        <td><code class="code-font">${escapeHtml(usedBy)}</code></td>
                        <td>
                            <button class="btn btn-sm secondary" onclick="copyText('${escapeJsString(code)}')">
                                <i class="fa-solid fa-copy"></i> Copy
                            </button>
                            <button class="btn btn-sm danger-btn" onclick="deleteVipCode('${escapeJsString(code)}')">
                                <i class="fa-solid fa-trash"></i>
                            </button>
                        </td>
                    </tr>`;
            });

            tableBody.innerHTML = html;
        }, () => {});
    } catch (e) {
        console.warn("VIP codes snapshot error:", e);
    }
}

window.generateVipCodeWeb = async function() {
    const days = parseInt(document.getElementById("codeDaysInput").value, 10) || 30;
    const randomPart = Math.random().toString(36).substring(2, 7).toUpperCase();
    const code = `MV-VIP-${randomPart}-${days}D`;

    const codeData = {
        code: code,
        days: days,
        used: false,
        createdAt: new Date()
    };

    if (isFirestoreConnected && db) {
        try {
            await setDoc(doc(db, "vipCodes", code), codeData);
            showToast(`Redeem Code '${code}' generated!`, "success");
        } catch (e) {
            showToast("Error generating code: " + e.message, "error");
        }
    } else {
        showToast(`Code '${code}' created locally.`, "info");
    }
};

window.deleteVipCode = async function(code) {
    if (!confirm(`Delete code '${code}'?`)) return;
    if (isFirestoreConnected && db) {
        try {
            await deleteDoc(doc(db, "vipCodes", code));
            showToast(`Code '${code}' deleted.`, "success");
        } catch (e) {
            showToast("Error deleting code: " + e.message, "error");
        }
    }
};

function subscribeToUserStats() {
    try {
        const userStatsCol = collection(db, "userStats");
        onSnapshot(userStatsCol, (snapshot) => {
            const tableBody = document.getElementById("userStatsTableBody");
            if (!tableBody) return;

            if (snapshot.empty) {
                tableBody.innerHTML = `
                    <tr>
                        <td colspan="6" class="table-empty">
                            <i class="fa-solid fa-users-slash"></i>
                            <p>No user activity recorded in <code>userStats</code> collection yet.</p>
                        </td>
                    </tr>`;

                const elTotalUsers = document.getElementById("statTotalUsers");
                const elActive24h = document.getElementById("statActive24h");
                const elTotalSessions = document.getElementById("statTotalSessions");
                const elTotalDuration = document.getElementById("statTotalDuration");

                if (elTotalUsers) elTotalUsers.innerText = "0";
                if (elActive24h) elActive24h.innerText = "0";
                if (elTotalSessions) elTotalSessions.innerText = "0";
                if (elTotalDuration) elTotalDuration.innerText = "0m";
                return;
            }

            let totalUsers = 0;
            let active24hCount = 0;
            let totalSessionsSum = 0;
            let totalDurationSumSeconds = 0;
            const now = Date.now();
            const oneDayMs = 24 * 60 * 60 * 1000;

            let html = "";
            snapshot.forEach((docSnap) => {
                totalUsers++;
                const uid = docSnap.id;
                const data = docSnap.data();

                const device = data.deviceModel ? `${data.deviceModel} (${data.androidVersion || 'Android'})` : "Android Device";
                const isVip = data.isVip === true;
                const sessions = data.totalConnections || 1;
                const durationSec = data.totalDurationSeconds || 0;

                totalSessionsSum += sessions;
                totalDurationSumSeconds += durationSec;

                // Time calculations
                let lastActiveTime = data.lastActive ? (data.lastActive.seconds ? data.lastActive.seconds * 1000 : new Date(data.lastActive).getTime()) : now;
                const diffMs = now - lastActiveTime;

                if (diffMs <= oneDayMs) {
                    active24hCount++;
                }

                let timeAgoStr = "Just now";
                if (diffMs < 60000) {
                    timeAgoStr = '<span class="badge ping">Online Now</span>';
                } else if (diffMs < 3600000) {
                    timeAgoStr = `${Math.floor(diffMs / 60000)} mins ago`;
                } else if (diffMs < oneDayMs) {
                    timeAgoStr = `${Math.floor(diffMs / 3600000)} hours ago`;
                } else {
                    timeAgoStr = `${Math.floor(diffMs / oneDayMs)} days ago`;
                }

                html += `
                    <tr>
                        <td><code class="code-font">${escapeHtml(uid)}</code></td>
                        <td>${escapeHtml(device)}</td>
                        <td>
                            <span class="badge ${isVip ? 'vip' : 'free'}">
                                ${isVip ? 'VIP USER' : 'FREE USER'}
                            </span>
                        </td>
                        <td>${sessions} sessions</td>
                        <td>${formatDuration(durationSec)}</td>
                        <td>${timeAgoStr}</td>
                    </tr>`;
            });

            tableBody.innerHTML = html;

            // Update KPI counters
            const elTotalUsers = document.getElementById("statTotalUsers");
            const elActive24h = document.getElementById("statActive24h");
            const elTotalSessions = document.getElementById("statTotalSessions");
            const elTotalDuration = document.getElementById("statTotalDuration");

            if (elTotalUsers) elTotalUsers.innerText = totalUsers;
            if (elActive24h) elActive24h.innerText = active24hCount;
            if (elTotalSessions) elTotalSessions.innerText = totalSessionsSum;
            if (elTotalDuration) elTotalDuration.innerText = formatDuration(totalDurationSumSeconds);
        }, (err) => {
            console.warn("userStats snapshot fallback:", err);
        });
    } catch (e) {
        console.warn("User stats error:", e);
    }
}

function formatDuration(seconds) {
    if (!seconds || seconds <= 0) return "0m";
    const hrs = Math.floor(seconds / 3600);
    const mins = Math.floor((seconds % 3600) / 60);
    if (hrs > 0) return `${hrs}h ${mins}m`;
    return `${mins}m`;
}

function enableLocalFallbackMode(reasonMessage) {
    isFirestoreConnected = false;
    updateStatusPill("offline", "Console Setup Required");
    showNoticeBanner("Cloud Firestore database needs to be created in Firebase Console.", reasonMessage);
    renderServers(localServers);
}

// ==========================================================================
// UI Rendering Functions
// ==========================================================================
function renderServers(servers) {
    const grid = document.getElementById("serversGrid");
    if (!grid) return;

    if (!servers || servers.length === 0) {
        grid.innerHTML = `
            <div class="loading-state">
                <i class="fa-solid fa-ghost"></i>
                <p>No servers found in catalog. Use "Add New Server" or run the "Database Auto-Seeder".</p>
            </div>`;
        return;
    }

    grid.innerHTML = servers.map(server => {
        const isVip = server.id.includes("vip") || (server.name && server.name.toLowerCase().includes("vip"));
        const isEnabled = server.enabled !== false;
        const ping = server.ping_ms || 50;

        return `
            <div class="server-card ${!isEnabled ? 'disabled-card' : ''}" id="card-${server.id}">
                <div class="server-card-header">
                    <div class="server-info">
                        <h3>${escapeHtml(server.name)}</h3>
                        <span class="server-doc-id">ID: ${escapeHtml(server.id)}</span>
                    </div>
                    <div class="badge-group">
                        <span class="badge ${isVip ? 'vip' : 'free'}">${isVip ? 'VIP' : 'FREE'}</span>
                        <span class="badge ping"><i class="fa-solid fa-bolt"></i> ${ping}ms</span>
                    </div>
                </div>

                <div class="key-box">${escapeHtml(server.access_key || "No key configured")}</div>

                <div class="server-card-footer">
                    <div class="action-btns">
                        <button class="btn btn-sm secondary" onclick="copyText('${escapeJsString(server.access_key)}')">
                            <i class="fa-solid fa-copy"></i> Copy Key
                        </button>
                        <button class="btn btn-sm secondary" onclick="openEditServerModal('${escapeJsString(server.id)}')">
                            <i class="fa-solid fa-pen"></i> Edit
                        </button>
                        <button class="btn btn-sm danger-btn" onclick="deleteServer('${escapeJsString(server.id)}')">
                            <i class="fa-solid fa-trash"></i>
                        </button>
                    </div>
                    <label class="switch" title="Toggle Enabled">
                        <input type="checkbox" ${isEnabled ? 'checked' : ''} onchange="toggleServerEnabled('${escapeJsString(server.id)}', this.checked)">
                        <span class="slider round"></span>
                    </label>
                </div>
            </div>`;
    }).join("");
}

// ==========================================================================
// Server CRUD Actions
// ==========================================================================
window.openAddServerModal = function() {
    document.getElementById("modalTitle").innerHTML = `<i class="fa-solid fa-server"></i> Add New Server`;
    document.getElementById("serverDocId").value = "";
    document.getElementById("serverDocIdInput").disabled = false;
    document.getElementById("serverDocIdInput").value = "";
    document.getElementById("serverNameInput").value = "";
    document.getElementById("serverAccessKeyInput").value = "";
    document.getElementById("serverPingInput").value = "30";
    document.getElementById("serverEnabledInput").checked = true;
    showModal("serverModal");
};

window.openEditServerModal = function(docId) {
    const server = localServers.find(s => s.id === docId);
    if (!server) return;

    document.getElementById("modalTitle").innerHTML = `<i class="fa-solid fa-pen"></i> Edit Server (${docId})`;
    document.getElementById("serverDocId").value = server.id;
    document.getElementById("serverDocIdInput").value = server.id;
    document.getElementById("serverDocIdInput").disabled = true;
    document.getElementById("serverNameInput").value = server.name;
    document.getElementById("serverAccessKeyInput").value = server.access_key;
    document.getElementById("serverPingInput").value = server.ping_ms || 50;
    document.getElementById("serverEnabledInput").checked = server.enabled !== false;
    showModal("serverModal");
};

window.handleServerSubmit = async function(event) {
    event.preventDefault();
    const docId = document.getElementById("serverDocId").value || document.getElementById("serverDocIdInput").value.trim();
    const name = document.getElementById("serverNameInput").value.trim();
    const accessKey = document.getElementById("serverAccessKeyInput").value.trim();
    const pingMs = parseInt(document.getElementById("serverPingInput").value, 10) || 30;
    const enabled = document.getElementById("serverEnabledInput").checked;

    if (!docId || !name || !accessKey) {
        showToast("Please fill in all required fields.", "error");
        return;
    }

    const serverData = {
        name: name,
        access_key: accessKey,
        ping_ms: pingMs,
        enabled: enabled
    };

    if (isFirestoreConnected && db) {
        try {
            await setDoc(doc(db, "servers", docId), serverData);
            showToast(`Server '${docId}' saved to Firestore successfully!`, "success");
        } catch (e) {
            console.error("Firestore write error:", e);
            showToast("Failed to save to Firestore: " + e.message, "error");
        }
    } else {
        // Local mode update
        const index = localServers.findIndex(s => s.id === docId);
        if (index >= 0) {
            localServers[index] = { id: docId, ...serverData };
        } else {
            localServers.push({ id: docId, ...serverData });
        }
        renderServers(localServers);
        showToast(`Server '${docId}' updated in local state.`, "info");
    }

    closeModal("serverModal");
};

window.toggleServerEnabled = async function(docId, enabled) {
    if (isFirestoreConnected && db) {
        try {
            await setDoc(doc(db, "servers", docId), { enabled: enabled }, { merge: true });
            showToast(`Server '${docId}' ${enabled ? 'enabled' : 'disabled'}.`, "success");
        } catch (e) {
            showToast("Firestore update error: " + e.message, "error");
        }
    } else {
        const s = localServers.find(item => item.id === docId);
        if (s) s.enabled = enabled;
        renderServers(localServers);
    }
};

window.deleteServer = async function(docId) {
    if (!confirm(`Are you sure you want to delete server '${docId}'?`)) return;

    if (isFirestoreConnected && db) {
        try {
            await deleteDoc(doc(db, "servers", docId));
            showToast(`Server '${docId}' deleted from Firestore.`, "success");
        } catch (e) {
            showToast("Failed to delete: " + e.message, "error");
        }
    } else {
        localServers = localServers.filter(s => s.id !== docId);
        renderServers(localServers);
        showToast(`Server '${docId}' removed locally.`, "info");
    }
};

// ==========================================================================
// Global Config Actions
// ==========================================================================
window.saveGlobalConfig = async function() {
    const freeKey = document.getElementById("configFreeKey").value.trim();
    const vipEnabled = document.getElementById("configVipEnabled").checked;

    const configData = {
        free_access_key: freeKey,
        vip_enabled: vipEnabled
    };

    if (isFirestoreConnected && db) {
        try {
            await setDoc(doc(db, "appConfig", "global"), configData);
            showToast("Global configuration saved to Firestore!", "success");
        } catch (e) {
            showToast("Failed to save config: " + e.message, "error");
        }
    } else {
        showToast("Global config updated locally.", "info");
    }
};

// ==========================================================================
// User VIP Access Actions
// ==========================================================================
window.openGrantVipModal = function() {
    document.getElementById("vipAppIdInput").value = "";
    document.getElementById("vipIsVipInput").checked = true;
    showModal("vipModal");
};

window.handleVipSubmit = async function(event) {
    event.preventDefault();
    const appId = document.getElementById("vipAppIdInput").value.trim();
    const isVip = document.getElementById("vipIsVipInput").checked;

    if (!appId) {
        showToast("Please enter a valid User App ID.", "error");
        return;
    }

    if (isFirestoreConnected && db) {
        try {
            await setDoc(doc(db, "vpnAccess", appId), { isVip: isVip });
            showToast(`VIP access for '${appId}' set to ${isVip}.`, "success");
        } catch (e) {
            showToast("Firestore error: " + e.message, "error");
        }
    } else {
        showToast(`VIP status for '${appId}' updated locally.`, "info");
    }

    closeModal("vipModal");
};

window.toggleVipStatus = async function(appId, newStatus) {
    if (isFirestoreConnected && db) {
        try {
            await setDoc(doc(db, "vpnAccess", appId), { isVip: newStatus }, { merge: true });
            showToast(`VIP status for '${appId}' toggled to ${newStatus}.`, "success");
        } catch (e) {
            showToast("Error updating VIP status: " + e.message, "error");
        }
    }
};

window.deleteVipUser = async function(appId) {
    if (!confirm(`Delete VIP record for User App ID '${appId}'?`)) return;

    if (isFirestoreConnected && db) {
        try {
            await deleteDoc(doc(db, "vpnAccess", appId));
            showToast(`Record for '${appId}' deleted.`, "success");
        } catch (e) {
            showToast("Error deleting record: " + e.message, "error");
        }
    }
};

window.lookupUserVipStatus = async function() {
    const appId = document.getElementById("checkAppIdInput").value.trim();
    const resultBox = document.getElementById("checkResultBox");

    if (!appId) {
        showToast("Please enter a User App ID to check.", "error");
        return;
    }

    resultBox.classList.remove("hidden", "vip-active", "vip-inactive");
    resultBox.innerHTML = `<i class="fa-solid fa-circle-notch fa-spin"></i> Checking Firestore database...`;

    if (isFirestoreConnected && db) {
        try {
            const docSnap = await getDoc(doc(db, "vpnAccess", appId));
            if (docSnap.exists() && docSnap.data().isVip === true) {
                resultBox.classList.add("vip-active");
                resultBox.innerHTML = `<i class="fa-solid fa-circle-check"></i> <strong>VIP SUBSCRIBED:</strong> User <code>${escapeHtml(appId)}</code> has active VIP privileges.`;
            } else {
                resultBox.classList.add("vip-inactive");
                resultBox.innerHTML = `<i class="fa-solid fa-circle-xmark"></i> <strong>STANDARD USER:</strong> User <code>${escapeHtml(appId)}</code> does NOT have VIP status.`;
            }
        } catch (e) {
            resultBox.classList.add("vip-inactive");
            resultBox.innerHTML = `<i class="fa-solid fa-triangle-exclamation"></i> Error querying Firestore: ${escapeHtml(e.message)}`;
        }
    } else {
        resultBox.classList.add("vip-active");
        resultBox.innerHTML = `<i class="fa-solid fa-info-circle"></i> Demo Check: Local state simulated VIP = <strong>TRUE</strong> for <code>${escapeHtml(appId)}</code>.`;
    }
};

// ==========================================================================
// Database 1-Click Auto Seeder
// ==========================================================================
window.seedDatabase = async function() {
    const consoleBox = document.getElementById("seederOutput");
    consoleBox.classList.remove("hidden");
    consoleBox.innerText = `[INFO] Starting Cloud Firestore auto-seeding sequence...\n`;

    function log(msg) {
        consoleBox.innerText += `${msg}\n`;
        consoleBox.scrollTop = consoleBox.scrollHeight;
    }

    if (!db) {
        log(`[ERROR] Firebase SDK is not initialized. Please verify internet connection.`);
        return;
    }

    log(`[INFO] Targeting Firebase Project: ${firebaseConfig.projectId}`);
    log(`[STEP 1] Writing 5 server profiles into collection 'servers'...`);

    let successCount = 0;
    for (const server of DEFAULT_SERVERS) {
        const { id, ...data } = server;
        try {
            log(` -> Writing document: servers/${id} (${data.name})...`);
            await setDoc(doc(db, "servers", id), data);
            successCount++;
        } catch (err) {
            log(` [!] Failed to write servers/${id}: ${err.message}`);
        }
    }

    log(`[STEP 2] Writing global settings document: appConfig/global...`);
    try {
        await setDoc(doc(db, "appConfig", "global"), DEFAULT_GLOBAL_CONFIG);
        log(` -> Successfully created document: appConfig/global`);
        successCount++;
    } catch (err) {
        log(` [!] Failed to write appConfig/global: ${err.message}`);
    }

    log(`[STEP 3] Writing sample user VIP access: vpnAccess/sample-user-001...`);
    try {
        await setDoc(doc(db, "vpnAccess", "sample-user-001"), { isVip: true });
        log(` -> Successfully created document: vpnAccess/sample-user-001`);
        successCount++;
    } catch (err) {
        log(` [!] Failed to write vpnAccess/sample-user-001: ${err.message}`);
    }

    log(`[STEP 4] Writing sample user activity telemetry into collection 'userStats'...`);
    const sampleUsers = [
        { uid: "sample-user-001", deviceModel: "Samsung Galaxy S23", androidVersion: "Android 14 (API 34)", appVersion: "1.0.0", isVip: true, totalConnections: 24, totalDurationSeconds: 40800 },
        { uid: "sample-user-002", deviceModel: "Google Pixel 8", androidVersion: "Android 14 (API 34)", appVersion: "1.0.0", isVip: false, totalConnections: 12, totalDurationSeconds: 20400 },
        { uid: "sample-user-003", deviceModel: "Xiaomi Redmi Note 12", androidVersion: "Android 13 (API 33)", appVersion: "1.0.0", isVip: false, totalConnections: 6, totalDurationSeconds: 6300 }
    ];

    for (const u of sampleUsers) {
        try {
            const { uid, ...uData } = u;
            log(` -> Writing userStats/${uid}...`);
            await setDoc(doc(db, "userStats", uid), {
                ...uData,
                lastActive: new Date()
            });
            successCount++;
        } catch (err) {
            log(` [!] Failed to write userStats/${u.uid}: ${err.message}`);
        }
    }

    if (successCount > 0) {
        log(`\n[SUCCESS] Cloud Firestore seeding complete! (${successCount} documents created/updated).`);
        showToast("Database seeded successfully!", "success");
    } else {
        log(`\n[WARNING] Seeding failed. Ensure you created the Firestore database in Firebase Console first!`);
        showToast("Seeding failed. Create database in Firebase Console first.", "error");
    }
};

// ==========================================================================
// Utility Helpers & Navigation
// ==========================================================================
function setupTabNavigation() {
    const tabBtns = document.querySelectorAll(".tab-btn");
    tabBtns.forEach(btn => {
        btn.addEventListener("click", () => {
            const tabId = btn.getAttribute("data-tab");
            switchTab(tabId);
        });
    });
}

window.switchTab = function(tabId) {
    document.querySelectorAll(".tab-btn").forEach(b => b.classList.remove("active"));
    document.querySelectorAll(".tab-content").forEach(c => c.classList.remove("active"));

    const targetBtn = document.querySelector(`[data-tab="${tabId}"]`);
    const targetContent = document.getElementById(tabId);

    if (targetBtn) targetBtn.classList.add("active");
    if (targetContent) targetContent.classList.add("active");
};

window.filterServers = function() {
    const search = document.getElementById("serverSearchInput").value.toLowerCase();
    const typeFilter = document.getElementById("serverTypeFilter").value;

    const filtered = localServers.filter(s => {
        const matchesSearch = s.name.toLowerCase().includes(search) ||
                              s.id.toLowerCase().includes(search) ||
                              (s.access_key && s.access_key.toLowerCase().includes(search));

        const isVip = s.id.includes("vip") || (s.name && s.name.toLowerCase().includes("vip"));
        const matchesType = typeFilter === "all" ||
                            (typeFilter === "free" && !isVip) ||
                            (typeFilter === "vip" && isVip);

        return matchesSearch && matchesType;
    });

    renderServers(filtered);
};

function updateStatusPill(type, text) {
    const pillText = document.getElementById("dbStatusText");
    const dot = document.querySelector(".status-dot");
    if (pillText) pillText.innerText = text;
    if (dot) dot.className = `status-dot ${type === 'online' ? 'success' : type === 'connecting' ? 'warning' : 'danger'}`;
}

function showNoticeBanner(title, msg) {
    const banner = document.getElementById("noticeBanner");
    if (!banner) return;
    document.getElementById("bannerTitle").innerText = title;
    document.getElementById("bannerMsg").innerText = msg;
    banner.classList.remove("hidden");
}

function hideNoticeBanner() {
    const banner = document.getElementById("noticeBanner");
    if (banner) banner.classList.add("hidden");
}

window.showModal = function(modalId) {
    document.getElementById(modalId).classList.remove("hidden");
};

window.closeModal = function(modalId) {
    document.getElementById(modalId).classList.add("hidden");
};

window.copyToClipboard = function(inputId) {
    const input = document.getElementById(inputId);
    input.select();
    navigator.clipboard.writeText(input.value);
    showToast("Copied to clipboard!", "info");
};

window.copyText = function(text) {
    navigator.clipboard.writeText(text);
    showToast("Access key copied to clipboard!", "info");
};

function showToast(msg, type = "info") {
    const container = document.getElementById("toastContainer");
    if (!container) return;
    const toast = document.createElement("div");
    toast.className = `toast ${type}`;

    const icon = type === "success" ? "fa-circle-check" : type === "error" ? "fa-circle-xmark" : "fa-info-circle";
    toast.innerHTML = `<i class="fa-solid ${icon}"></i> <span>${escapeHtml(msg)}</span>`;

    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = "0";
        setTimeout(() => toast.remove(), 300);
    }, 3500);
}

function escapeHtml(str) {
    if (!str) return "";
    return str.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;").replace(/'/g, "&#039;");
}

function escapeJsString(str) {
    if (!str) return "";
    return str.replace(/\\/g, '\\\\').replace(/'/g, "\\'");
}

// ==========================================================================
// Admin Login Security (Username: admin, Password: Password!23)
// ==========================================================================
function checkAdminAuth() {
    const isAuth = sessionStorage.getItem("admin_authenticated");
    const overlay = document.getElementById("loginModalOverlay");
    if (overlay) {
        if (isAuth === "true") {
            overlay.classList.add("hidden");
        } else {
            overlay.classList.remove("hidden");
        }
    }
}

window.handleAdminLogin = function(event) {
    event.preventDefault();
    const user = document.getElementById("adminUsernameInput").value.trim();
    const pass = document.getElementById("adminPasswordInput").value.trim();
    const errorMsg = document.getElementById("loginErrorMsg");

    if (user === "admin" && pass === "Password!23") {
        sessionStorage.setItem("admin_authenticated", "true");
        if (errorMsg) errorMsg.style.display = "none";
        document.getElementById("loginModalOverlay").classList.add("hidden");
        showToast("Welcome, Administrator!", "success");
    } else {
        if (errorMsg) {
            errorMsg.style.display = "block";
            errorMsg.textContent = "Invalid username or password!";
        }
    }
};

window.handleAdminLogout = function() {
    sessionStorage.removeItem("admin_authenticated");
    const overlay = document.getElementById("loginModalOverlay");
    if (overlay) overlay.classList.remove("hidden");
    showToast("Logged out successfully.", "info");
};

document.addEventListener("DOMContentLoaded", checkAdminAuth);
