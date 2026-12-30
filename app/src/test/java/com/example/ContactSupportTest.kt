package com.example

import android.content.Intent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.ui.AppLocalization
import com.example.ui.SupportStrings
import com.example.ui.SyncUiState
import com.example.ui.components.KarobarSupportConfig
import com.example.ui.components.SupportCategory
import com.example.ui.components.SupportField
import com.example.ui.components.SupportFormDraft
import com.example.ui.components.SupportLaunchResult
import com.example.ui.components.buildSupportCallIntent
import com.example.ui.components.buildSupportEmailIntent
import com.example.ui.components.buildSupportEmailSubject
import com.example.ui.components.buildSupportEmailUrl
import com.example.ui.components.buildSupportMessageBody
import com.example.ui.components.buildSupportPhoneUrl
import com.example.ui.components.buildSupportWhatsAppIntent
import com.example.ui.components.buildSupportWhatsAppUrl
import com.example.ui.components.encodeSupportQueryParam
import com.example.ui.components.isEmpty
import com.example.ui.components.title
import com.example.ui.components.validateSupportDraft
import com.example.ui.screens.ContactSupportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.theme.LedgerTheme
import java.lang.reflect.Modifier
import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContactSupportTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val sampleBusiness =
    BusinessEntity(
      id = "b_support",
      userId = "u_support",
      legalName = "Shree Ganesh Traders",
      gstin = "27ABCDE1234F1Z5",
      gstRegistered = true,
      stateCode = "27",
      stateName = "Maharashtra",
    )

  private fun scrollToTag(tag: String): SemanticsNodeInteraction {
    val lazyNodes = composeTestRule.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes()
    if (lazyNodes.isNotEmpty()) {
      runCatching {
        composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
      }
    }
    val node = composeTestRule.onNodeWithTag(tag, useUnmergedTree = false)
    runCatching { node.performScrollTo() }
    return node
  }

  private fun scrollToText(text: String, substring: Boolean = false): SemanticsNodeInteraction {
    val lazyNodes = composeTestRule.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes()
    if (lazyNodes.isNotEmpty()) {
      runCatching {
        composeTestRule.onNode(hasScrollToNodeAction())
          .performScrollToNode(hasText(text, substring = substring))
      }
    }
    val node = composeTestRule.onNodeWithText(text, substring = substring, useUnmergedTree = false)
    runCatching { node.performScrollTo() }
    return node
  }

  private fun SemanticsNodeInteraction.assertMinimumTouchTarget48dp(label: String): SemanticsNodeInteraction = apply {
    val bounds = getUnclippedBoundsInRoot()
    val widthDp = bounds.right - bounds.left
    val heightDp = bounds.bottom - bounds.top
    assertTrue("$label width ${widthDp.value}dp must be >= 48dp", widthDp.value >= 47.5f)
    assertTrue("$label height ${heightDp.value}dp must be >= 48dp", heightDp.value >= 47.5f)
  }

  // ---------------------------------------------------------------------------
  // 1. Official contact details
  // ---------------------------------------------------------------------------

  @Test
  fun officialContactDetails_matchExactConfiguredValues() {
    assertEquals("919934309053", KarobarSupportConfig.WHATSAPP_NUMBER)
    assertEquals("+91 99343 09053", KarobarSupportConfig.WHATSAPP_DISPLAY)
    assertEquals("https://wa.me/919934309053", KarobarSupportConfig.WHATSAPP_BASE_URL)
    assertEquals("support@whishpertales.store", KarobarSupportConfig.EMAIL_ADDRESS)
    assertEquals("mailto:support@whishpertales.store", KarobarSupportConfig.EMAIL_BASE_URL)
    assertEquals("7903603102", KarobarSupportConfig.PHONE_NUMBER)
    assertEquals("7903603102", KarobarSupportConfig.PHONE_DISPLAY)
    assertEquals("tel:7903603102", KarobarSupportConfig.PHONE_URI)
  }

  // ---------------------------------------------------------------------------
  // 2. URL encoding & special characters
  // ---------------------------------------------------------------------------

  @Test
  fun urlBuilders_nullAndBlankProduceCleanBaseUrls() {
    assertEquals("https://wa.me/919934309053", buildSupportWhatsAppUrl())
    assertEquals("https://wa.me/919934309053", buildSupportWhatsAppUrl(null))
    assertEquals("https://wa.me/919934309053", buildSupportWhatsAppUrl(""))
    assertEquals("https://wa.me/919934309053", buildSupportWhatsAppUrl("   \n\t  "))

    assertEquals("mailto:support@whishpertales.store", buildSupportEmailUrl())
    assertEquals("mailto:support@whishpertales.store", buildSupportEmailUrl(null, null))
    assertEquals("mailto:support@whishpertales.store", buildSupportEmailUrl("  ", "\n"))

    assertEquals("tel:7903603102", buildSupportPhoneUrl())
  }

  @Test
  fun urlBuilders_encodeSpacesSpecialCharsAndUnicode() {
    val tricky = "Invoice #42 & 100% + GST?\nहिन्दी • ગુજરાતી 🙏"
    val encoded = encodeSupportQueryParam(tricky)

    assertFalse("Spaces must be encoded as %20, never +", encoded.contains("+"))
    assertTrue(encoded.contains("%20"))
    assertTrue(encoded.contains("%26")) // &
    assertTrue(encoded.contains("%3F")) // ?
    assertTrue(encoded.contains("%23")) // #
    assertTrue(encoded.contains("%2B")) // literal +
    assertTrue(encoded.contains("%25")) // %
    assertTrue(encoded.contains("%0A")) // newline
    assertEquals(tricky, URLDecoder.decode(encoded, Charsets.UTF_8.name()))

    val waUrl = buildSupportWhatsAppUrl(tricky)
    assertTrue(waUrl.startsWith("https://wa.me/919934309053?text="))
    val waQuery = waUrl.substringAfter("?text=")
    assertEquals(tricky, URLDecoder.decode(waQuery, Charsets.UTF_8.name()))

    val subjectOnly = buildSupportEmailUrl(subject = "Help & GST", body = "   ")
    assertEquals("mailto:support@whishpertales.store?subject=Help%20%26%20GST", subjectOnly)

    val bodyOnly = buildSupportEmailUrl(subject = "", body = "Line 1\nLine 2")
    assertEquals("mailto:support@whishpertales.store?body=Line%201%0ALine%202", bodyOnly)

    val fullEmail = buildSupportEmailUrl(subject = "Bug #1?", body = tricky)
    assertTrue(fullEmail.startsWith("mailto:support@whishpertales.store?subject="))
    assertTrue(fullEmail.contains("&body="))
    val subjEnc = fullEmail.substringAfter("subject=").substringBefore("&body=")
    val bodyEnc = fullEmail.substringAfter("&body=")
    assertEquals("Bug #1?", URLDecoder.decode(subjEnc, Charsets.UTF_8.name()))
    assertEquals(tricky, URLDecoder.decode(bodyEnc, Charsets.UTF_8.name()))
  }

  // ---------------------------------------------------------------------------
  // 3. Validation for all 5 categories
  // ---------------------------------------------------------------------------

  @Test
  fun validation_rejectsEmptyAndWhitespaceOnlyForAllCategories() {
    val blankDraft = SupportFormDraft()
    val whitespaceDraft =
      SupportFormDraft(
        featureToCustomise = "   ",
        currentBehaviour = "\n",
        expectedBehaviour = "\t",
        reasonNeeded = "  ",
        featureName = " ",
        featureDescription = "\t\n",
        problemSolved = "   ",
        issueTitle = " ",
        issueDescription = "  ",
        tryingToDo = "\n",
        whatHappened = "\t",
        whatExpected = "   ",
        message = " \t\n ",
      )

    for (draft in listOf(blankDraft, whitespaceDraft)) {
      assertEquals(
        setOf(
          SupportField.FEATURE_TO_CUSTOMISE,
          SupportField.CURRENT_BEHAVIOUR,
          SupportField.EXPECTED_BEHAVIOUR,
          SupportField.REASON_NEEDED,
        ),
        validateSupportDraft(SupportCategory.FEATURE_CUSTOMISATION, draft),
      )
      assertEquals(
        setOf(
          SupportField.FEATURE_NAME,
          SupportField.FEATURE_DESCRIPTION,
          SupportField.PROBLEM_SOLVED,
        ),
        validateSupportDraft(SupportCategory.NEW_FEATURE_SUGGESTION, draft),
      )
      assertEquals(
        setOf(
          SupportField.ISSUE_TITLE,
          SupportField.ISSUE_DESCRIPTION,
          SupportField.TRYING_TO_DO,
          SupportField.WHAT_HAPPENED,
          SupportField.WHAT_EXPECTED,
        ),
        validateSupportDraft(SupportCategory.TECHNICAL_ISSUE, draft),
      )
      assertEquals(
        setOf(SupportField.MESSAGE),
        validateSupportDraft(SupportCategory.GENERAL_QUERY, draft),
      )
      assertEquals(
        setOf(SupportField.MESSAGE),
        validateSupportDraft(SupportCategory.OTHER_ASSISTANCE, draft),
      )
    }
  }

  @Test
  fun validation_optionalFieldsDoNotTriggerErrorsAndValidDraftsPass() {
    assertTrue(
      validateSupportDraft(
        SupportCategory.FEATURE_CUSTOMISATION,
        SupportFormDraft(
          featureToCustomise = "Invoice print",
          currentBehaviour = "Shows SKU only",
          expectedBehaviour = "Show batch number",
          reasonNeeded = "Pharma billing",
          additionalDetails = "",
        ),
      ).isEmpty(),
    )
    assertTrue(
      validateSupportDraft(
        SupportCategory.NEW_FEATURE_SUGGESTION,
        SupportFormDraft(
          featureName = "Auto backup reminder",
          featureDescription = "Weekly notification",
          problemSolved = "Avoid forgotten backups",
          suggestionAdditionalDetails = "   ",
        ),
      ).isEmpty(),
    )
    assertTrue(
      validateSupportDraft(
        SupportCategory.TECHNICAL_ISSUE,
        SupportFormDraft(
          issueTitle = "PDF export freezes",
          issueDescription = "Freezes on large invoice",
          tryingToDo = "Export 50-item bill",
          whatHappened = "Loader spins indefinitely",
          whatExpected = "PDF generates cleanly",
        ),
      ).isEmpty(),
    )
    assertTrue(
      validateSupportDraft(
        SupportCategory.GENERAL_QUERY,
        SupportFormDraft(topic = "", message = "How do I add a second business?"),
      ).isEmpty(),
    )
    assertTrue(
      validateSupportDraft(
        SupportCategory.OTHER_ASSISTANCE,
        SupportFormDraft(topic = "   ", message = "Need onboarding guidance."),
      ).isEmpty(),
    )
  }

  @Test
  fun draftIsEmpty_reflectsBlankVsNonBlankFields() {
    assertTrue(SupportFormDraft().isEmpty())
    assertTrue(SupportFormDraft(topic = "   \t\n").isEmpty())
    assertFalse(SupportFormDraft(message = "Hi").isEmpty())
    assertFalse(SupportFormDraft(additionalDetails = "Extra").isEmpty())
  }

  // ---------------------------------------------------------------------------
  // 4. Localized strings & message/subject builders across en / hi / gu / hig
  // ---------------------------------------------------------------------------

  @Test
  fun supportStrings_allFieldsNonBlankAcrossAllFourLanguagesAndLocalized() {
    val langs = listOf("en", "hi", "gu", "hig")
    val enSupport = AppLocalization.forLang("en").support
    val stringFields =
      SupportStrings::class.java.declaredFields.filter {
        !Modifier.isStatic(it.modifiers) && it.type == String::class.java
      }
    assertTrue("Expected SupportStrings to expose all fields", stringFields.size >= 100)

    for (lang in langs) {
      val support = AppLocalization.forLang(lang).support
      for (field in stringFields) {
        field.isAccessible = true
        val value = field.get(support) as String
        assertTrue(
          "SupportStrings.${field.name} must be non-blank for lang=$lang",
          value.isNotBlank(),
        )
      }
      assertTrue(
        "openingDialerFeedback must contain 7903603102 for lang=$lang",
        support.openingDialerFeedback.contains("7903603102"),
      )
      assertTrue(
        "dialerUnavailableFeedback must contain 7903603102 for lang=$lang",
        support.dialerUnavailableFeedback.contains("7903603102"),
      )

      if (lang != "en") {
        assertNotEquals("screenTitle should differ for $lang", enSupport.screenTitle, support.screenTitle)
        assertNotEquals("customisationTitle should differ for $lang", enSupport.customisationTitle, support.customisationTitle)
        assertNotEquals("technicalTitle should differ for $lang", enSupport.technicalTitle, support.technicalTitle)
        assertNotEquals("sendViaWhatsAppButton should differ for $lang", enSupport.sendViaWhatsAppButton, support.sendViaWhatsAppButton)
        assertNotEquals("errorRequiredField should differ for $lang", enSupport.errorRequiredField, support.errorRequiredField)
        assertNotEquals("msgGreeting should differ for $lang", enSupport.msgGreeting, support.msgGreeting)
        assertNotEquals("msgRequestTypeLabel should differ for $lang", enSupport.msgRequestTypeLabel, support.msgRequestTypeLabel)
      }
    }
  }

  @Test
  fun buildSupportMessageBody_andSubject_localizedCleanAndNoSensitiveData() {
    val customDraft =
      SupportFormDraft(
        featureToCustomise = "Thermal receipt",
        currentBehaviour = "80mm header wraps",
        expectedBehaviour = "Single-line header",
        reasonNeeded = "Faster counter print",
        additionalDetails = "",
      )
    val suggestionDraft =
      SupportFormDraft(
        featureName = "Expense tags",
        featureDescription = "Tag recurring expenses",
        problemSolved = "Easier monthly audit",
        suggestionAdditionalDetails = "   ",
      )
    val techDraft =
      SupportFormDraft(
        issueTitle = "Sync delay\non mobile data",
        issueDescription = "Pending badge stays visible",
        tryingToDo = "Save a payment",
        whatHappened = "Took 30 seconds",
        whatExpected = "Instant sync",
      )
    val generalDraft = SupportFormDraft(topic = "", message = "Where can I export GSTR-1?")

    for (lang in listOf("en", "hi", "gu", "hig")) {
      val s = AppLocalization.forLang(lang).support

      val customBody = buildSupportMessageBody(SupportCategory.FEATURE_CUSTOMISATION, customDraft, s)
      assertTrue(customBody.startsWith(s.msgGreeting))
      assertTrue(customBody.contains(s.msgIntro))
      assertTrue(customBody.contains("${s.msgRequestTypeLabel}: ${SupportCategory.FEATURE_CUSTOMISATION.title(s)}"))
      assertTrue(customBody.contains("${s.msgLabelFeature}: Thermal receipt"))
      assertFalse("Blank optional additionalDetails must be omitted", customBody.contains(s.msgLabelAdditionalDetails))
      assertTrue(customBody.endsWith(s.msgCustomisationClosing))

      val sugBody = buildSupportMessageBody(SupportCategory.NEW_FEATURE_SUGGESTION, suggestionDraft, s)
      assertTrue(sugBody.contains("${s.msgLabelFeatureName}: Expense tags"))
      assertFalse("Blank optional suggestion details must be omitted", sugBody.contains(s.msgLabelAdditionalDetails))
      assertTrue(sugBody.endsWith(s.msgSuggestionClosing))

      val techBody = buildSupportMessageBody(SupportCategory.TECHNICAL_ISSUE, techDraft, s)
      assertTrue(techBody.contains("${s.msgLabelIssueTitle}: Sync delay\non mobile data"))
      assertTrue(techBody.contains("${s.msgLabelWhatExpected}: Instant sync"))
      assertTrue(techBody.endsWith(s.msgClosing))
      val lowerTech = techBody.lowercase()
      assertFalse(lowerTech.contains("bearer "))
      assertFalse(lowerTech.contains("password="))
      assertFalse(lowerTech.contains("apikey"))
      assertFalse(lowerTech.contains("sqlite"))

      val genBody = buildSupportMessageBody(SupportCategory.GENERAL_QUERY, generalDraft, s)
      assertFalse("Blank optional topic must be omitted", genBody.contains("${s.msgLabelTopic}:"))
      assertTrue(genBody.contains("${s.msgLabelMessage}: Where can I export GSTR-1?"))
      assertTrue(genBody.endsWith(s.msgClosing))

      val techSubject = buildSupportEmailSubject(SupportCategory.TECHNICAL_ISSUE, techDraft, s)
      assertEquals(
        "${s.msgEmailSubjectPrefix} - ${SupportCategory.TECHNICAL_ISSUE.title(s)}: Sync delay on mobile data",
        techSubject,
      )
      assertFalse(techSubject.contains("\n"))

      val genSubject = buildSupportEmailSubject(SupportCategory.GENERAL_QUERY, generalDraft, s)
      assertEquals("${s.msgEmailSubjectPrefix} - ${SupportCategory.GENERAL_QUERY.title(s)}", genSubject)
    }
  }

  // ---------------------------------------------------------------------------
  // 5. Android Intent builders
  // ---------------------------------------------------------------------------

  @Test
  fun intentBuilders_whatsappEmailAndCallUseCorrectActionsAndUris() {
    val waIntent = buildSupportWhatsAppIntent("Hello Karobar!")
    assertEquals(Intent.ACTION_VIEW, waIntent.action)
    assertEquals("https://wa.me/919934309053?text=Hello%20Karobar%21", waIntent.dataString)

    val waBaseIntent = buildSupportWhatsAppIntent("   ")
    assertEquals(Intent.ACTION_VIEW, waBaseIntent.action)
    assertEquals("https://wa.me/919934309053", waBaseIntent.dataString)

    val emailIntent = buildSupportEmailIntent(subject = "GST Question", body = "Line 1\nLine 2")
    assertEquals(Intent.ACTION_SENDTO, emailIntent.action)
    assertTrue(emailIntent.dataString!!.startsWith("mailto:support@whishpertales.store?subject="))
    assertEquals("GST Question", emailIntent.getStringExtra(Intent.EXTRA_SUBJECT))
    assertEquals("Line 1\nLine 2", emailIntent.getStringExtra(Intent.EXTRA_TEXT))
    assertNull("Avoid conflicting EXTRA_EMAIL with mailto data URI", emailIntent.getStringArrayExtra(Intent.EXTRA_EMAIL))

    val emptyEmailIntent = buildSupportEmailIntent("  ", "")
    assertEquals(Intent.ACTION_SENDTO, emptyEmailIntent.action)
    assertEquals("mailto:support@whishpertales.store", emptyEmailIntent.dataString)
    assertNull(emptyEmailIntent.getStringExtra(Intent.EXTRA_SUBJECT))
    assertNull(emptyEmailIntent.getStringExtra(Intent.EXTRA_TEXT))

    val callIntent = buildSupportCallIntent()
    assertEquals(Intent.ACTION_DIAL, callIntent.action)
    assertNotEquals(Intent.ACTION_CALL, callIntent.action)
    assertEquals("tel:7903603102", callIntent.dataString)
  }

  // ---------------------------------------------------------------------------
  // 6. Compose UI tests on ContactSupportScreen
  // ---------------------------------------------------------------------------

  @Test
  fun contactSupportScreen_showsAllThreeOfficialChannelsWithExactDetailsAndFiveCategories() {
    val strings = AppLocalization.forLang("en")
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ContactSupportScreen(strings = strings, onBack = {})
      }
    }

    composeTestRule.onNodeWithTag("support_screen").assertIsDisplayed()
    scrollToTag("support_channel_whatsapp").assertIsDisplayed()
    scrollToTag("support_channel_email").assertIsDisplayed()
    scrollToTag("support_channel_call").assertIsDisplayed()

    assertTrue(composeTestRule.onAllNodesWithText("+91 99343 09053", substring = true).fetchSemanticsNodes().isNotEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("support@whishpertales.store", substring = true).fetchSemanticsNodes().isNotEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("7903603102", substring = true).fetchSemanticsNodes().isNotEmpty())

    SupportCategory.entries.forEach { category ->
      scrollToTag("support_category_${category.name}").assertIsDisplayed()
    }
  }

  @Test
  fun contactSupportScreen_channelCardsTriggerExpectedLaunchers() {
    val strings = AppLocalization.forLang("en")
    var waMsg: String? = null
    var emailSubject: String? = null
    var callCount = 0

    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ContactSupportScreen(
          strings = strings,
          onBack = {},
          onWhatsAppLaunch = { msg ->
            waMsg = msg
            SupportLaunchResult.Launched
          },
          onEmailLaunch = { subject, _ ->
            emailSubject = subject
            SupportLaunchResult.Launched
          },
          onCallLaunch = {
            callCount++
            SupportLaunchResult.Launched
          },
        )
      }
    }

    scrollToTag("support_channel_whatsapp").performClick()
    assertEquals(strings.support.quickWhatsAppGreeting, waMsg)

    scrollToTag("support_channel_email").performClick()
    assertTrue(emailSubject!!.contains(strings.support.msgEmailSubjectPrefix))

    scrollToTag("support_channel_call").performClick()
    assertEquals(1, callCount)
  }

  @Test
  fun contactSupportScreen_emptySubmitShowsValidationErrorsAndValidSubmitInvokesLauncherForAllFiveCategories() {
    val strings = AppLocalization.forLang("en")
    val launchedWhatsApp = mutableListOf<String>()
    val launchedEmails = mutableListOf<Pair<String, String>>()

    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ContactSupportScreen(
          strings = strings,
          onBack = {},
          onWhatsAppLaunch = { msg ->
            launchedWhatsApp += msg
            SupportLaunchResult.Launched
          },
          onEmailLaunch = { subj, body ->
            launchedEmails += subj to body
            SupportLaunchResult.Launched
          },
        )
      }
    }

    // 1. Feature Customisation
    scrollToTag("support_category_FEATURE_CUSTOMISATION").performClick()
    scrollToTag("support_submit_whatsapp").performClick()
    assertTrue("Empty customisation form must not launch WhatsApp", launchedWhatsApp.isEmpty())
    scrollToTag("support_feedback_banner").assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText(strings.support.errorRequiredField).fetchSemanticsNodes().isNotEmpty())

    scrollToTag("support_field_FEATURE_TO_CUSTOMISE").performTextInput("Bill header")
    scrollToTag("support_field_CURRENT_BEHAVIOUR").performTextInput("Single line")
    scrollToTag("support_field_EXPECTED_BEHAVIOUR").performTextInput("Show logo & tagline")
    scrollToTag("support_field_REASON_NEEDED").performTextInput("Brand consistency")
    scrollToTag("support_submit_whatsapp").performClick()
    assertEquals(1, launchedWhatsApp.size)
    assertTrue(launchedWhatsApp.last().contains("Bill header"))
    assertTrue(launchedWhatsApp.last().contains(strings.support.customisationTitle))

    // 2. New Feature Suggestion (via Email)
    scrollToTag("support_category_NEW_FEATURE_SUGGESTION").performClick()
    scrollToTag("support_submit_email").performClick()
    assertTrue("Empty suggestion form must not launch Email", launchedEmails.isEmpty())

    scrollToTag("support_field_FEATURE_NAME").performTextInput("Delivery challan QR")
    scrollToTag("support_field_FEATURE_DESCRIPTION").performTextInput("Embed QR on challans")
    scrollToTag("support_field_PROBLEM_SOLVED").performTextInput("Faster warehouse check-in")
    scrollToTag("support_submit_email").performClick()
    assertEquals(1, launchedEmails.size)
    assertTrue(launchedEmails.last().first.contains("Delivery challan QR"))
    assertTrue(launchedEmails.last().second.contains("Faster warehouse check-in"))

    // 3. Technical Issue
    scrollToTag("support_category_TECHNICAL_ISSUE").performClick()
    scrollToTag("support_submit_whatsapp").performClick()
    assertEquals(1, launchedWhatsApp.size)

    scrollToTag("support_field_ISSUE_TITLE").performTextInput("Stock count mismatch")
    scrollToTag("support_field_ISSUE_DESCRIPTION").performTextInput("Count differs after return")
    scrollToTag("support_field_TRYING_TO_DO").performTextInput("Record sales return")
    scrollToTag("support_field_WHAT_HAPPENED").performTextInput("Qty stayed unchanged")
    scrollToTag("support_field_WHAT_EXPECTED").performTextInput("Qty should increase")
    scrollToTag("support_submit_whatsapp").performClick()
    assertEquals(2, launchedWhatsApp.size)
    assertTrue(launchedWhatsApp.last().contains("Stock count mismatch"))

    // 4. General Query
    scrollToTag("support_category_GENERAL_QUERY").performClick()
    scrollToTag("support_submit_email").performClick()
    assertEquals(1, launchedEmails.size)

    scrollToTag("support_field_MESSAGE").performTextInput("How do I enable dark mode?")
    scrollToTag("support_submit_email").performClick()
    assertEquals(2, launchedEmails.size)
    assertTrue(launchedEmails.last().second.contains("How do I enable dark mode?"))

    // 5. Other Assistance
    scrollToTag("support_category_OTHER_ASSISTANCE").performClick()
    scrollToTag("support_submit_whatsapp").performClick()
    assertEquals(2, launchedWhatsApp.size)

    scrollToTag("support_field_MESSAGE").performTextInput("Please guide on multi-user setup.")
    scrollToTag("support_submit_whatsapp").performClick()
    assertEquals(3, launchedWhatsApp.size)
    assertTrue(launchedWhatsApp.last().contains("Please guide on multi-user setup."))
    assertTrue(launchedWhatsApp.last().contains(strings.support.otherTitle))
  }

  @Test
  fun contactSupportScreen_preservesDraftWhenSwitchingCategories() {
    val strings = AppLocalization.forLang("en")
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ContactSupportScreen(strings = strings, onBack = {})
      }
    }

    scrollToTag("support_category_FEATURE_CUSTOMISATION").performClick()
    scrollToTag("support_field_FEATURE_TO_CUSTOMISE").performTextInput("Custom footer note")

    scrollToTag("support_category_GENERAL_QUERY").performClick()
    scrollToTag("support_field_MESSAGE").performTextInput("Billing question")

    scrollToTag("support_category_FEATURE_CUSTOMISATION").performClick()
    scrollToTag("support_field_FEATURE_TO_CUSTOMISE").assertIsDisplayed()
    assertTrue(
      composeTestRule.onAllNodesWithText("Custom footer note", substring = true)
        .fetchSemanticsNodes().isNotEmpty(),
    )

    scrollToTag("support_category_GENERAL_QUERY").performClick()
    assertTrue(
      composeTestRule.onAllNodesWithText("Billing question", substring = true)
        .fetchSemanticsNodes().isNotEmpty(),
    )
  }

  @Test
  fun contactSupportScreen_unavailableLaunchShowsHonestFeedbackAndPreservesDraft() {
    val strings = AppLocalization.forLang("en")
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ContactSupportScreen(
          strings = strings,
          onBack = {},
          initialCategory = SupportCategory.GENERAL_QUERY,
          onWhatsAppLaunch = { SupportLaunchResult.Unavailable },
          onEmailLaunch = { _, _ -> SupportLaunchResult.Unavailable },
          onCallLaunch = { SupportLaunchResult.Unavailable },
        )
      }
    }

    scrollToTag("support_field_MESSAGE").performTextInput("Keep my draft safe")

    scrollToTag("support_submit_whatsapp").performClick()
    scrollToTag("support_feedback_banner").assertIsDisplayed()
    scrollToText(strings.support.whatsappUnavailableFeedback, substring = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("Keep my draft safe", substring = true).fetchSemanticsNodes().isNotEmpty())

    scrollToTag("support_submit_email").performClick()
    scrollToText(strings.support.emailUnavailableFeedback, substring = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("Keep my draft safe", substring = true).fetchSemanticsNodes().isNotEmpty())

    scrollToTag("support_form_call").performClick()
    scrollToText(strings.support.dialerUnavailableFeedback, substring = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("Keep my draft safe", substring = true).fetchSemanticsNodes().isNotEmpty())
  }

  @Test
  fun contactSupportScreen_copyMessageAndClearFormWork() {
    val strings = AppLocalization.forLang("en")
    var copiedLabel: String? = null
    var copiedText: String? = null

    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ContactSupportScreen(
          strings = strings,
          onBack = {},
          initialCategory = SupportCategory.GENERAL_QUERY,
          onCopyText = { label, text ->
            copiedLabel = label
            copiedText = text
            true
          },
        )
      }
    }

    scrollToTag("support_field_MESSAGE").performTextInput("Need GST report guidance")
    scrollToTag("support_copy_message").performClick()
    assertTrue(!copiedLabel.isNullOrBlank())
    assertTrue(copiedText!!.contains("Need GST report guidance"))
    scrollToText(strings.support.copiedFeedback, substring = true).assertIsDisplayed()

    scrollToTag("support_clear_form").performClick()
    scrollToText(strings.support.formClearedFeedback, substring = true).assertIsDisplayed()
    assertTrue(
      composeTestRule.onAllNodesWithText("Need GST report guidance", substring = true)
        .fetchSemanticsNodes().isEmpty(),
    )

    // Verify field accepts fresh text cleanly after clearing
    scrollToTag("support_field_MESSAGE").performTextReplacement("Fresh question")
    assertTrue(
      composeTestRule.onAllNodesWithText("Fresh question", substring = true)
        .fetchSemanticsNodes().isNotEmpty(),
    )
  }

  @Test
  fun contactSupportScreen_dynamicLanguageSwitchingUpdatesUiImmediately() {
    var lang by mutableStateOf("en")

    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ContactSupportScreen(
          strings = AppLocalization.forLang(lang),
          onBack = {},
        )
      }
    }

    for (code in listOf("en", "hi", "gu", "hig")) {
      composeTestRule.runOnIdle { lang = code }
      composeTestRule.waitForIdle()
      val expected = AppLocalization.forLang(code).support
      scrollToText(expected.screenTitle).assertIsDisplayed()
      scrollToText(expected.customisationTitle).assertIsDisplayed()
      scrollToText(expected.technicalTitle).assertIsDisplayed()
    }
  }

  @Test
  @Config(sdk = [36], qualifiers = "w360dp-h780dp-xhdpi")
  fun contactSupportScreen_darkModeNarrowViewportHasAccessibleTouchTargets() {
    val strings = AppLocalization.forLang("en")
    composeTestRule.setContent {
      LedgerTheme(themeMode = "DARK") {
        ContactSupportScreen(
          strings = strings,
          onBack = {},
          initialCategory = SupportCategory.GENERAL_QUERY,
        )
      }
    }

    composeTestRule.onNodeWithTag("support_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("support_back_button").assertMinimumTouchTarget48dp("support_back_button")
    scrollToTag("support_submit_whatsapp").assertIsDisplayed().assertMinimumTouchTarget48dp("support_submit_whatsapp")
    scrollToTag("support_submit_email").assertIsDisplayed().assertMinimumTouchTarget48dp("support_submit_email")
    scrollToTag("support_form_call").assertIsDisplayed().assertMinimumTouchTarget48dp("support_form_call")
  }

  @Test
  @Config(sdk = [36], qualifiers = "w840dp-h900dp-xhdpi")
  fun contactSupportScreen_darkModeTabletViewportRendersCleanly() {
    val strings = AppLocalization.forLang("en")
    composeTestRule.setContent {
      LedgerTheme(themeMode = "DARK") {
        ContactSupportScreen(
          strings = strings,
          onBack = {},
          initialCategory = SupportCategory.FEATURE_CUSTOMISATION,
        )
      }
    }

    composeTestRule.onNodeWithTag("support_screen").assertIsDisplayed()
    scrollToTag("support_channel_whatsapp").assertIsDisplayed()
    scrollToTag("support_channel_email").assertIsDisplayed()
    scrollToTag("support_channel_call").assertIsDisplayed()
    scrollToTag("support_submit_whatsapp").assertIsDisplayed().assertMinimumTouchTarget48dp("tablet_submit_whatsapp")
  }

  // ---------------------------------------------------------------------------
  // 7. Navigation entry points
  // ---------------------------------------------------------------------------

  @Test
  fun settingsScreen_contactSupportEntryInvokesCallback() {
    val strings = AppLocalization.forLang("en")
    var openedSupport = false

    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        SettingsScreen(
          activeBusiness = sampleBusiness,
          userEmail = "owner@karobar.test",
          lastSyncMs = 0L,
          pendingSyncCount = 0,
          syncState = SyncUiState.Idle,
          themeMode = "LIGHT",
          onSetThemeMode = {},
          onEditBusiness = {},
          onAddBusiness = {},
          onSyncNow = {},
          onBuildBackupJson = { "{}" },
          onSignOut = {},
          contentPadding = PaddingValues(0.dp),
          strings = strings,
          onOpenContactSupport = { openedSupport = true },
        )
      }
    }

    scrollToText(strings.support.entryTitle).assertIsDisplayed().performClick()
    assertTrue("Tapping Contact Support in SettingsScreen must invoke callback", openedSupport)
  }

  @Test
  fun toolsHubScreen_contactSupportEntryInvokesCallback() {
    val strings = AppLocalization.forLang("en")
    var openedSupport = false

    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ToolsHubScreen(
          deletedCount = 0,
          onOpenReports = {},
          onOpenCashBank = {},
          onOpenExpenses = {},
          onOpenGodowns = {},
          onOpenRecycleBin = {},
          onOpenOcrScan = {},
          onOpenSettings = {},
          contentPadding = PaddingValues(0.dp),
          strings = strings,
          onOpenContactSupport = { openedSupport = true },
        )
      }
    }

    scrollToText(strings.support.entryTitle).assertIsDisplayed().performClick()
    assertTrue("Tapping Contact Support in ToolsHubScreen must invoke callback", openedSupport)
  }
}
