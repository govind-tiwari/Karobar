package com.example.ocr

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import com.example.domain.GstCalculator
import com.example.domain.IndianStates
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

data class ParsedOcrLine(
  val name: String,
  val qtyMilli: Long,
  val ratePaise: Long,
)

data class ParsedBillDraft(
  val rawText: String,
  val detectedGstin: String = "",
  val detectedPartyName: String = "",
  val detectedInvoiceNumber: String = "",
  val detectedTotalPaise: Long = 0L,
  val detectedLines: List<ParsedOcrLine> = emptyList(),
)

data class DeviceContactEntry(
  val name: String,
  val phone: String,
)

object OnDeviceOcrAndVoiceParser {

  /**
   * Free on-device ML Kit OCR text extraction from a local image URI.
   */
  suspend fun recognizeImageUri(context: Context, uri: Uri): Result<ParsedBillDraft> {
    return try {
      val image = InputImage.fromFilePath(context, uri)
      val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
      val text =
        suspendCancellableCoroutine<String> { cont ->
          recognizer.process(image)
            .addOnSuccessListener { visionText ->
              if (cont.isActive) cont.resume(visionText.text)
            }
            .addOnFailureListener { e ->
              if (cont.isActive) cont.resume("ERROR:${e.message}")
            }
        }
      if (text.startsWith("ERROR:")) {
        Result.failure(IllegalStateException(text.removePrefix("ERROR:")))
      } else {
        Result.success(parseBillText(text))
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  /**
   * Deterministic parser for OCR invoice text (GSTIN, invoice #, total, candidate lines).
   */
  fun parseBillText(raw: String): ParsedBillDraft {
    val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val gstinMatch = Regex("\\b[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]\\b").find(raw.uppercase())
    val gstin = gstinMatch?.value?.takeIf { IndianStates.isValidGstin(it) } ?: ""

    val invMatch =
      Regex("(?i)(?:inv(?:oice)?\\s*(?:no|#|number)?[:\\s-]*)([A-Z0-9/-]{3,20})").find(raw)
    val invNo = invMatch?.groupValues?.getOrNull(1)?.trim() ?: ""

    val totalMatch =
      Regex("(?i)(?:grand\\s*total|net\\s*amount|total\\s*payable|total)[:\\s₹Rs.]*([0-9,]+(?:\\.[0-9]{1,2})?)")
        .findAll(raw)
        .lastOrNull()
    val totalPaise = totalMatch?.groupValues?.getOrNull(1)?.let { GstCalculator.parseRupeesToPaise(it) } ?: 0L

    val partyName = lines.firstOrNull { l ->
      l.length in 3..50 &&
        !l.contains("TAX INVOICE", ignoreCase = true) &&
        !l.contains("BILL OF SUPPLY", ignoreCase = true) &&
        !l.contains("GSTIN", ignoreCase = true) &&
        l.any { it.isLetter() }
    } ?: ""

    val parsedItems = mutableListOf<ParsedOcrLine>()
    val itemRx = Regex("^([A-Za-z][A-Za-z0-9\\s-]{2,35})\\s+(\\d+(?:\\.\\d+)?)\\s+(?:x|@|\\*)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)$")
    for (l in lines) {
      val m = itemRx.find(l) ?: continue
      val itemName = m.groupValues[1].trim()
      val qty = GstCalculator.parseQtyToMilli(m.groupValues[2])
      val rate = GstCalculator.parseRupeesToPaise(m.groupValues[3])
      if (qty > 0L && rate > 0L && !itemName.contains("total", ignoreCase = true)) {
        parsedItems += ParsedOcrLine(itemName, qty, rate)
      }
    }

    return ParsedBillDraft(
      rawText = raw,
      detectedGstin = gstin,
      detectedPartyName = partyName,
      detectedInvoiceNumber = invNo,
      detectedTotalPaise = totalPaise,
      detectedLines = parsedItems,
    )
  }

  /**
   * Free deterministic Voice-to-Invoice parser for Android SpeechRecognizer transcripts.
   * Examples:
   *  - "Ramesh Traders 5 kg sugar at 45 rupees and 2 box oil at 150"
   *  - "2 pcs brass valve 500 for Shree Enterprises"
   */
  fun parseVoiceTranscript(transcript: String): ParsedBillDraft {
    val clean = transcript.trim()
    if (clean.isEmpty()) return ParsedBillDraft(rawText = "")

    var partyName = ""
    var working = clean

    val forPartyMatch = Regex("(?i)\\b(?:for|to|party|customer)\\s+([A-Za-z][A-Za-z0-9\\s]{1,40})$").find(working)
    if (forPartyMatch != null) {
      partyName = forPartyMatch.groupValues[1].trim()
      working = working.removeRange(forPartyMatch.range).trim()
    } else {
      val prefixPartyMatch = Regex("(?i)^([A-Za-z][A-Za-z\\s]{2,30})\\s+(?=\\d)").find(working)
      if (prefixPartyMatch != null) {
        partyName = prefixPartyMatch.groupValues[1].trim()
        working = working.removeRange(prefixPartyMatch.range).trim()
      }
    }

    val segments = working.split(Regex("(?i)\\s+(?:and|comma|,)\\s+"))
    val items = mutableListOf<ParsedOcrLine>()
    val segRx =
      Regex("(?i)^(\\d+(?:\\.\\d+)?)\\s*(?:pcs|nos|kg|gm|ltr|ml|box|bag|pkt|unit|units|pieces?)?\\s+([A-Za-z][A-Za-z0-9\\s-]{1,35}?)(?:\\s+(?:at|@|for|rate|rs|rupees|₹)\\s*(\\d+(?:\\.\\d{1,2})?)(?:\\s*(?:rs|rupees|each|per\\s+unit))?)?$")

    for (seg in segments) {
      val s = seg.trim()
      val m = segRx.find(s)
      if (m != null) {
        val qty = GstCalculator.parseQtyToMilli(m.groupValues[1]).coerceAtLeast(1000L)
        val name = m.groupValues[2].trim().replaceFirstChar { it.titlecase(Locale.ENGLISH) }
        val rateStr = m.groupValues[3]
        val rate = if (rateStr.isNotBlank()) GstCalculator.parseRupeesToPaise(rateStr) else 0L
        items += ParsedOcrLine(name, qty, rate)
      }
    }

    return ParsedBillDraft(
      rawText = clean,
      detectedPartyName = partyName,
      detectedLines = items,
    )
  }

  /**
   * Reads Android device contacts cleanly via ContactsContract (requires READ_CONTACTS permission).
   */
  suspend fun readDeviceContacts(context: Context): List<DeviceContactEntry> =
    withContext(Dispatchers.IO) {
      val map = linkedMapOf<String, String>()
      try {
        context.contentResolver.query(
          ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
          arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
          ),
          null,
          null,
          "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
        )?.use { cursor ->
          val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
          val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
          while (cursor.moveToNext() && map.size < 500) {
            val name = cursor.getString(nameIdx)?.trim().orEmpty()
            val phone = cursor.getString(numIdx)?.replace(Regex("[^0-9+]"), "")?.takeLast(15).orEmpty()
            if (name.isNotBlank() && phone.length >= 7 && !map.containsKey(phone)) {
              map[phone] = name
            }
          }
        }
      } catch (_: Exception) {
      }
      map.entries.map { (phone, name) -> DeviceContactEntry(name = name, phone = phone) }
    }
}
