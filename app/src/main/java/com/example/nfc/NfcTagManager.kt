package com.example.nfc

import android.content.Intent
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import com.example.core.NfcTagDraft
import com.example.core.NfcTagType
import java.nio.charset.StandardCharsets

sealed interface NfcOpResult {
    data class WriteSuccess(val bytesWritten: Int, val maxBytes: Int, val verified: Boolean) : NfcOpResult
    data class ReadSuccess(
        val summary: String,
        val rawPayload: String,
        val tagType: String,
        val bytesUsed: Int,
        val maxBytes: Int,
        val isWritable: Boolean
    ) : NfcOpResult
    data class Error(val message: String) : NfcOpResult
}

object NfcTagManager {

    private val upiRegex = Regex("^[a-zA-Z0-9._\\-]{2,}@[a-zA-Z0-9.\\-]{2,}$")

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun normalizePhone(raw: String): String {
        return raw.trim().filter { it.isDigit() || it == '+' }
    }

    fun buildUpiUri(upiId: String, payeeName: String): String {
        val pa = Uri.encode(upiId.trim())
        val pn = payeeName.trim()
        return if (pn.isNotBlank()) {
            "upi://pay?pa=$pa&pn=${Uri.encode(pn)}"
        } else {
            "upi://pay?pa=$pa"
        }
    }

    fun buildVCard(name: String, phone: String, emailOrLink: String): String {
        val cleanName = name.trim().replace("\n", " ")
        val cleanPhone = normalizePhone(phone)
        val cleanExtra = emailOrLink.trim().replace("\n", " ")
        return buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:$cleanName")
            if (cleanPhone.isNotBlank()) appendLine("TEL:$cleanPhone")
            if (cleanExtra.isNotBlank()) {
                if (cleanExtra.contains("@") && !cleanExtra.contains("://")) {
                    appendLine("EMAIL:$cleanExtra")
                } else {
                    appendLine("URL:${normalizeUrl(cleanExtra)}")
                }
            }
            append("END:VCARD")
        }
    }

    fun validate(draft: NfcTagDraft): String? {
        val p = draft.primaryValue.trim()
        return when (draft.type) {
            NfcTagType.LINK -> {
                if (p.isBlank()) "Enter a website or social profile link."
                else {
                    val uri = runCatching { Uri.parse(normalizeUrl(p)) }.getOrNull()
                    if (uri?.host.isNullOrBlank() || !uri!!.host!!.contains(".")) {
                        "Enter a valid link (e.g. instagram.com/yourname)."
                    } else null
                }
            }
            NfcTagType.UPI -> {
                if (p.isBlank()) "Enter your UPI ID (e.g. name@okaxis)."
                else if (!upiRegex.matches(p)) "UPI ID should look like name@bank."
                else null
            }
            NfcTagType.PHONE -> {
                val digits = normalizePhone(p).filter { it.isDigit() }
                if (digits.length < 7) "Enter a valid phone number (at least 7 digits)."
                else null
            }
            NfcTagType.NOTE -> {
                if (p.isBlank()) "Enter a short note to store on the tag." else null
            }
            NfcTagType.CONTACT -> {
                if (p.isBlank()) "Enter a display name for the contact card."
                else if (draft.secondaryValue.isBlank() && draft.tertiaryValue.isBlank()) {
                    "Add a phone number, email, or link."
                } else null
            }
        }
    }

    fun previewSummary(draft: NfcTagDraft): String {
        val p = draft.primaryValue.trim()
        if (p.isBlank()) {
            return when (draft.type) {
                NfcTagType.LINK -> "Add a link to preview what tapping opens"
                NfcTagType.UPI -> "Add a UPI ID to preview payment link"
                NfcTagType.PHONE -> "Add a phone number to preview dial action"
                NfcTagType.NOTE -> "Add a note to store on the back of meeki"
                NfcTagType.CONTACT -> "Add your name and contact details"
            }
        }
        return when (draft.type) {
            NfcTagType.LINK -> "Opens: ${normalizeUrl(p)}"
            NfcTagType.UPI -> {
                val who = draft.secondaryValue.trim()
                if (who.isNotBlank()) "UPI Pay: $p ($who)" else "UPI Pay: $p"
            }
            NfcTagType.PHONE -> "Dials: ${normalizePhone(p)}"
            NfcTagType.NOTE -> "Shows: \"$p\""
            NfcTagType.CONTACT -> {
                val parts = listOfNotNull(
                    p,
                    draft.secondaryValue.trim().takeIf { it.isNotBlank() },
                    draft.tertiaryValue.trim().takeIf { it.isNotBlank() }
                )
                "Saves card: ${parts.joinToString(" · ")}"
            }
        }
    }

    fun encodeMessage(draft: NfcTagDraft): NdefMessage {
        val record = when (draft.type) {
            NfcTagType.LINK -> NdefRecord.createUri(normalizeUrl(draft.primaryValue))
            NfcTagType.UPI -> NdefRecord.createUri(buildUpiUri(draft.primaryValue, draft.secondaryValue))
            NfcTagType.PHONE -> NdefRecord.createUri("tel:${normalizePhone(draft.primaryValue)}")
            NfcTagType.NOTE -> NdefRecord.createTextRecord("en", draft.primaryValue.trim())
            NfcTagType.CONTACT -> {
                val vcf = buildVCard(draft.primaryValue, draft.secondaryValue, draft.tertiaryValue)
                NdefRecord.createMime("text/vcard", vcf.toByteArray(StandardCharsets.UTF_8))
            }
        }
        return NdefMessage(arrayOf(record))
    }

    fun estimateByteSize(draft: NfcTagDraft): Int {
        if (draft.primaryValue.isBlank()) return 0
        return try {
            encodeMessage(draft).toByteArray().size
        } catch (_: Exception) {
            0
        }
    }

    fun buildPreviewIntent(draft: NfcTagDraft): Intent? {
        if (validate(draft) != null) return null
        return when (draft.type) {
            NfcTagType.LINK -> Intent(Intent.ACTION_VIEW, Uri.parse(normalizeUrl(draft.primaryValue)))
            NfcTagType.UPI -> Intent(Intent.ACTION_VIEW, Uri.parse(buildUpiUri(draft.primaryValue, draft.secondaryValue)))
            NfcTagType.PHONE -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:${normalizePhone(draft.primaryValue)}"))
            NfcTagType.NOTE, NfcTagType.CONTACT -> null
        }
    }

    fun writeTag(tag: Tag, message: NdefMessage): NfcOpResult {
        val needed = message.toByteArray().size
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            return try {
                ndef.connect()
                if (!ndef.isWritable) {
                    return NfcOpResult.Error("This NFC tag is locked (read-only) and cannot be updated.")
                }
                if (needed > ndef.maxSize) {
                    return NfcOpResult.Error("Too large ($needed B) for this tag (${ndef.maxSize} B max). Shorten your content.")
                }
                ndef.writeNdefMessage(message)
                val verified = try {
                    val back = ndef.ndefMessage
                    back != null && back.toByteArray().contentEquals(message.toByteArray())
                } catch (_: Exception) {
                    false
                }
                NfcOpResult.WriteSuccess(bytesWritten = needed, maxBytes = ndef.maxSize, verified = verified)
            } catch (_: Exception) {
                NfcOpResult.Error("Tag moved away too quickly. Hold steady for 1 second and try again.")
            } finally {
                try { ndef.close() } catch (_: Exception) {}
            }
        }

        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            return try {
                formatable.connect()
                formatable.format(message)
                NfcOpResult.WriteSuccess(bytesWritten = needed, maxBytes = needed, verified = false)
            } catch (_: Exception) {
                NfcOpResult.Error("Could not format this blank NFC tag. Try holding it steady.")
            } finally {
                try { formatable.close() } catch (_: Exception) {}
            }
        }

        return NfcOpResult.Error("This tag does not support NDEF (recommended: NTAG213/215/216).")
    }

    fun clearTag(tag: Tag): NfcOpResult {
        val emptyMsg = NdefMessage(arrayOf(NdefRecord(NdefRecord.TNF_EMPTY, null, null, null)))
        return writeTag(tag, emptyMsg)
    }

    fun readTag(tag: Tag): NfcOpResult {
        val ndef = Ndef.get(tag)
            ?: return NfcOpResult.Error("Tag has no NDEF data yet (blank or unsupported tag).")
        return try {
            ndef.connect()
            val message = ndef.ndefMessage ?: ndef.cachedNdefMessage
            val maxSize = ndef.maxSize
            val writable = ndef.isWritable
            val techLabel = ndef.type?.substringAfterLast(".")?.ifBlank { "NDEF" } ?: "NDEF"
            if (message == null || message.records.isEmpty() ||
                message.records.all { it.tnf == NdefRecord.TNF_EMPTY }
            ) {
                return NfcOpResult.ReadSuccess(
                    summary = "Tag is currently empty",
                    rawPayload = "",
                    tagType = techLabel,
                    bytesUsed = 0,
                    maxBytes = maxSize,
                    isWritable = writable
                )
            }
            val decoded = decodeFirstRecord(message.records.first())
            NfcOpResult.ReadSuccess(
                summary = decoded.first,
                rawPayload = decoded.second,
                tagType = techLabel,
                bytesUsed = message.toByteArray().size,
                maxBytes = maxSize,
                isWritable = writable
            )
        } catch (_: Exception) {
            NfcOpResult.Error("Could not read the NFC tag. Hold your phone steady and try again.")
        } finally {
            try { ndef.close() } catch (_: Exception) {}
        }
    }

    private fun decodeFirstRecord(record: NdefRecord): Pair<String, String> {
        return when {
            record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_URI) -> {
                val uri = record.toUri()?.toString().orEmpty()
                val label = when {
                    uri.startsWith("upi://", ignoreCase = true) -> "UPI Payment Link"
                    uri.startsWith("tel:", ignoreCase = true) -> "Phone Call"
                    else -> "Web Link"
                }
                label to uri
            }
            record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT) -> {
                val payload = record.payload
                if (payload.isEmpty()) return "Quick Note" to ""
                val isUtf16 = (payload[0].toInt() and 0x80) != 0
                val langLen = payload[0].toInt() and 0x3F
                val charset = if (isUtf16) StandardCharsets.UTF_16 else StandardCharsets.UTF_8
                val text = if (payload.size > 1 + langLen) {
                    String(payload, 1 + langLen, payload.size - 1 - langLen, charset)
                } else ""
                "Quick Note" to text
            }
            record.tnf == NdefRecord.TNF_MIME_MEDIA &&
                String(record.type, StandardCharsets.US_ASCII).equals("text/vcard", ignoreCase = true) -> {
                "Contact Card (vCard)" to String(record.payload, StandardCharsets.UTF_8)
            }
            else -> {
                val fallback = String(record.payload, StandardCharsets.UTF_8).trim()
                "Custom NDEF Record" to fallback
            }
        }
    }
}
