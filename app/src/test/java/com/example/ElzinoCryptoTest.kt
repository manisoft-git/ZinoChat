package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.isSha1ConfigError
import com.example.crypto.ElzinoCryptoManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ElzinoCryptoTest {

    private fun newManager(): ElzinoCryptoManager {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return ElzinoCryptoManager(context)
    }

    @Test
    fun `two phones derive identical chat key regardless of participant ordering and decrypt text and emojis`() {
        val phoneA = newManager()
        val phoneB = newManager()

        val uidAlice = "uid_alice_phone_1"
        val uidBob = "uid_bob_phone_2"
        val chatId = "dm_${uidAlice}_${uidBob}"

        val keyOnPhoneA = phoneA.deriveChatSessionKey(chatId, listOf(uidAlice, uidBob))
        val keyOnPhoneB = phoneB.deriveChatSessionKey(chatId, listOf(uidBob, uidAlice))

        assertArrayEquals(keyOnPhoneA.encoded, keyOnPhoneB.encoded)

        val originalMessage = "Hey! Did this arrive cleanly on your phone? \uD83C\uDF38\u2728"
        val encrypted = phoneA.encryptText(originalMessage, keyOnPhoneA)
        val decryptedOnPhoneB = phoneB.decryptText(
            encrypted.ciphertextBase64,
            encrypted.ivBase64,
            keyOnPhoneB,
        )

        assertEquals(originalMessage, decryptedOnPhoneB)
    }

    @Test
    fun `reinstall with fresh device storage still decrypts prior messages and binary media`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val beforeReinstall = ElzinoCryptoManager(context)

        val chatId = "dm_userA_userB"
        val participants = listOf("userA", "userB")

        val keyBefore = beforeReinstall.deriveChatSessionKey(chatId, participants)
        val encryptedMsg = beforeReinstall.encryptText("Saved before reinstall", keyBefore)
        val mediaBytes = ByteArray(1024) { idx -> ((idx * 31) and 0xFF).toByte() }
        val encryptedMedia = beforeReinstall.encryptBytes(mediaBytes, keyBefore)

        // Wipe local prefs to simulate complete uninstall + reinstall on a new phone
        context.getSharedPreferences("elzino_e2ee_keystore_vault", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val afterReinstall = ElzinoCryptoManager(context)
        val keyAfter = afterReinstall.deriveChatSessionKey(chatId, participants.reversed())

        assertEquals(
            "Saved before reinstall",
            afterReinstall.decryptText(encryptedMsg.ciphertextBase64, encryptedMsg.ivBase64, keyAfter),
        )
        assertArrayEquals(
            mediaBytes,
            afterReinstall.decryptBytes(encryptedMedia.ciphertextBase64, encryptedMedia.ivBase64, keyAfter),
        )
    }

    @Test
    fun `three phone group chat decrypts identically across all members`() {
        val phone1 = newManager()
        val phone2 = newManager()
        val phone3 = newManager()

        val groupId = "grp_manisoft_squad_01"
        val key1 = phone1.deriveChatSessionKey(groupId, listOf("u1", "u2", "u3"))
        val key2 = phone2.deriveChatSessionKey(groupId, listOf("u3", "u1", "u2"))
        val key3 = phone3.deriveChatSessionKey(groupId, listOf("u2", "u3", "u1", "u2"))

        val payload = phone1.encryptText("Group check-in from phone 1", key1)

        assertEquals(
            "Group check-in from phone 1",
            phone2.decryptText(payload.ciphertextBase64, payload.ivBase64, key2),
        )
        assertEquals(
            "Group check-in from phone 1",
            phone3.decryptText(payload.ciphertextBase64, payload.ivBase64, key3),
        )
    }

    @Test
    fun `identical plaintexts use fresh random IVs and different ciphertexts`() {
        val manager = newManager()
        val key = manager.deriveChatSessionKey("dm_a_b", listOf("a", "b"))

        val first = manager.encryptText("Hello Elzino", key)
        val second = manager.encryptText("Hello Elzino", key)

        assertNotEquals(first.ivBase64, second.ivBase64)
        assertNotEquals(first.ciphertextBase64, second.ciphertextBase64)
        assertEquals("Hello Elzino", manager.decryptText(first.ciphertextBase64, first.ivBase64, key))
        assertEquals("Hello Elzino", manager.decryptText(second.ciphertextBase64, second.ivBase64, key))
    }

    @Test
    fun `different chatId or participants cannot decrypt another chats ciphertext`() {
        val manager = newManager()
        val realKey = manager.deriveChatSessionKey("dm_alice_bob", listOf("alice", "bob"))
        val wrongChatKey = manager.deriveChatSessionKey("dm_alice_charlie", listOf("alice", "bob"))
        val wrongMemberKey = manager.deriveChatSessionKey("dm_alice_bob", listOf("alice", "eve"))

        val encrypted = manager.encryptText("Private note", realKey)

        assertNull(manager.decryptText(encrypted.ciphertextBase64, encrypted.ivBase64, wrongChatKey))
        assertNull(manager.decryptText(encrypted.ciphertextBase64, encrypted.ivBase64, wrongMemberKey))
    }

    @Test
    fun `sha1 error detection flags keystore and developer errors without false positives`() {
        assertTrue(isSha1ConfigError("DEVELOPER_ERROR (10): SHA-1 mismatch"))
        assertTrue(isSha1ConfigError("Register your keystore SHA-1 in Firebase Console"))
        assertTrue(isSha1ConfigError("16: Account reauth failed."))
        assertFalse(isSha1ConfigError("Network timeout while signing in"))
        assertFalse(isSha1ConfigError(null))
    }
}
