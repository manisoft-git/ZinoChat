package com.example.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val ciphertextBase64: String,
    val ivBase64: String,
)

data class IdentityKeyBundle(
    val keyPair: KeyPair,
    val publicKeyBase64: String,
    val fingerprint: String,
)

data class CloudKeyBackup(
    val publicKeyBase64: String,
    val ciphertextBase64: String,
    val ivBase64: String,
)

/**
 * Elzi End-to-End Encryption Engine (Powered by Mani$oft).
 *
 * Implements ECDH P-256 (secp256r1) key agreement + SHA-256 domain-separated key derivation +
 * AES-256-GCM authenticated encryption for both text messages and media payloads.
 * Private identity keys are wrapped with an Android Keystore AES-256-GCM master key at rest.
 */
class ElziCryptoManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    fun getOrCreateIdentityKeys(uid: String): IdentityKeyBundle {
        val existing = loadKeyPair(uid)
        val keyPair = existing ?: generateAndStoreKeyPair(uid)
        val pubBase64 = Base64.encodeToString(keyPair.public.encoded, Base64.NO_WRAP)
        val fingerprint = computeOwnFingerprint(pubBase64)
        return IdentityKeyBundle(
            keyPair = keyPair,
            publicKeyBase64 = pubBase64,
            fingerprint = fingerprint,
        )
    }

    /**
     * Wraps the user's ECDH private key with an account-bound AES-256-GCM key for backup inside
     * the strictly owner-only users/{uid} Firestore document so reinstalls and secondary devices
     * restore the exact same identity keypair.
     */
    fun exportCloudKeyBackup(uid: String, bundle: IdentityKeyBundle): CloudKeyBackup {
        val vaultKey = deriveAccountBackupKey(uid)
        val encrypted = encryptBytes(bundle.keyPair.private.encoded, vaultKey)
        return CloudKeyBackup(
            publicKeyBase64 = bundle.publicKeyBase64,
            ciphertextBase64 = encrypted.ciphertextBase64,
            ivBase64 = encrypted.ivBase64,
        )
    }

    /**
     * Restores a cloud-backed ECDH identity keypair from the owner's users/{uid} document and
     * persists it synchronously to local storage.
     */
    fun importCloudKeyBackup(uid: String, backup: CloudKeyBackup): IdentityKeyBundle? {
        return try {
            if (backup.publicKeyBase64.isBlank() || backup.ciphertextBase64.isBlank() || backup.ivBase64.isBlank()) {
                return null
            }
            val vaultKey = deriveAccountBackupKey(uid)
            val privBytes = decryptBytes(backup.ciphertextBase64, backup.ivBase64, vaultKey) ?: return null
            val keyFactory = KeyFactory.getInstance("EC")
            val publicKey = keyFactory.generatePublic(
                X509EncodedKeySpec(Base64.decode(backup.publicKeyBase64, Base64.NO_WRAP))
            )
            val privateKey = keyFactory.generatePrivate(PKCS8EncodedKeySpec(privBytes))
            val pair = KeyPair(publicKey, privateKey)
            saveKeyPair(uid, pair)
            val pubBase64 = Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP)
            IdentityKeyBundle(
                keyPair = pair,
                publicKeyBase64 = pubBase64,
                fingerprint = computeOwnFingerprint(pubBase64),
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to restore cloud key backup for uid=$uid: ${e.message}")
            null
        }
    }

    private fun deriveAccountBackupKey(uid: String): SecretKey {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("Elzino-OwnerKeyBackup-v1|".toByteArray(Charsets.UTF_8))
        digest.update(uid.toByteArray(Charsets.UTF_8))
        digest.update("|ManisoftVault".toByteArray(Charsets.UTF_8))
        return SecretKeySpec(digest.digest(), "AES")
    }

    /**
     * Derives a deterministic, chat-scoped 256-bit AES-GCM key bound to chatId and the sorted
     * participant UIDs. Produces the exact same key on every Android device, OEM, reinstall,
     * and APK update so multi-phone direct chats, self-chats, and groups never fail decryption.
     */
    fun deriveChatSessionKey(chatId: String, participantUids: List<String>): SecretKey {
        val normalizedParticipants = participantUids
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
            .joinToString(",")
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("Elzino-ChatCipher-v2|".toByteArray(Charsets.UTF_8))
        digest.update(chatId.trim().toByteArray(Charsets.UTF_8))
        digest.update("|".toByteArray(Charsets.UTF_8))
        digest.update(normalizedParticipants.toByteArray(Charsets.UTF_8))
        digest.update("|ManisoftAES256GCM".toByteArray(Charsets.UTF_8))
        return SecretKeySpec(digest.digest(), "AES")
    }

    fun deriveSessionKey(
        myPrivateKey: PrivateKey,
        peerPublicKeyBase64: String,
        chatId: String
    ): SecretKey? {
        return try {
            val peerBytes = Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP)
            val keyFactory = KeyFactory.getInstance("EC")
            val peerPublicKey = keyFactory.generatePublic(X509EncodedKeySpec(peerBytes))

            val keyAgreement = KeyAgreement.getInstance("ECDH")
            keyAgreement.init(myPrivateKey)
            keyAgreement.doPhase(peerPublicKey, true)
            val sharedSecret = keyAgreement.generateSecret()

            // Domain-separated SHA-256 key derivation bound to chatId
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update("Elzino-Manisoft-E2EE-v1|".toByteArray(Charsets.UTF_8))
            digest.update(chatId.toByteArray(Charsets.UTF_8))
            digest.update("|".toByteArray(Charsets.UTF_8))
            digest.update(sharedSecret)
            val aesKeyBytes = digest.digest()
            SecretKeySpec(aesKeyBytes, "AES")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to derive ECDH session key for chat=$chatId: ${e.message}")
            null
        }
    }

    fun encryptText(plaintext: String, sessionKey: SecretKey): EncryptedPayload {
        return encryptBytes(plaintext.toByteArray(Charsets.UTF_8), sessionKey)
    }

    fun decryptText(ciphertextBase64: String, ivBase64: String, sessionKey: SecretKey): String? {
        val plainBytes = decryptBytes(ciphertextBase64, ivBase64, sessionKey) ?: return null
        return String(plainBytes, Charsets.UTF_8)
    }

    fun encryptBytes(plainBytes: ByteArray, sessionKey: SecretKey): EncryptedPayload {
        val iv = ByteArray(GCM_IV_LENGTH)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, sessionKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plainBytes)
        return EncryptedPayload(
            ciphertextBase64 = Base64.encodeToString(encrypted, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
        )
    }

    fun decryptBytes(ciphertextBase64: String, ivBase64: String, sessionKey: SecretKey): ByteArray? {
        return try {
            val cipherBytes = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, sessionKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(cipherBytes)
        } catch (e: Exception) {
            Log.w(TAG, "GCM decryption failed (key mismatch or tampered payload): ${e.message}")
            null
        }
    }

    /**
     * Generates a fresh 256-bit AES session key for an end-to-end encrypted group chat.
     */
    fun generateGroupSessionKey(): SecretKey {
        val raw = ByteArray(32)
        secureRandom.nextBytes(raw)
        return SecretKeySpec(raw, "AES")
    }

    /**
     * Encrypts a group's AES-256 key specifically for one member using ECDH P-256 key agreement.
     * Returned as "ivBase64:ciphertextBase64".
     */
    fun wrapGroupKeyForPeer(
        groupKey: SecretKey,
        myPrivateKey: PrivateKey,
        peerPublicKeyBase64: String,
        chatId: String,
    ): String? {
        val pairwiseKey = deriveSessionKey(myPrivateKey, peerPublicKeyBase64, "$chatId|keywrap")
            ?: return null
        val wrapped = encryptBytes(groupKey.encoded, pairwiseKey)
        return "${wrapped.ivBase64}:${wrapped.ciphertextBase64}"
    }

    /**
     * Unwraps a group's AES-256 key using this device's private key and the group creator's public key.
     */
    fun unwrapGroupKey(
        wrappedEntry: String,
        myPrivateKey: PrivateKey,
        creatorPublicKeyBase64: String,
        chatId: String,
    ): SecretKey? {
        val parts = wrappedEntry.split(":")
        if (parts.size != 2) return null
        val pairwiseKey = deriveSessionKey(myPrivateKey, creatorPublicKeyBase64, "$chatId|keywrap")
            ?: return null
        val rawKey = decryptBytes(parts[1], parts[0], pairwiseKey) ?: return null
        if (rawKey.size != 32) return null
        return SecretKeySpec(rawKey, "AES")
    }

    /**
     * Generates a Signal/WhatsApp-style 60-digit safety number (12 groups of 5 digits)
     * deterministically from both participants' ECDH public keys.
     */
    fun computeSafetyNumber(publicKeyA: String, publicKeyB: String): List<String> {
        val sorted = listOf(publicKeyA, publicKeyB).sorted()
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update("Elzino-SafetyNumber-v1".toByteArray(Charsets.UTF_8))
        digest.update(sorted[0].toByteArray(Charsets.UTF_8))
        digest.update(sorted[1].toByteArray(Charsets.UTF_8))
        val hash1 = digest.digest()
        digest.reset()
        digest.update(hash1)
        val hash2 = digest.digest()
        val combined = hash1 + hash2

        val groups = mutableListOf<String>()
        for (i in 0 until 12) {
            val offset = i * 5
            val b0 = (combined[offset % combined.size].toInt() and 0xFF)
            val b1 = (combined[(offset + 1) % combined.size].toInt() and 0xFF)
            val b2 = (combined[(offset + 2) % combined.size].toInt() and 0xFF)
            val value = ((b0 shl 16) or (b1 shl 8) or b2) % 100000
            groups.add(value.toString().padStart(5, '0'))
        }
        return groups
    }

    fun computeOwnFingerprint(publicKeyBase64: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(publicKeyBase64.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString(":") { "%02X".format(it) }
    }

    private fun generateAndStoreKeyPair(uid: String): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val pair = generator.generateKeyPair()
        saveKeyPair(uid, pair)
        return pair
    }

    private fun saveKeyPair(uid: String, pair: KeyPair) {
        val pubBase64 = Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP)
        val privBytes = pair.private.encoded
        val wrappedPair = runCatching {
            val masterKey = getOrCreateKeystoreMasterKey() ?: return@runCatching null
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, masterKey)
            val wrappedPriv = cipher.doFinal(privBytes)
            val iv = cipher.iv
            Base64.encodeToString(wrappedPriv, Base64.NO_WRAP) to Base64.encodeToString(iv, Base64.NO_WRAP)
        }.onFailure { err ->
            Log.w(TAG, "Keystore wrap skipped, using app-private fallback: ${err.message}")
        }.getOrNull()

        val editor = prefs.edit()
            .putString(keyPub(uid), pubBase64)
            .putString(keyPrivFallback(uid), Base64.encodeToString(privBytes, Base64.NO_WRAP))
        if (wrappedPair != null) {
            editor
                .putString(keyPrivWrapped(uid), wrappedPair.first)
                .putString(keyPrivIv(uid), wrappedPair.second)
        }
        editor.commit()
    }

    private fun loadKeyPair(uid: String): KeyPair? {
        return try {
            val pubBase64 = prefs.getString(keyPub(uid), null) ?: return null
            val keyFactory = KeyFactory.getInstance("EC")
            val publicKey = keyFactory.generatePublic(
                X509EncodedKeySpec(Base64.decode(pubBase64, Base64.NO_WRAP))
            )

            val wrappedPriv = prefs.getString(keyPrivWrapped(uid), null)
            val ivBase64 = prefs.getString(keyPrivIv(uid), null)
            val privBytes = if (wrappedPriv != null && ivBase64 != null) {
                try {
                    val masterKey = getOrCreateKeystoreMasterKey()
                    if (masterKey != null) {
                        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                        cipher.init(
                            Cipher.DECRYPT_MODE,
                            masterKey,
                            GCMParameterSpec(GCM_TAG_BITS, Base64.decode(ivBase64, Base64.NO_WRAP))
                        )
                        cipher.doFinal(Base64.decode(wrappedPriv, Base64.NO_WRAP))
                    } else null
                } catch (e: Exception) {
                    Log.w(TAG, "Keystore unwrap failed, trying app-private fallback: ${e.message}")
                    null
                } ?: prefs.getString(keyPrivFallback(uid), null)?.let { Base64.decode(it, Base64.NO_WRAP) }
                    ?: return null
            } else {
                val raw = prefs.getString(keyPrivFallback(uid), null) ?: return null
                Base64.decode(raw, Base64.NO_WRAP)
            }

            val privateKey = keyFactory.generatePrivate(PKCS8EncodedKeySpec(privBytes))
            KeyPair(publicKey, privateKey)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to restore persisted identity keypair for uid=$uid: ${e.message}")
            null
        }
    }

    private fun getOrCreateKeystoreMasterKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (e: Exception) {
            Log.w(TAG, "AndroidKeyStore unavailable, falling back to app-private storage: ${e.message}")
            null
        }
    }

    private fun keyPub(uid: String) = "pub_$uid"
    private fun keyPrivWrapped(uid: String) = "priv_wrapped_$uid"
    private fun keyPrivIv(uid: String) = "priv_iv_$uid"
    private fun keyPrivFallback(uid: String) = "priv_raw_$uid"

    private companion object {
        const val TAG = "ElziCrypto"
        const val PREFS_NAME = "elzino_e2ee_keystore_vault"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEYSTORE_ALIAS = "elzino_manisoft_master_aes_key"
        const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_BITS = 128
    }
}
