package com.multiversevpn.app

import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Arrays

/** JNI boundary to the Outline SDK. The calling service owns the original TUN fd. */
object OutlineTunnel {
    init {
        System.loadLibrary("outline_tunnel")
    }

    @JvmStatic
    fun validate(key: String) {
        if (apply(key, -1) != 0) {
            throw IllegalArgumentException("Enter a supported static ss:// access key.")
        }
    }

    @JvmStatic
    @Throws(IOException::class)
    fun start(key: String, tunFd: Int) {
        if (tunFd < 0) {
            throw IOException("Unable to open the Android VPN interface.")
        }
        when (apply(key, tunFd)) {
            0 -> return
            1 -> throw IOException("The Outline access key is invalid or unsupported.")
            2 -> throw IOException("Could not verify the server. Check your access key and internet connection.")
            else -> throw IOException("Unable to start the Android VPN tunnel.")
        }
    }

    private fun apply(key: String?, fd: Int): Int {
        if (key == null || key.length > 8192) return 1
        val bytes = key.toByteArray(StandardCharsets.UTF_8)
        return try {
            configure(bytes, fd)
        } finally {
            Arrays.fill(bytes, 0.toByte())
        }
    }

    @JvmStatic
    @JvmName("configure")
    private external fun configure(key: ByteArray, fd: Int): Int

    @JvmStatic
    external fun isRunning(): Boolean

    @JvmStatic
    external fun stop()
}
