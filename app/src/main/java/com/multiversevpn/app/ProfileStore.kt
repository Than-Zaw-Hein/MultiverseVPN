package com.multiversevpn.app

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object ProfileStore {
    typealias Profile = ServerProfile

    private const val ALIAS = "multiversevpn.profile.keys.v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun preferences(context: Context): SharedPreferences {
        return context.getSharedPreferences("private_profiles_v1", Context.MODE_PRIVATE)
    }

    @JvmStatic
    fun displayName(context: Context, profile: Profile): String {
        val name = ServerCatalog.name(context, profile.id)
        return if (name.isNullOrBlank()) profile.name else name
    }

    @JvmStatic
    fun label(context: Context, id: String?): String {
        val profile = Profile.find(id)
        return if (profile == null) "VPN" else "${displayName(context, profile)} · ${profile.tier}"
    }

    @JvmStatic
    fun selected(context: Context): Profile {
        val selectedId = preferences(context).getString("selected", null)
        val selected = Profile.find(selectedId)
        return selected ?: ServerCatalog.getServers().firstOrNull() ?: ServerProfile.DEFAULT_FREE
    }

    @JvmStatic
    fun select(context: Context, profile: Profile) {
        preferences(context).edit {
            putString("selected", profile.id)
        }
    }

    @JvmStatic
    fun hasPersonalKey(context: Context, id: String): Boolean {
        return Profile.find(id) != null && preferences(context).contains("key.$id")
    }

    @JvmStatic
    fun hasKey(context: Context, id: String): Boolean {
        return Profile.find(id) != null && (hasPersonalKey(context, id) || ServerCatalog.hasManagedKey(context, id))
    }

    @Throws(GeneralSecurityException::class, IOException::class)
    private fun secret(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore")
        store.load(null)
        val key = store.getKey(ALIAS, null) as? SecretKey
        if (key != null) return key
        if (!create) throw GeneralSecurityException("Device encryption key unavailable")
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    @JvmStatic
    fun save(context: Context, profile: Profile, accessKey: String) {
        importKeys(context, mapOf(profile to accessKey))
    }

    @JvmStatic
    @Synchronized
    fun importKeys(context: Context, keys: Map<Profile, String>) {
        require(keys.isNotEmpty()) { "The key file is empty." }
        for ((key, value) in keys) {
            requireNotNull(key) { "Unknown profile." }
            OutlineTunnel.validate(value)
        }
        try {
            val deviceKey = secret(true)
            preferences(context).edit(commit = true) {
                for ((key, value) in keys) {
                    val id = key.id
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.ENCRYPT_MODE, deviceKey)
                    cipher.updateAAD(id.toByteArray(StandardCharsets.UTF_8))
                    val plain = value.toByteArray(StandardCharsets.UTF_8)
                    try {
                        val encrypted = cipher.doFinal(plain)
                        val record = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + "." +
                                Base64.encodeToString(encrypted, Base64.NO_WRAP)
                        putString("key.$id", record)
                    } finally {
                        Arrays.fill(plain, 0.toByte())
                    }
                }
            }
        } catch (e: Exception) {
            when (e) {
                is GeneralSecurityException, is IOException -> throw IllegalStateException("Device key storage is unavailable.")
                else -> throw e
            }
        }
    }

    /** Called by the tunnel worker because a managed VIP key requires fresh authorization. */
    @JvmStatic
    fun key(context: Context, id: String): String? {
        if (Profile.find(id) == null) return null
        val local = personalKey(context, id)
        return local ?: ServerCatalog.connectionKey(context, id)
    }

    @JvmStatic
    @Synchronized
    fun personalKey(context: Context, id: String): String? {
        val record = preferences(context).getString("key.$id", null) ?: return null
        try {
            val separator = record.indexOf('.')
            if (separator <= 0) throw GeneralSecurityException()
            val iv = Base64.decode(record.substring(0, separator), Base64.NO_WRAP)
            val encrypted = Base64.decode(record.substring(separator + 1), Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secret(false), GCMParameterSpec(128, iv))
            cipher.updateAAD(id.toByteArray(StandardCharsets.UTF_8))
            val plain = cipher.doFinal(encrypted)
            return try {
                String(plain, StandardCharsets.UTF_8)
            } finally {
                Arrays.fill(plain, 0.toByte())
            }
        } catch (e: Exception) {
            when (e) {
                is GeneralSecurityException, is IOException, is IllegalArgumentException ->
                    throw IllegalStateException("Re-import the access key for this location.")
                else -> throw e
            }
        }
    }

    @JvmStatic
    fun remove(context: Context, profile: Profile): Boolean {
        preferences(context).edit(commit = true) {
            remove("key.${profile.id}")
        }
        return true
    }
}
