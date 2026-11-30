/**
 * MultiverseVPN Firestore Node.js Seeder Script
 *
 * Usage:
 *   node seed.js
 */

const { initializeApp } = require("firebase/app");
const { getFirestore, doc, setDoc } = require("firebase/firestore");

const firebaseConfig = {
    apiKey: "AIzaSyALF-whQYjMNr9svSTfJkvzrS-9yxaEsoo",
    authDomain: "multiversevpn-c8b5e.firebaseapp.com",
    projectId: "multiversevpn-c8b5e",
    storageBucket: "multiversevpn-c8b5e.firebasestorage.app",
    messagingSenderId: "152632100816",
    appId: "1:152632100816:web:0675d2ede09abe48b3dbd5"
};

const app = initializeApp(firebaseConfig);
const db = getFirestore(app);

const SERVERS = [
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

const GLOBAL_CONFIG = {
    free_access_key: "ss://Y2hhY2hhMjAtaWV0Zi1wb2x5MTMwNTp4eDZYRHFGbDZmYlVFWWpIeVljTFda@ne.vsl.qzz.io:443/?outline=1",
    vip_enabled: true
};

async function seed() {
    console.log("Starting Firestore Seeding for project multiversevpn-c8b5e...");

    for (const server of SERVERS) {
        const { id, ...data } = server;
        console.log(`Writing servers/${id}...`);
        await setDoc(doc(db, "servers", id), data);
    }

    console.log("Writing appConfig/global...");
    await setDoc(doc(db, "appConfig", "global"), GLOBAL_CONFIG);

    console.log("Writing sample vpnAccess record...");
    await setDoc(doc(db, "vpnAccess", "sample-user-001"), { isVip: true });

    console.log("Seeding complete successfully!");
    process.exit(0);
}

seed().catch(err => {
    console.error("Seeding failed:", err);
    process.exit(1);
});
