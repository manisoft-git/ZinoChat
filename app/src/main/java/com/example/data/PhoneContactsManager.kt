package com.example.data

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class DeviceContact(
    val id: String,
    val name: String,
    val displayNumber: String,
    val normalizedNumber: String,
    val phoneHash: String,
    val shortHash: String?,
)

data class MatchedElziContact(
    val contactName: String,
    val contactNumber: String,
    val profile: DirectoryProfile,
)

/**
 * Privacy-preserving local phone book reader, deterministic SHA-256 phone hasher,
 * and Play-compliant app-attached invite sharer for Elzi.
 *
 * Raw phone numbers from the device contact book NEVER leave the device:
 * only salted SHA-256 hashes are queried against /phone_directory/{hash}.
 */
object PhoneContactsManager {

    private const val HASH_DOMAIN_FULL = "elzi:phone:full:v1:"
    private const val HASH_DOMAIN_SHORT = "elzi:phone:short10:v1:"

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Strips formatting characters and produces a canonical phone string (leading '+' preserved if present).
     * Returns empty string if the input has fewer than 7 digits or more than 15 digits.
     */
    fun normalizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasLeadingPlus = trimmed.startsWith("+")
        val digitsOnly = buildString(trimmed.length) {
            for (ch in trimmed) {
                if (ch in '0'..'9') append(ch)
            }
        }
        if (digitsOnly.length < 7 || digitsOnly.length > 15) return ""
        // Handle international "00..." prefix cleanly as "+"
        return when {
            hasLeadingPlus -> "+$digitsOnly"
            digitsOnly.startsWith("00") && digitsOnly.length >= 9 -> "+${digitsOnly.drop(2)}"
            else -> digitsOnly
        }
    }

    fun digitsOnly(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            if (ch in '0'..'9') append(ch)
        }
    }

    fun isValidPhoneInput(raw: String): Boolean = normalizePhoneNumber(raw).isNotEmpty()

    /**
     * Computes the full normalized SHA-256 hash (64-char hex, safe as Firestore doc ID).
     */
    fun computeFullPhoneHash(normalizedOrRaw: String): String? {
        val normalized = normalizePhoneNumber(normalizedOrRaw)
        if (normalized.isEmpty()) return null
        val canonicalDigits = digitsOnly(normalized)
        return sha256Hex("$HASH_DOMAIN_FULL$canonicalDigits")
    }

    /**
     * Computes a secondary SHA-256 hash over the last 10 digits so contacts saved locally
     * without a country code (e.g. "555-123-4567") match E.164 accounts ("+1 555-123-4567").
     */
    fun computeShortPhoneHash(normalizedOrRaw: String): String? {
        val normalized = normalizePhoneNumber(normalizedOrRaw)
        if (normalized.isEmpty()) return null
        val digits = digitsOnly(normalized)
        if (digits.length < 10) return null
        val last10 = digits.takeLast(10)
        return sha256Hex("$HASH_DOMAIN_SHORT$last10")
    }

    fun allHashesForPhone(normalizedOrRaw: String): List<String> {
        return listOfNotNull(
            computeFullPhoneHash(normalizedOrRaw),
            computeShortPhoneHash(normalizedOrRaw),
        ).distinct()
    }

    fun maskPhoneForDisplay(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return "Not linked"
        val digits = digitsOnly(clean)
        if (digits.length <= 4) return clean
        val prefix = if (clean.startsWith("+")) "+${digits.take(2)} " else ""
        return "${prefix}•••• ${digits.takeLast(4)}"
    }

    internal fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            hex.append(String.format("%02x", b))
        }
        return hex.toString()
    }

    /**
     * Reads device phone contacts safely on Dispatchers.IO when READ_CONTACTS is granted.
     * Deduplicates by canonical digits so each friend appears once.
     */
    suspend fun readDeviceContacts(context: Context): List<DeviceContact> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission(context)) return@withContext emptyList()
        val seenByDigits = LinkedHashMap<String, DeviceContact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone._ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    val normalized = normalizePhoneNumber(rawNumber)
                    if (normalized.isEmpty()) continue
                    val canonicalDigits = digitsOnly(normalized)
                    val dedupeKey = if (canonicalDigits.length >= 10) canonicalDigits.takeLast(10) else canonicalDigits
                    if (seenByDigits.containsKey(dedupeKey)) continue

                    val rawName = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val displayName = rawName.ifBlank { rawNumber.trim() }
                    val phoneHash = computeFullPhoneHash(normalized) ?: continue
                    val shortHash = computeShortPhoneHash(normalized)
                    val contactId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty().ifBlank { dedupeKey } else dedupeKey

                    seenByDigits[dedupeKey] = DeviceContact(
                        id = contactId,
                        name = displayName.take(60),
                        displayNumber = rawNumber.trim().take(28),
                        normalizedNumber = normalized,
                        phoneHash = phoneHash,
                        shortHash = shortHash,
                    )
                    if (seenByDigits.size >= 400) break
                }
            }
        }.onFailure { err ->
            Log.w("PhoneContactsManager", "Unable to query device contacts: ${err.localizedMessage}")
        }
        seenByDigits.values.sortedBy { it.name.lowercase() }
    }

    /**
     * Builds the personalized Elzi invite copy including the sender's handle and official download link.
     */
    fun buildInviteText(
        contactName: String?,
        senderHandle: String?,
        downloadUrl: String?,
    ): String {
        val greeting = if (!contactName.isNullOrBlank()) "Hey ${contactName.trim().substringBefore(" ")}!" else "Hey!"
        val handleLine = if (!senderHandle.isNullOrBlank()) "\nAdd me on Elzi as @$senderHandle" else ""
        val cleanUrl = downloadUrl?.trim().orEmpty()
        val linkLine = if (cleanUrl.startsWith("https://", ignoreCase = true)) {
            "\nDownload Elzi: $cleanUrl"
        } else {
            "\nInstall the attached Elzi app file to start chatting securely with me!"
        }
        return "$greeting Join me on Elzi — a fast, private, end-to-end encrypted messenger from Mani\$oft!$handleLine$linkLine"
    }

    /**
     * Stages a copy of Elzi's own installed base APK into cacheDir/shared_invites/Elzi-App.apk
     * so it can be attached cleanly via FileProvider in Android's standard Share Sheet.
     * Uses zero prohibited permissions (no REQUEST_INSTALL_PACKAGES, no DCL).
     */
    private fun stageInstalledAppApkUri(context: Context): Uri? {
        return runCatching {
            val sourcePath = context.applicationInfo?.publicSourceDir
                ?: context.applicationInfo?.sourceDir
                ?: return null
            val sourceFile = File(sourcePath)
            if (!sourceFile.exists() || !sourceFile.canRead() || sourceFile.length() <= 0L) return null

            val outDir = File(context.cacheDir, "shared_invites").apply { mkdirs() }
            val destFile = File(outDir, "Elzi-v${BuildConfig.VERSION_NAME}.apk")
            if (!destFile.exists() || destFile.length() != sourceFile.length()) {
                // Clean up older staged APK versions to keep cache tiny
                outDir.listFiles()?.forEach { old -> if (old.name != destFile.name) old.delete() }
                sourceFile.inputStream().use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }
            }
            FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                destFile,
            )
        }.onFailure { err ->
            Log.w("PhoneContactsManager", "APK staging fallback to text invite: ${err.localizedMessage}")
        }.getOrNull()
    }

    /**
     * Launches Android's Share Sheet containing BOTH the Elzi app package (when available)
     * and the personalized invite message + official link.
     * Returns true if the Elzi APK package was attached, false if shared as text/link fallback.
     */
    fun shareElziAppInvite(
        context: Context,
        contactName: String? = null,
        senderHandle: String? = null,
        downloadUrl: String? = null,
        attachAppFile: Boolean = true,
    ): Boolean {
        val inviteText = buildInviteText(contactName, senderHandle, downloadUrl)
        val apkUri = if (attachAppFile) stageInstalledAppApkUri(context) else null
        val intent = if (apkUri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_SUBJECT, "Join me on Elzi (App Included)")
                putExtra(Intent.EXTRA_TEXT, inviteText)
                putExtra(Intent.EXTRA_STREAM, apkUri)
                clipData = ClipData.newRawUri("Elzi App", apkUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Join me on Elzi")
                putExtra(Intent.EXTRA_TEXT, inviteText)
            }
        }
        val title = if (!contactName.isNullOrBlank()) {
            "Invite ${contactName.trim()} to Elzi"
        } else {
            "Share Elzi App & Invite"
        }
        runCatching {
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
        return apkUri != null
    }

    /**
     * Opens the user's SMS app pre-addressed to a contact via zero-permission smsto: intent.
     */
    fun openSmsInvite(
        context: Context,
        phoneNumber: String,
        contactName: String?,
        senderHandle: String?,
        downloadUrl: String?,
    ) {
        val inviteText = buildInviteText(contactName, senderHandle, downloadUrl)
        val uri = Uri.parse("smsto:${Uri.encode(phoneNumber)}")
        val smsIntent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", inviteText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(smsIntent)
        }.onFailure {
            shareElziAppInvite(
                context = context,
                contactName = contactName,
                senderHandle = senderHandle,
                downloadUrl = downloadUrl,
                attachAppFile = true,
            )
        }
    }
}
