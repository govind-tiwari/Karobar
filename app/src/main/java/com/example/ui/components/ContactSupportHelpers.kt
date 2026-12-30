package com.example.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.domain.KarobarBillingConfig
import com.example.ui.SupportStrings
import java.net.URLEncoder

/**
 * Official Karobar support contact details.
 * Reuses [KarobarBillingConfig] for the canonical WhatsApp number so there is a single source of truth.
 */
object KarobarSupportConfig {
  val WHATSAPP_NUMBER: String get() = KarobarBillingConfig.SUPPORT_WHATSAPP_NUMBER
  val WHATSAPP_DISPLAY: String get() = KarobarBillingConfig.SUPPORT_WHATSAPP_DISPLAY
  const val WHATSAPP_BASE_URL: String = "https://wa.me/919934309053"
  const val EMAIL_ADDRESS: String = "support@whishpertales.store"
  const val EMAIL_BASE_URL: String = "mailto:support@whishpertales.store"
  const val PHONE_NUMBER: String = "7903603102"
  const val PHONE_DISPLAY: String = "7903603102"
  const val PHONE_URI: String = "tel:7903603102"
}

enum class SupportCategory {
  FEATURE_CUSTOMISATION,
  NEW_FEATURE_SUGGESTION,
  TECHNICAL_ISSUE,
  GENERAL_QUERY,
  OTHER_ASSISTANCE,
}

fun SupportCategory.title(strings: SupportStrings): String = when (this) {
  SupportCategory.FEATURE_CUSTOMISATION -> strings.customisationTitle
  SupportCategory.NEW_FEATURE_SUGGESTION -> strings.suggestionTitle
  SupportCategory.TECHNICAL_ISSUE -> strings.technicalTitle
  SupportCategory.GENERAL_QUERY -> strings.generalTitle
  SupportCategory.OTHER_ASSISTANCE -> strings.otherTitle
}

fun SupportCategory.description(strings: SupportStrings): String = when (this) {
  SupportCategory.FEATURE_CUSTOMISATION -> strings.customisationDescription
  SupportCategory.NEW_FEATURE_SUGGESTION -> strings.suggestionDescription
  SupportCategory.TECHNICAL_ISSUE -> strings.technicalDescription
  SupportCategory.GENERAL_QUERY -> strings.generalDescription
  SupportCategory.OTHER_ASSISTANCE -> strings.otherDescription
}

data class SupportFormDraft(
  // Feature customisation
  val featureToCustomise: String = "",
  val currentBehaviour: String = "",
  val expectedBehaviour: String = "",
  val reasonNeeded: String = "",
  val additionalDetails: String = "",
  // New feature suggestion
  val featureName: String = "",
  val featureDescription: String = "",
  val problemSolved: String = "",
  val suggestionAdditionalDetails: String = "",
  // Technical issue
  val issueTitle: String = "",
  val issueDescription: String = "",
  val tryingToDo: String = "",
  val whatHappened: String = "",
  val whatExpected: String = "",
  // General query / Other assistance
  val topic: String = "",
  val message: String = "",
)

fun SupportFormDraft.isEmpty(): Boolean =
  featureToCustomise.isBlank() &&
    currentBehaviour.isBlank() &&
    expectedBehaviour.isBlank() &&
    reasonNeeded.isBlank() &&
    additionalDetails.isBlank() &&
    featureName.isBlank() &&
    featureDescription.isBlank() &&
    problemSolved.isBlank() &&
    suggestionAdditionalDetails.isBlank() &&
    issueTitle.isBlank() &&
    issueDescription.isBlank() &&
    tryingToDo.isBlank() &&
    whatHappened.isBlank() &&
    whatExpected.isBlank() &&
    topic.isBlank() &&
    message.isBlank()

enum class SupportField {
  FEATURE_TO_CUSTOMISE,
  CURRENT_BEHAVIOUR,
  EXPECTED_BEHAVIOUR,
  REASON_NEEDED,
  FEATURE_NAME,
  FEATURE_DESCRIPTION,
  PROBLEM_SOLVED,
  ISSUE_TITLE,
  ISSUE_DESCRIPTION,
  TRYING_TO_DO,
  WHAT_HAPPENED,
  WHAT_EXPECTED,
  MESSAGE,
}

/**
 * Returns the set of required [SupportField]s that are blank or whitespace-only for [category].
 */
fun validateSupportDraft(category: SupportCategory, draft: SupportFormDraft): Set<SupportField> =
  buildSet {
    when (category) {
      SupportCategory.FEATURE_CUSTOMISATION -> {
        if (draft.featureToCustomise.isBlank()) add(SupportField.FEATURE_TO_CUSTOMISE)
        if (draft.currentBehaviour.isBlank()) add(SupportField.CURRENT_BEHAVIOUR)
        if (draft.expectedBehaviour.isBlank()) add(SupportField.EXPECTED_BEHAVIOUR)
        if (draft.reasonNeeded.isBlank()) add(SupportField.REASON_NEEDED)
      }
      SupportCategory.NEW_FEATURE_SUGGESTION -> {
        if (draft.featureName.isBlank()) add(SupportField.FEATURE_NAME)
        if (draft.featureDescription.isBlank()) add(SupportField.FEATURE_DESCRIPTION)
        if (draft.problemSolved.isBlank()) add(SupportField.PROBLEM_SOLVED)
      }
      SupportCategory.TECHNICAL_ISSUE -> {
        if (draft.issueTitle.isBlank()) add(SupportField.ISSUE_TITLE)
        if (draft.issueDescription.isBlank()) add(SupportField.ISSUE_DESCRIPTION)
        if (draft.tryingToDo.isBlank()) add(SupportField.TRYING_TO_DO)
        if (draft.whatHappened.isBlank()) add(SupportField.WHAT_HAPPENED)
        if (draft.whatExpected.isBlank()) add(SupportField.WHAT_EXPECTED)
      }
      SupportCategory.GENERAL_QUERY,
      SupportCategory.OTHER_ASSISTANCE,
      -> {
        if (draft.message.isBlank()) add(SupportField.MESSAGE)
      }
    }
  }

/**
 * Pure RFC-3986 percent encoder for query parameters (works identically on JVM unit tests and Android).
 */
fun encodeSupportQueryParam(value: String): String =
  URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

fun buildSupportWhatsAppUrl(message: String? = null): String {
  if (message.isNullOrBlank()) return KarobarSupportConfig.WHATSAPP_BASE_URL
  return "${KarobarSupportConfig.WHATSAPP_BASE_URL}?text=${encodeSupportQueryParam(message)}"
}

fun buildSupportEmailUrl(subject: String? = null, body: String? = null): String {
  val params = buildList {
    if (!subject.isNullOrBlank()) add("subject=${encodeSupportQueryParam(subject)}")
    if (!body.isNullOrBlank()) add("body=${encodeSupportQueryParam(body)}")
  }
  return if (params.isEmpty()) {
    KarobarSupportConfig.EMAIL_BASE_URL
  } else {
    "${KarobarSupportConfig.EMAIL_BASE_URL}?${params.joinToString("&")}"
  }
}

fun buildSupportPhoneUrl(): String = KarobarSupportConfig.PHONE_URI

/**
 * Builds a clean, localized message body containing only the user's entered form fields.
 * Never attaches auth tokens, passwords, database paths, or private app state.
 */
fun buildSupportMessageBody(
  category: SupportCategory,
  draft: SupportFormDraft,
  s: SupportStrings,
): String {
  val lines = mutableListOf(
    s.msgGreeting,
    "",
    s.msgIntro,
    "",
    "${s.msgRequestTypeLabel}: ${category.title(s)}",
  )

  val detailLines = mutableListOf<String>()
  fun addDetail(label: String, value: String) {
    val trimmed = value.trim()
    if (trimmed.isNotEmpty()) {
      detailLines += "$label: $trimmed"
    }
  }

  when (category) {
    SupportCategory.FEATURE_CUSTOMISATION -> {
      addDetail(s.msgLabelFeature, draft.featureToCustomise)
      addDetail(s.msgLabelCurrentBehaviour, draft.currentBehaviour)
      addDetail(s.msgLabelExpectedBehaviour, draft.expectedBehaviour)
      addDetail(s.msgLabelReason, draft.reasonNeeded)
      addDetail(s.msgLabelAdditionalDetails, draft.additionalDetails)
    }
    SupportCategory.NEW_FEATURE_SUGGESTION -> {
      addDetail(s.msgLabelFeatureName, draft.featureName)
      addDetail(s.msgLabelDescription, draft.featureDescription)
      addDetail(s.msgLabelProblemSolved, draft.problemSolved)
      addDetail(s.msgLabelAdditionalDetails, draft.suggestionAdditionalDetails)
    }
    SupportCategory.TECHNICAL_ISSUE -> {
      addDetail(s.msgLabelIssueTitle, draft.issueTitle)
      addDetail(s.msgLabelDescription, draft.issueDescription)
      addDetail(s.msgLabelTryingToDo, draft.tryingToDo)
      addDetail(s.msgLabelWhatHappened, draft.whatHappened)
      addDetail(s.msgLabelWhatExpected, draft.whatExpected)
    }
    SupportCategory.GENERAL_QUERY,
    SupportCategory.OTHER_ASSISTANCE,
    -> {
      addDetail(s.msgLabelTopic, draft.topic)
      addDetail(s.msgLabelMessage, draft.message)
    }
  }

  if (detailLines.isNotEmpty()) {
    lines += ""
    lines.addAll(detailLines)
  }

  val closing = when (category) {
    SupportCategory.FEATURE_CUSTOMISATION -> s.msgCustomisationClosing
    SupportCategory.NEW_FEATURE_SUGGESTION -> s.msgSuggestionClosing
    SupportCategory.TECHNICAL_ISSUE,
    SupportCategory.GENERAL_QUERY,
    SupportCategory.OTHER_ASSISTANCE,
    -> s.msgClosing
  }

  lines += ""
  lines += closing

  return lines.joinToString("\n")
}

fun buildSupportEmailSubject(
  category: SupportCategory,
  draft: SupportFormDraft,
  s: SupportStrings,
): String {
  val base = "${s.msgEmailSubjectPrefix} - ${category.title(s)}"
  val summaryRaw = when (category) {
    SupportCategory.FEATURE_CUSTOMISATION -> draft.featureToCustomise
    SupportCategory.NEW_FEATURE_SUGGESTION -> draft.featureName
    SupportCategory.TECHNICAL_ISSUE -> draft.issueTitle
    SupportCategory.GENERAL_QUERY,
    SupportCategory.OTHER_ASSISTANCE,
    -> draft.topic
  }
  val summary = summaryRaw.replace(Regex("\\s+"), " ").trim()
  return if (summary.isNotEmpty()) "$base: $summary" else base
}

sealed class SupportLaunchResult {
  data object Launched : SupportLaunchResult()
  data object Unavailable : SupportLaunchResult()
}

fun buildSupportWhatsAppIntent(message: String? = null): Intent =
  Intent(Intent.ACTION_VIEW, Uri.parse(buildSupportWhatsAppUrl(message)))

fun buildSupportEmailIntent(subject: String? = null, body: String? = null): Intent =
  Intent(Intent.ACTION_SENDTO).apply {
    data = Uri.parse(buildSupportEmailUrl(subject, body))
    if (!subject.isNullOrBlank()) {
      putExtra(Intent.EXTRA_SUBJECT, subject)
    }
    if (!body.isNullOrBlank()) {
      putExtra(Intent.EXTRA_TEXT, body)
    }
  }

/**
 * Opens the device dialer with the official Karobar support phone number.
 * Uses [Intent.ACTION_DIAL] (never ACTION_CALL) so no phone permission is required.
 */
fun buildSupportCallIntent(): Intent =
  Intent(Intent.ACTION_DIAL, Uri.parse(buildSupportPhoneUrl()))

private fun launchSupportIntent(context: Context, intent: Intent): SupportLaunchResult {
  if (context !is Activity) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
  return try {
    context.startActivity(intent)
    SupportLaunchResult.Launched
  } catch (_: ActivityNotFoundException) {
    SupportLaunchResult.Unavailable
  } catch (_: Exception) {
    SupportLaunchResult.Unavailable
  }
}

fun launchSupportWhatsApp(context: Context, message: String? = null): SupportLaunchResult =
  launchSupportIntent(context, buildSupportWhatsAppIntent(message))

fun launchSupportEmail(
  context: Context,
  subject: String? = null,
  body: String? = null,
): SupportLaunchResult =
  launchSupportIntent(context, buildSupportEmailIntent(subject, body))

fun launchSupportCall(context: Context): SupportLaunchResult =
  launchSupportIntent(context, buildSupportCallIntent())

fun copySupportTextToClipboard(context: Context, label: String, text: String): Boolean =
  try {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    true
  } catch (_: Exception) {
    false
  }
