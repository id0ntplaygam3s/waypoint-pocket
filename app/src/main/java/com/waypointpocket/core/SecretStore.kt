package com.waypointpocket.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

/**
 * The admin passwords at rest, one per server profile (D6, D14):
 * AES-256-GCM with an AndroidKeystore-backed key, the blobs (iv ||
 * ciphertext) base64-encoded into a JSON map origin -> blob in a
 * dedicated prefs file excluded from backups and device transfer. A
 * password is never logged and never sent anywhere but its origin.
 */
class SecretStore(context: Context) {
    private val sp = context.getSharedPreferences("wp_secret", Context.MODE_PRIVATE)

    /** The password stored for [origin], or null when none is set (or
     *  the key is gone). */
    fun getPassword(origin: String): String? {
        val blobs = blobs()
        val blob = blobs[origin] ?: legacyBlob()?.also {
            // Pre-0.2.0 installs kept a single password: attach it to
            // the origin that first asks for a missing entry.
            blobs[origin] = it
            writeBlobs(blobs)
            sp.edit().remove(KEY_CIPHERTEXT).apply()
        } ?: return null
        return decrypt(blob) ?: run {
            // Keystore key lost (e.g. restore without the device key):
            // drop the dead blob, the user re-enters the password.
            blobs.remove(origin)
            writeBlobs(blobs)
            null
        }
    }

    fun setPassword(origin: String, password: String) {
        val blobs = blobs()
        blobs[origin] = encrypt(password)
        writeBlobs(blobs)
    }

    fun clearPassword(origin: String) {
        val blobs = blobs()
        if (blobs.remove(origin) != null) writeBlobs(blobs)
    }

    /** Move the stored password of [from] to [to] (profile rename). */
    fun movePassword(from: String, to: String) {
        val blobs = blobs()
        val blob = blobs.remove(from) ?: return
        blobs[to] = blob
        writeBlobs(blobs)
    }

    /** Forget every stored password and the legacy single one. */
    fun clearAll() {
        sp.edit().remove(KEY_PASSWORDS).remove(KEY_CIPHERTEXT).apply()
    }

    private fun blobs(): MutableMap<String, String> {
        val json = sp.getString(KEY_PASSWORDS, null) ?: return mutableMapOf()
        return try {
            val obj = JSONObject(json)
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { key -> map[key] = obj.getString(key) }
            map
        } catch (e: Exception) {
            mutableMapOf()
        }
    }

    private fun writeBlobs(blobs: Map<String, String>) {
        val obj = JSONObject()
        blobs.forEach { (origin, blob) -> obj.put(origin, blob) }
        sp.edit().putString(KEY_PASSWORDS, obj.toString()).apply()
    }

    private fun legacyBlob(): String? = sp.getString(KEY_CIPHERTEXT, null)

    private fun encrypt(password: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ct = cipher.doFinal(password.toByteArray())
        val iv = cipher.iv
        val blob = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, blob, 0, iv.size)
        System.arraycopy(ct, 0, blob, iv.size, ct.size)
        return Base64.encodeToString(blob, Base64.DEFAULT)
    }

    private fun decrypt(blob: String): String? {
        return try {
            val raw = Base64.decode(blob, Base64.DEFAULT)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, raw, 0, IV_LENGTH))
            String(cipher.doFinal(raw, IV_LENGTH, raw.size - IV_LENGTH))
        } catch (e: Exception) {
            null
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        kg.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return kg.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "wp-pocket-key"
        private const val KEY_CIPHERTEXT = "admin_password"
        private const val KEY_PASSWORDS = "admin_passwords"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val TAG_BITS = 128
    }
}