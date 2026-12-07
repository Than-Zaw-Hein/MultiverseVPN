package com.multiversevpn.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class TunnelService : VpnService() {

    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var generation = 0
    private var latestStartId = 0

    @Volatile
    private var destroyed = false

    @Volatile
    private var startingNative = false

    private var tun: ParcelFileDescriptor? = null
    private var engineStarted = false
    private var connectTimeMs = 0L
    private var lastReportTimeMs = 0L

    companion object {
        private const val CONNECT = "com.multiversevpn.app.CONNECT"
        private const val DISCONNECT = "com.multiversevpn.app.DISCONNECT"
        private const val EXTRA_PROFILE = "profile"
        private const val CHANNEL = "vpn_connection"
        private const val NOTIFICATION_ID = 1

        private val TUNNEL_WORKER: ExecutorService = Executors.newSingleThreadExecutor()

        @JvmField
        @Volatile
        var state: String = "idle"

        @JvmField
        @Volatile
        var profileId: String = ""

        @JvmField
        @Volatile
        var message: String = ""

        @JvmStatic
        fun connect(context: Context, id: String) {
            val intent = Intent(context, TunnelService::class.java)
                .setAction(CONNECT).putExtra(EXTRA_PROFILE, id)
            try {
                context.startForegroundService(intent)
            } catch (ex: RuntimeException) {
                publish("error", id, "Open MultiverseVPN and try connecting again.")
            }
        }

        @JvmStatic
        fun disconnect(context: Context) {
            val intent = Intent(context, TunnelService::class.java).setAction(DISCONNECT)
            try {
                context.startService(intent)
            } catch (e: Exception) {
                try {
                    context.stopService(intent)
                } catch (ignored: Exception) {
                }
            }
        }

        private fun publish(newState: String, id: String?, detail: String) {
            profileId = id ?: ""
            message = detail
            state = newState
        }
    }

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL, "VPN connection", NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        if (intent == null || DISCONNECT == intent.action || CONNECT != intent.action) {
            finishConnection("idle", "", "")
            return START_NOT_STICKY
        }

        val id = intent.getStringExtra(EXTRA_PROFILE) ?: ""
        val request = ++generation
        try {
            startForeground(NOTIFICATION_ID, notification("Connecting…"))
        } catch (ex: RuntimeException) {
            finishConnection("error", id, "Allow the VPN connection and try again.")
            return START_NOT_STICKY
        }
        publish("connecting", id, "Connecting…")
        TUNNEL_WORKER.execute { startTunnel(request, id) }
        return START_NOT_STICKY
    }

    private fun startTunnel(request: Int, id: String) {
        if (!isCurrent(request)) return
        releaseTunnel()
        var failure = "Couldn’t start the VPN. Check the access key and server, then try again."
        try {
            val key = ProfileStore.key(this, id)
            if (key.isNullOrEmpty()) {
                failure = "Add an Outline access key for this location first."
                throw IllegalArgumentException()
            }
            if (prepare(this) != null) {
                throw SecurityException()
            }
            val builder = Builder()
                .setSession("MultiverseVPN · ${ProfileStore.label(this, id)}")
                .setConfigureIntent(openApp())
                .setMtu(1500)
                .setBlocking(true)
                .addAddress("10.111.0.1", 24)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("1.1.1.1")
                .addDnsServer("8.8.8.8")
                .addDisallowedApplication(packageName)

            if (!isCurrent(request)) return
            tun = builder.establish()
            if (tun == null) throw SecurityException()
            startingNative = true
            try {
                if (isCurrent(request)) {
                    OutlineTunnel.start(key, tun!!.fd)
                    engineStarted = true
                }
            } finally {
                startingNative = false
            }
            if (!isCurrent(request)) {
                releaseTunnel()
                return
            }
            main.post {
                if (!isCurrent(request)) return@post
                val now = SystemClock.elapsedRealtime()
                connectTimeMs = now
                lastReportTimeMs = now
                ServerCatalog.recordVpnConnect(applicationContext)
                publish("connected", id, "Tunnel active")
                getSystemService(NotificationManager::class.java)
                    .notify(NOTIFICATION_ID, notification("${ProfileStore.label(this, id)} · Tunnel active"))
                monitorTunnel(request, id)
            }
            return
        } catch (ex: SecurityException) {
            failure = "VPN permission was removed. Tap Connect to allow it again."
        } catch (ignored: Throwable) {
        }
        releaseTunnel()
        val reason = failure
        main.post {
            if (isCurrent(request)) finishConnection("error", id, reason)
        }
    }

    private fun isCurrent(request: Int): Boolean {
        return !destroyed && generation == request
    }

    private fun monitorTunnel(request: Int, id: String) {
        main.postDelayed({
            if (!isCurrent(request)) return@postDelayed
            val now = SystemClock.elapsedRealtime()
            if (lastReportTimeMs > 0L) {
                val elapsedSinceReport = (now - lastReportTimeMs) / 1000L
                if (elapsedSinceReport >= 300L) { // Update every 5 minutes to optimize Firebase write budget
                    lastReportTimeMs = now
                    ServerCatalog.recordVpnDuration(applicationContext, elapsedSinceReport)
                }
            }

            // VIP users never expire!
            if (!MainActivity.isVipSubscribed(applicationContext)) {
                val elapsed = now - connectTimeMs
                if (elapsed > 30000 && !MainActivity.isVpnTimeValid(applicationContext)) {
                    finishConnection("error", id, "VPN access expired (1 hour limit reached). Watch an ad to reconnect.")
                    return@postDelayed
                }
            }
            TUNNEL_WORKER.execute {
                if (!isCurrent(request)) return@execute
                val running = OutlineTunnel.isRunning()
                main.post {
                    if (!isCurrent(request)) return@post
                    if (running) monitorTunnel(request, id)
                    else finishConnection("error", id, "The VPN tunnel closed. Tap Connect to reconnect.")
                }
            }
        }, 2000)
    }

    private fun finishConnection(result: String, id: String, detail: String) {
        if (connectTimeMs > 0L) {
            val now = SystemClock.elapsedRealtime()
            if (lastReportTimeMs > 0L) {
                val remainingSec = (now - lastReportTimeMs) / 1000L
                if (remainingSec > 0L) {
                    ServerCatalog.recordVpnDuration(applicationContext, remainingSec)
                }
            }
            connectTimeMs = 0L
            lastReportTimeMs = 0L
        }
        MainActivity.clearVpnTime(applicationContext)
        publish(result, id, detail)
        val cancelled = cancelStartup()
        TUNNEL_WORKER.execute {
            cancelled.join()
            releaseTunnel()
            main.post {
                stopForeground(STOP_FOREGROUND_REMOVE)
                if (latestStartId == 0) stopSelf() else stopSelf(latestStartId)
            }
        }
    }

    private fun cancelStartup(): CompletableFuture<Void> {
        if (!startingNative) return CompletableFuture.completedFuture(null)
        return CompletableFuture.runAsync { OutlineTunnel.stop() }.exceptionally { null }
    }

    private fun releaseTunnel() {
        try {
            if (engineStarted) {
                engineStarted = false
                OutlineTunnel.stop()
            }
        } catch (ignored: Exception) {
        } finally {
            if (tun != null) {
                try {
                    tun!!.close()
                } catch (ignored: IOException) {
                }
                tun = null
            }
        }
    }

    private fun openApp(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun notification(text: String): Notification {
        val disconnect = Intent(this, TunnelService::class.java).setAction(DISCONNECT)
        val stop = PendingIntent.getService(this, 1, disconnect, PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("MultiverseVPN")
            .setContentText(text)
            .setContentIntent(openApp())
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setShowWhen(false)
            .addAction(Notification.Action.Builder(null, "Disconnect", stop).build())
            .build()
    }

    override fun onRevoke() {
        main.post { finishConnection("idle", "", "") }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        main.post { finishConnection("idle", "", "") }
    }

    override fun onDestroy() {
        destroyed = true
        ++generation
        val cancelled = cancelStartup()
        TUNNEL_WORKER.execute {
            cancelled.join()
            releaseTunnel()
        }
        if ("error" != state) publish("idle", "", "")
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
