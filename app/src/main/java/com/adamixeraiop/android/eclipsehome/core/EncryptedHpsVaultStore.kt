package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class EncryptedHpsThread(
    val id: String,
    val title: String,
    val preview: String,
    val updatedAtMillis: Long,
    val messagesJson: String
)

@Serializable
private data class HpsVaultEnvelope(
    val threads: List<EncryptedHpsThread> = emptyList()
)

/**
 * Device-local Android Keystore AES-256-GCM encrypted vault exclusively for
 * Eclipse AI 4.5 H.P.S conversations. Never uploaded to Firestore or cloud sync.
 */
class EncryptedHpsVaultStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Any()

    @Volatile
    private var cachedKey: SecretKey? = null

    private fun getOrCreateKey(): SecretKey {
        cachedKey?.let { return it }
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) {
            cachedKey = existing
            return existing
        }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey().also { cachedKey = it }
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val bodyB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ivB64:$bodyB64"
    }

    private fun decrypt(packed: String): String? {
        return try {
            val parts = packed.split(':', limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val body = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(body), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decrypt H.P.S vault entry", e)
            null
        }
    }

    private fun storageKey(userId: String): String =
        "hps_vault_${userId.trim().ifBlank { "default" }}"

    private fun readEnvelopeLocked(userId: String): List<EncryptedHpsThread> {
        val raw = prefs.getString(storageKey(userId), null) ?: return emptyList()
        val decrypted = decrypt(raw) ?: return emptyList()
        return try {
            json.decodeFromString<HpsVaultEnvelope>(decrypted)
                .threads
                .sortedByDescending { it.updatedAtMillis }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse decrypted H.P.S vault payload", e)
            emptyList()
        }
    }

    private fun writeEnvelopeLocked(userId: String, threads: List<EncryptedHpsThread>) {
        val trimmed = threads.sortedByDescending { it.updatedAtMillis }.take(MAX_THREADS)
        val serialized = json.encodeToString(HpsVaultEnvelope(trimmed))
        val encrypted = encrypt(serialized)
        prefs.edit().putString(storageKey(userId), encrypted).apply()
    }

    fun listThreads(userId: String): List<EncryptedHpsThread> = synchronized(lock) {
        readEnvelopeLocked(userId)
    }

    fun saveThread(userId: String, thread: EncryptedHpsThread): List<EncryptedHpsThread> = synchronized(lock) {
        val current = readEnvelopeLocked(userId).filterNot { it.id == thread.id }
        val updated = (listOf(thread) + current).sortedByDescending { it.updatedAtMillis }.take(MAX_THREADS)
        writeEnvelopeLocked(userId, updated)
        updated
    }

    fun deleteThread(userId: String, threadId: String): List<EncryptedHpsThread> = synchronized(lock) {
        val updated = readEnvelopeLocked(userId).filterNot { it.id == threadId }
        writeEnvelopeLocked(userId, updated)
        updated
    }

    fun shredAll(userId: String) = synchronized(lock) {
        prefs.edit().remove(storageKey(userId)).apply()
    }

    companion object {
        private const val TAG = "HpsVaultStore"
        private const val PREFS_NAME = "eclipse_hps_encrypted_vault"
        private const val KEY_ALIAS = "eclipse_hps_vault_aes256_gcm"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val MAX_THREADS = 40
    }
}
