package com.multiversevpn.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Source
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal object ServerCatalog {
    private const val FREE = "sg-free"
    private val MAIN = Handler(Looper.getMainLooper())
    private val SYNC = Executors.newSingleThreadExecutor()
    private val waiters = mutableListOf<Runnable>()
    private var enabled: Boolean? = null
    private var database: FirebaseFirestore? = null

    @Volatile
    private var serversList: List<ServerProfile> = listOf(ServerProfile.DEFAULT_FREE)

    @Volatile
    private var names: Map<String, String> = emptyMap()

    @Volatile
    private var firestoreKeys: Map<String, String> = emptyMap()

    @Volatile
    private var pings: Map<String, Int> = emptyMap()

    @Volatile
    private var livePings: Map<String, Int> = emptyMap()

    @Volatile
    private var sharedFreeKey: String? = null

    @Volatile
    private var vipEnabled = true

    @Volatile
    private var lastUserActivityRecordedMs = 0L

    @Volatile
    private var syncStatus = "Server settings have not been fetched yet."

    private val NO_GRANT = Grant(null, emptyMap(), false)

    @Volatile
    private var grant = NO_GRANT

    private class Grant(val uid: String?, val keys: Map<String, String>, val isVip: Boolean = false)

    @JvmStatic
    fun getServers(): List<ServerProfile> {
        return if (serversList.isNotEmpty()) serversList else listOf(ServerProfile.DEFAULT_FREE)
    }

    @JvmStatic
    @Synchronized
    fun configured(context: Context): Boolean {
        if (enabled == null) enabled = FirebaseOptions.fromResource(context) != null
        return enabled ?: false
    }

    @JvmStatic
    fun name(context: Context, id: String): String? {
        return names[id]
    }

    @JvmStatic
    fun ping(context: Context, id: String): Int {
        val live = livePings[id]
        if (live != null && live > 0) return live
        val override = pings[id]
        if (override != null && override > 0) return override
        val profile = ServerProfile.find(id)
        return profile?.defaultPingMs ?: 50
    }

    @JvmStatic
    fun status(context: Context): String {
        return syncStatus
    }

    @JvmStatic
    fun installationUserId(context: Context): String {
        val user = FirebaseAuth.getInstance().currentUser
        if (user != null) return user.uid

        try {
            val task = FirebaseAuth.getInstance().signInAnonymously()
            val result = Tasks.await(task, 3, TimeUnit.SECONDS)
            if (result.user != null) return result.user!!.uid
        } catch (e: Exception) {}

        val prefs = context.getSharedPreferences("multiverse_device_prefs", Context.MODE_PRIVATE)
        var deviceId = prefs.getString("device_uid", null)
        if (deviceId.isNullOrEmpty()) {
            val androidId = try {
                android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID)
            } catch (e: Exception) { null }

            deviceId = if (!androidId.isNullOrEmpty() && androidId != "9774d56d682e549c") {
                "dev-$androidId"
            } else {
                "app-${java.util.UUID.randomUUID().toString().take(12)}"
            }
            prefs.edit().putString("device_uid", deviceId).apply()
        }
        return deviceId
    }

    @JvmStatic
    fun isUserVipFromFirestore(context: Context): Boolean {
        val current = grant
        val uid = installationUserId(context)
        return current.uid != null && current.uid == uid && current.isVip
    }

    @JvmStatic
    fun managedKey(context: Context, id: String): String? {
        if (FREE == id && sharedFreeKey != null) return sharedFreeKey
        if (firestoreKeys.containsKey(id)) return firestoreKeys[id]
        val current = grant
        if (current.keys.containsKey(id)) return current.keys[id]
        return null
    }

    @JvmStatic
    fun hasManagedKey(context: Context, id: String): Boolean {
        return managedKey(context, id) != null
    }

    @JvmStatic
    fun connectionKey(context: Context, id: String): String? {
        val key = managedKey(context, id)
        if (key != null) return key
        val uid = installationUserId(context)
        if (uid.isEmpty() || ServerProfile.find(id) == null) return null
        return try {
            val fresh = fetchGrant(context, uid)
            grant = fresh
            fresh.keys[id]
        } catch (e: Exception) {
            grant = NO_GRANT
            throw IllegalStateException("Could not verify VIP access.")
        }
    }

    @JvmStatic
    fun refresh(context: Context, done: Runnable) {
        if (!configured(context)) {
            MAIN.post(done)
            return
        }
        synchronized(waiters) {
            waiters.add(done)
            if (waiters.size > 1) return
        }
        val app = context.applicationContext
        SYNC.execute {
            try {
                syncStatus = fetchFirestoreData(app)
                measureLivePings(app)
            } catch (e: Exception) {
                syncStatus = "Using cached/default server settings."
            } finally {
                synchronized(waiters) {
                    for (waiter in waiters) MAIN.post(waiter)
                    waiters.clear()
                }
            }
        }
    }

    private fun measureLivePings(context: Context) {
        val newLivePings = HashMap<String, Int>()
        for (profile in getServers()) {
            val key = managedKey(context, profile.id) ?: ProfileStore.personalKey(context, profile.id)
            if (!key.isNullOrEmpty()) {
                val hostPort = extractHostPort(key)
                if (hostPort != null) {
                    val ping = measureTcpPing(hostPort.first, hostPort.second, 2500)
                    if (ping != null && ping > 0) {
                        newLivePings[profile.id] = ping
                    }
                }
            }
        }
        if (newLivePings.isNotEmpty()) {
            livePings = newLivePings
        }
    }

    private fun extractHostPort(key: String): Pair<String, Int>? {
        return try {
            val uriStr = key.trim()
            if (!uriStr.startsWith("ss://")) return null
            val atIdx = uriStr.lastIndexOf('@')
            if (atIdx == -1) return null
            val hostPortPart = uriStr.substring(atIdx + 1)
            var endIdx = hostPortPart.length
            for (delim in charArrayOf('/', '?', '#')) {
                val idx = hostPortPart.indexOf(delim)
                if (idx != -1 && idx < endIdx) endIdx = idx
            }
            val hp = hostPortPart.substring(0, endIdx)
            val colonIdx = hp.lastIndexOf(':')
            if (colonIdx == -1) return null
            val host = hp.substring(0, colonIdx)
            val port = hp.substring(colonIdx + 1).toIntOrNull() ?: 443
            Pair(host, port)
        } catch (e: Exception) {
            null
        }
    }

    private fun measureTcpPing(host: String, port: Int, timeoutMs: Int): Int? {
        return try {
            val startTime = android.os.SystemClock.elapsedRealtime()
            val socket = java.net.Socket()
            socket.connect(java.net.InetSocketAddress(host, port), timeoutMs)
            val duration = (android.os.SystemClock.elapsedRealtime() - startTime).toInt()
            socket.close()
            duration
        } catch (e: Exception) {
            null
        }
    }

    @Throws(Exception::class)
    private fun fetchFirestoreData(context: Context): String {
        val auth = FirebaseAuth.getInstance()
        var user = auth.currentUser
        if (user == null) {
            try {
                user = Tasks.await(auth.signInAnonymously(), 10, TimeUnit.SECONDS).user
            } catch (ignored: Exception) {}
        }

        val db = privateDatabase()
        val uid = installationUserId(context)

        var serverQuerySuccess = false
        try {
            val serverDocs = Tasks.await(
                db.collection("servers").get(Source.DEFAULT), 8, TimeUnit.SECONDS
            )
            val parsedServers = mutableListOf<ServerProfile>()
            val parsedNames = HashMap<String, String>()
            val parsedKeys = HashMap<String, String>()
            val parsedPings = HashMap<String, Int>()

            for (doc in serverDocs) {
                val id = doc.id
                val enabled = doc.getBoolean("enabled") ?: true
                if (!enabled) continue

                val name = doc.getString("name") ?: id
                val tier = doc.getString("tier") ?: "VIP"
                val flag = doc.getString("flag") ?: "🇸🇬"
                val pingVal = doc.getLong("ping_ms")?.toInt() ?: 50

                parsedServers.add(ServerProfile(id, name, tier, flag, pingVal))
                parsedNames[id] = name
                parsedPings[id] = pingVal

                val key = doc.getString("access_key")
                val validKey = if (key != null) validatedKey(key) else null
                if (validKey != null) parsedKeys[id] = validKey
            }

            if (parsedServers.isNotEmpty()) {
                serversList = parsedServers
            }
            if (parsedNames.isNotEmpty()) names = parsedNames
            if (parsedKeys.isNotEmpty()) firestoreKeys = parsedKeys
            if (parsedPings.isNotEmpty()) pings = parsedPings
            serverQuerySuccess = true
        } catch (ignored: Exception) {}

        try {
            val globalDoc = Tasks.await(
                db.collection("appConfig").document("global").get(Source.DEFAULT), 5, TimeUnit.SECONDS
            )
            val freeKey = globalDoc.getString("free_access_key")
            if (freeKey != null) sharedFreeKey = validatedKey(freeKey)
            val isVip = globalDoc.getBoolean("vip_enabled")
            if (isVip != null) vipEnabled = isVip
        } catch (ignored: Exception) {}

        try {
            grant = fetchGrant(context, uid)
        } catch (e: Exception) {
            grant = NO_GRANT
        }
        recordUserActivity(context)

        return if (serverQuerySuccess) "Firestore servers updated." else "Using offline server catalog."
    }

    @JvmStatic
    fun recordUserActivity(context: Context) {
        val now = android.os.SystemClock.elapsedRealtime()
        // Throttle activity recording to at most once per 15 minutes to save Firebase operations
        if (lastUserActivityRecordedMs > 0L && (now - lastUserActivityRecordedMs) < 15 * 60 * 1000L) {
            return
        }
        lastUserActivityRecordedMs = now
        SYNC.execute {
            try {
                val uid = installationUserId(context)
                val db = privateDatabase()
                val isVip = isUserVipFromFirestore(context)
                val appVer = try {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
                } catch (e: Exception) {
                    "1.0.0"
                }
                val data = hashMapOf<String, Any>(
                    "uid" to uid,
                    "lastActive" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "deviceModel" to "${android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${android.os.Build.MODEL}",
                    "androidVersion" to "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})",
                    "appVersion" to appVer,
                    "isVip" to isVip
                )
                db.collection("userStats").document(uid)
                    .set(data, com.google.firebase.firestore.SetOptions.merge())
            } catch (ignored: Exception) {}
        }
    }

    @JvmStatic
    fun recordVpnConnect(context: Context) {
//        SYNC.execute {
//            try {
//                val uid = installationUserId(context)
//                val db = privateDatabase()
//                val data = hashMapOf<String, Any>(
//                    "uid" to uid,
//                    "connectedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
//                    "isVip" to isUserVipFromFirestore(context)
//                )
//                db.collection("vpnConnects").add(data)
//            } catch (ignored: Exception) {}
//        }
    }

    @JvmStatic
    fun recordVpnDuration(context: Context, durationSec: Long) {
        if (durationSec <= 0) return
        SYNC.execute {
            try {
                val uid = installationUserId(context)
                val db = privateDatabase()
                val ref = db.collection("userStats").document(uid)
                val updateData = hashMapOf<String, Any>(
                    "totalVpnSeconds" to com.google.firebase.firestore.FieldValue.increment(durationSec),
                    "lastActive" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )
                ref.set(updateData, com.google.firebase.firestore.SetOptions.merge())
            } catch (ignored: Exception) {}
        }
    }

    @Synchronized
    private fun privateDatabase(): FirebaseFirestore {
        if (database == null) {
            val db = FirebaseFirestore.getInstance()
            db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
            database = db
        }
        return database!!
    }

    @Throws(Exception::class)
    private fun fetchGrant(context: Context, uid: String): Grant {
        val docSnap = Tasks.await(
            privateDatabase().collection("vpnAccess")
                .document(uid).get(Source.DEFAULT), 8, TimeUnit.SECONDS
        )
        var isVipDoc = docSnap.getBoolean("isVip") ?: false

        if (isVipDoc) {
            val expiryStr = docSnap.getString("expiryDate")
            if (!expiryStr.isNullOrEmpty()) {
                try {
                    val expiryTime = try {
                        java.time.Instant.parse(expiryStr).toEpochMilli()
                    } catch (e: Exception) {
                        expiryStr.toLongOrNull() ?: 0L
                    }

                    if (expiryTime > 0L && System.currentTimeMillis() > expiryTime) {
                        isVipDoc = false
                        SYNC.execute {
                            try {
                                privateDatabase().collection("vpnAccess").document(uid)
                                    .set(hashMapOf("isVip" to false), com.google.firebase.firestore.SetOptions.merge())
                                privateDatabase().collection("userStats").document(uid)
                                    .set(hashMapOf("isVip" to false), com.google.firebase.firestore.SetOptions.merge())
                            } catch (ignored: Exception) {}
                        }
                    }
                } catch (ignored: Exception) {}
            }
        }

        val keys = HashMap<String, String>()
        for (profile in getServers()) {
            if (FREE == profile.id) continue
            val value = docSnap.get(profile.id)
            val key = if (value is String) validatedKey(value) else null
            if (key != null) keys[profile.id] = key
        }
        return Grant(uid, keys, isVipDoc)
    }

    @JvmStatic
    fun redeemVipCode(context: Context, code: String, callback: (Boolean, String) -> Unit) {
        SYNC.execute {
            try {
                val db = privateDatabase()
                val codeClean = code.trim().uppercase()
                val codeRef = db.collection("vipCodes").document(codeClean)
                val uid = installationUserId(context)

                db.runTransaction { transaction ->
                    val snapshot = transaction.get(codeRef)
                    if (!snapshot.exists()) {
                        throw IllegalStateException("Invalid redeem code.")
                    }
                    val used = snapshot.getBoolean("used") ?: false
                    if (used) {
                        throw IllegalStateException("This redeem code has already been used.")
                    }
                    val days = snapshot.getLong("days")?.toInt() ?: 30

                    val expiryDate = java.util.Date(System.currentTimeMillis() + days.toLong() * 24L * 60L * 60L * 1000L)
                    val expiryIso = expiryDate.toInstant().toString()

                    transaction.set(codeRef, hashMapOf("used" to true, "usedBy" to uid, "usedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()), com.google.firebase.firestore.SetOptions.merge())

                    transaction.set(db.collection("vpnAccess").document(uid), hashMapOf("isVip" to true, "expiryDate" to expiryIso, "grantedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(), "grantedVia" to "RedeemCode"), com.google.firebase.firestore.SetOptions.merge())

                    transaction.set(db.collection("userStats").document(uid), hashMapOf("isVip" to true), com.google.firebase.firestore.SetOptions.merge())
                    days
                }.addOnSuccessListener { days ->
                    MAIN.post { callback(true, "VIP activated successfully for $days days!") }
                }.addOnFailureListener { e ->
                    MAIN.post { callback(false, e.message ?: "Could not redeem code.") }
                }
            } catch (e: Exception) {
                MAIN.post { callback(false, e.message ?: "Could not redeem code.") }
            }
        }
    }

    private fun validatedKey(value: String): String? {
        val candidate = value.trim()
        if (candidate.isEmpty()) return null
        return try {
            OutlineTunnel.validate(candidate)
            candidate
        } catch (e: Throwable) {
            when (e) {
                is IllegalArgumentException, is LinkageError -> null
                else -> throw e
            }
        }
    }
}
