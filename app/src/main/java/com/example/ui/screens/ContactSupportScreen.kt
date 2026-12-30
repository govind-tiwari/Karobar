package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.AppStrings
import com.example.ui.SupportStrings
import com.example.ui.components.BlurredIconCrossfade
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.KarobarSupportConfig
import com.example.ui.components.StatusPill
import com.example.ui.components.SupportCategory
import com.example.ui.components.SupportField
import com.example.ui.components.SupportFormDraft
import com.example.ui.components.SupportLaunchResult
import com.example.ui.components.buildSupportEmailSubject
import com.example.ui.components.buildSupportMessageBody
import com.example.ui.components.copySupportTextToClipboard
import com.example.ui.components.description
import com.example.ui.components.launchSupportCall
import com.example.ui.components.launchSupportEmail
import com.example.ui.components.launchSupportWhatsApp
import com.example.ui.components.title
import com.example.ui.components.validateSupportDraft
import com.example.ui.theme.KarobarHaptics
import com.example.ui.theme.KarobarMotion
import com.example.ui.theme.KarobarShapes
import com.example.ui.theme.KarobarSpacing
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ReducedMotionAnimatedVisibility
import com.example.ui.theme.leftEdgeSwipeBack
import com.example.ui.theme.overscrollBounce
import com.example.ui.theme.pressScaleFeedback
import com.example.ui.theme.pulseSuccess
import com.example.ui.theme.shakeOnError
import com.example.ui.theme.springContentTransform
import com.example.ui.theme.staggeredEntrance
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface SupportFeedbackState {
  data object OpeningWhatsApp : SupportFeedbackState
  data object OpeningEmail : SupportFeedbackState
  data object OpeningDialer : SupportFeedbackState
  data class WhatsAppUnavailable(
    val fallbackCopyText: String,
    val fallbackEmailSubject: String? = null,
    val fallbackEmailBody: String? = null,
  ) : SupportFeedbackState

  data class EmailUnavailable(
    val fallbackCopyText: String,
  ) : SupportFeedbackState

  data object DialerUnavailable : SupportFeedbackState
  data object ValidationError : SupportFeedbackState
  data object CopiedMessage : SupportFeedbackState
  data object CopiedContact : SupportFeedbackState
  data object FormCleared : SupportFeedbackState
}

private val SupportCategorySaver: Saver<SupportCategory?, String> = Saver(
  save = { it?.name.orEmpty() },
  restore = { raw -> SupportCategory.entries.firstOrNull { it.name == raw } },
)

private val SupportDraftsMapSaver: Saver<Map<SupportCategory, SupportFormDraft>, Any> =
  listSaver<Map<SupportCategory, SupportFormDraft>, String>(
    save = { map ->
      buildList {
        map.forEach { (category, d) ->
          add(category.name)
          add(d.featureToCustomise)
          add(d.currentBehaviour)
          add(d.expectedBehaviour)
          add(d.reasonNeeded)
          add(d.additionalDetails)
          add(d.featureName)
          add(d.featureDescription)
          add(d.problemSolved)
          add(d.suggestionAdditionalDetails)
          add(d.issueTitle)
          add(d.issueDescription)
          add(d.tryingToDo)
          add(d.whatHappened)
          add(d.whatExpected)
          add(d.topic)
          add(d.message)
        }
      }
    },
    restore = { flat ->
      buildMap {
        val chunkSize = 17
        var i = 0
        while (i + chunkSize <= flat.size) {
          val category = SupportCategory.entries.firstOrNull { it.name == flat[i] }
          if (category != null) {
            put(
              category,
              SupportFormDraft(
                featureToCustomise = flat[i + 1],
                currentBehaviour = flat[i + 2],
                expectedBehaviour = flat[i + 3],
                reasonNeeded = flat[i + 4],
                additionalDetails = flat[i + 5],
                featureName = flat[i + 6],
                featureDescription = flat[i + 7],
                problemSolved = flat[i + 8],
                suggestionAdditionalDetails = flat[i + 9],
                issueTitle = flat[i + 10],
                issueDescription = flat[i + 11],
                tryingToDo = flat[i + 12],
                whatHappened = flat[i + 13],
                whatExpected = flat[i + 14],
                topic = flat[i + 15],
                message = flat[i + 16],
              ),
            )
          }
          i += chunkSize
        }
      }
    },
  )

private fun SupportCategory.icon(): ImageVector = when (this) {
  SupportCategory.FEATURE_CUSTOMISATION -> Icons.Outlined.Tune
  SupportCategory.NEW_FEATURE_SUGGESTION -> Icons.Outlined.Lightbulb
  SupportCategory.TECHNICAL_ISSUE -> Icons.Outlined.BugReport
  SupportCategory.GENERAL_QUERY -> Icons.AutoMirrored.Outlined.HelpOutline
  SupportCategory.OTHER_ASSISTANCE -> Icons.Outlined.SupportAgent
}

private fun contrastOnAccent(accent: Color): Color =
  if (accent.luminance() > 0.45f) Color(0xFF0A1414) else Color(0xFFFFFFFF)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ContactSupportScreen(
  strings: AppStrings,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  initialCategory: SupportCategory? = null,
  onWhatsAppLaunch: ((String) -> SupportLaunchResult)? = null,
  onEmailLaunch: ((String, String) -> SupportLaunchResult)? = null,
  onCallLaunch: (() -> SupportLaunchResult)? = null,
  onCopyText: ((String, String) -> Boolean)? = null,
) {
  val s = strings.support
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val ledgerColors = LocalLedgerColors.current
  val coroutineScope = rememberCoroutineScope()
  val scrollState = rememberScrollState()
  val categoriesRequester = remember { BringIntoViewRequester() }
  val formRequester = remember { BringIntoViewRequester() }

  var selectedCategory by rememberSaveable(initialCategory, stateSaver = SupportCategorySaver) {
    mutableStateOf(initialCategory)
  }
  var drafts by rememberSaveable(stateSaver = SupportDraftsMapSaver) {
    mutableStateOf(emptyMap<SupportCategory, SupportFormDraft>())
  }
  var validationErrors by remember {
    mutableStateOf(emptyMap<SupportCategory, Set<SupportField>>())
  }
  var feedbackState by remember {
    mutableStateOf<SupportFeedbackState?>(null)
  }
  var validationShakeTrigger by remember { mutableIntStateOf(0) }
  var copySuccessTrigger by remember { mutableIntStateOf(0) }
  var channelCopyTrigger by remember { mutableIntStateOf(0) }
  var copiedChannelKey by remember { mutableStateOf<String?>(null) }
  var messageCopiedRecently by remember { mutableStateOf(false) }
  val reducedMotion = LocalReducedMotion.current

  LaunchedEffect(messageCopiedRecently) {
    if (messageCopiedRecently) {
      delay(1500L)
      messageCopiedRecently = false
    }
  }
  LaunchedEffect(copiedChannelKey) {
    if (copiedChannelKey != null) {
      delay(1500L)
      copiedChannelKey = null
    }
  }

  val whatsAppLauncher: (String) -> SupportLaunchResult = { message ->
    onWhatsAppLaunch?.invoke(message) ?: launchSupportWhatsApp(context, message)
  }
  val emailLauncher: (String, String) -> SupportLaunchResult = { subject, body ->
    onEmailLaunch?.invoke(subject, body) ?: launchSupportEmail(context, subject, body)
  }
  val callLauncher: () -> SupportLaunchResult = {
    onCallLaunch?.invoke() ?: launchSupportCall(context)
  }
  val copyHandler: (String, String) -> Boolean = { label, text ->
    onCopyText?.invoke(label, text) ?: copySupportTextToClipboard(context, label, text)
  }

  fun updateDraft(category: SupportCategory, transform: (SupportFormDraft) -> SupportFormDraft) {
    val current = drafts[category] ?: SupportFormDraft()
    drafts = drafts + (category to transform(current))
  }

  fun clearFieldError(category: SupportCategory, field: SupportField) {
    val existing = validationErrors[category] ?: return
    if (field in existing) {
      val next = existing - field
      validationErrors = if (next.isEmpty()) {
        validationErrors - category
      } else {
        validationErrors + (category to next)
      }
      if (next.isEmpty() && feedbackState == SupportFeedbackState.ValidationError) {
        feedbackState = null
      }
    }
  }

  fun triggerCopy(label: String, text: String, isMessage: Boolean) {
    if (copyHandler(label, text)) {
      KarobarHaptics.success(haptic)
      if (isMessage) {
        copySuccessTrigger++
        messageCopiedRecently = true
        feedbackState = SupportFeedbackState.CopiedMessage
      } else {
        copiedChannelKey = label
        channelCopyTrigger++
        feedbackState = SupportFeedbackState.CopiedContact
      }
    } else {
      KarobarHaptics.tap(haptic)
    }
  }

  fun triggerCall() {
    KarobarHaptics.tap(haptic)
    feedbackState = when (callLauncher()) {
      SupportLaunchResult.Launched -> SupportFeedbackState.OpeningDialer
      SupportLaunchResult.Unavailable -> SupportFeedbackState.DialerUnavailable
    }
  }

  fun triggerDirectWhatsApp() {
    KarobarHaptics.tap(haptic)
    val greeting = s.quickWhatsAppGreeting
    feedbackState = when (whatsAppLauncher(greeting)) {
      SupportLaunchResult.Launched -> SupportFeedbackState.OpeningWhatsApp
      SupportLaunchResult.Unavailable -> SupportFeedbackState.WhatsAppUnavailable(
        fallbackCopyText = KarobarSupportConfig.WHATSAPP_DISPLAY,
        fallbackEmailSubject = s.msgEmailSubjectPrefix,
        fallbackEmailBody = greeting,
      )
    }
  }

  fun triggerDirectEmail() {
    KarobarHaptics.tap(haptic)
    val subject = s.msgEmailSubjectPrefix
    feedbackState = when (emailLauncher(subject, "")) {
      SupportLaunchResult.Launched -> SupportFeedbackState.OpeningEmail
      SupportLaunchResult.Unavailable -> SupportFeedbackState.EmailUnavailable(
        fallbackCopyText = KarobarSupportConfig.EMAIL_ADDRESS,
      )
    }
  }

  Surface(
    modifier = modifier
      .fillMaxSize()
      .testTag("support_screen")
      .leftEdgeSwipeBack(enabled = true, onBack = onBack),
    color = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .imePadding()
        .navigationBarsPadding(),
    ) {
      // Top app bar
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
          Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
          ) {
            Row(
              modifier = Modifier
                .widthIn(max = 880.dp)
                .fillMaxWidth()
                .padding(horizontal = KarobarSpacing.sm, vertical = KarobarSpacing.sm),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.xs),
            ) {
              IconButton(
                onClick = {
                  KarobarHaptics.tap(haptic)
                  onBack()
                },
                modifier = Modifier
                  .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                  .testTag("support_back_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = s.backContentDescription,
                  tint = MaterialTheme.colorScheme.onSurface,
                )
              }
              Column(
                modifier = Modifier
                  .weight(1f)
                  .padding(end = KarobarSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = s.screenTitle,
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = s.screenSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
          HorizontalDivider(color = ledgerColors.cardBorder)
        }
      }

      // Live feedback banner pinned directly under header so launch/validation/error states
      // stay visible regardless of scroll position.
      ReducedMotionAnimatedVisibility(visible = feedbackState != null) {
        feedbackState?.let { currentFeedback ->
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(
                horizontal = KarobarSpacing.lg,
                vertical = KarobarSpacing.sm,
              ),
            contentAlignment = Alignment.Center,
          ) {
            SupportFeedbackBanner(
              state = currentFeedback,
              strings = strings,
              onCopyFallback = { text, isMessage ->
                triggerCopy(
                  label = if (isMessage) s.previewTitle else s.screenTitle,
                  text = text,
                  isMessage = isMessage,
                )
              },
              onEmailFallback = { subject, body ->
                KarobarHaptics.tap(haptic)
                feedbackState = when (emailLauncher(subject, body)) {
                  SupportLaunchResult.Launched -> SupportFeedbackState.OpeningEmail
                  SupportLaunchResult.Unavailable -> SupportFeedbackState.EmailUnavailable(
                    fallbackCopyText = body.ifBlank { KarobarSupportConfig.EMAIL_ADDRESS },
                  )
                }
              },
              onDismiss = { feedbackState = null },
              modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth(),
            )
          }
        }
      }

      // Scrollable body
      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        val horizontalPad = KarobarSpacing.lg
        val availableWidth = maxWidth - (horizontalPad * 2)
        val containerWidth = if (availableWidth < 880.dp) availableWidth else 880.dp
        val threeColChannels = containerWidth >= 960.dp
        val twoColChannels = containerWidth >= 540.dp
        val twoColCategories = containerWidth >= 600.dp
        val horizontalActions = containerWidth >= 600.dp

        Column(
          modifier = Modifier
            .fillMaxSize()
            .overscrollBounce()
            .verticalScroll(scrollState)
            .padding(horizontal = horizontalPad, vertical = KarobarSpacing.lg),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Column(
            modifier = Modifier
              .widthIn(max = 880.dp)
              .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(KarobarSpacing.xl),
          ) {
            // Section 1: Official Contact Channels
            Column(verticalArrangement = Arrangement.spacedBy(KarobarSpacing.md)) {
              Column(verticalArrangement = Arrangement.spacedBy(KarobarSpacing.xs)) {
                Text(
                  text = s.channelsSectionTitle,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = s.channelsSectionSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              val whatsAppChannel: @Composable (Modifier) -> Unit = { cardMod ->
                SupportChannelCard(
                  icon = Icons.AutoMirrored.Outlined.Chat,
                  title = s.whatsappTitle,
                  subtitle = s.whatsappSubtitle,
                  contactValue = KarobarSupportConfig.WHATSAPP_DISPLAY,
                  actionLabel = s.whatsappAction,
                  copyContentDescription = "${strings.copyLabel} ${KarobarSupportConfig.WHATSAPP_DISPLAY}",
                  accentColor = ledgerColors.whatsappTeal,
                  copied = copiedChannelKey == s.whatsappTitle,
                  copyPulseTrigger = if (copiedChannelKey == s.whatsappTitle) channelCopyTrigger else 0,
                  onActionClick = ::triggerDirectWhatsApp,
                  onCopyClick = {
                    triggerCopy(
                      label = s.whatsappTitle,
                      text = KarobarSupportConfig.WHATSAPP_DISPLAY,
                      isMessage = false,
                    )
                  },
                  modifier = cardMod
                    .staggeredEntrance(0)
                    .testTag("support_channel_whatsapp"),
                )
              }

              val emailChannel: @Composable (Modifier) -> Unit = { cardMod ->
                SupportChannelCard(
                  icon = Icons.Outlined.Email,
                  title = s.emailTitle,
                  subtitle = s.emailSubtitle,
                  contactValue = KarobarSupportConfig.EMAIL_ADDRESS,
                  actionLabel = s.emailAction,
                  copyContentDescription = "${strings.copyLabel} ${KarobarSupportConfig.EMAIL_ADDRESS}",
                  accentColor = MaterialTheme.colorScheme.primary,
                  copied = copiedChannelKey == s.emailTitle,
                  copyPulseTrigger = if (copiedChannelKey == s.emailTitle) channelCopyTrigger else 0,
                  onActionClick = ::triggerDirectEmail,
                  onCopyClick = {
                    triggerCopy(
                      label = s.emailTitle,
                      text = KarobarSupportConfig.EMAIL_ADDRESS,
                      isMessage = false,
                    )
                  },
                  modifier = cardMod
                    .staggeredEntrance(1)
                    .testTag("support_channel_email"),
                )
              }

              val phoneChannel: @Composable (Modifier) -> Unit = { cardMod ->
                SupportChannelCard(
                  icon = Icons.Outlined.Call,
                  title = s.phoneTitle,
                  subtitle = s.phoneSubtitle,
                  contactValue = KarobarSupportConfig.PHONE_DISPLAY,
                  actionLabel = s.phoneAction,
                  copyContentDescription = "${strings.copyLabel} ${KarobarSupportConfig.PHONE_DISPLAY}",
                  accentColor = ledgerColors.collect,
                  copied = copiedChannelKey == s.phoneTitle,
                  copyPulseTrigger = if (copiedChannelKey == s.phoneTitle) channelCopyTrigger else 0,
                  onActionClick = ::triggerCall,
                  onCopyClick = {
                    triggerCopy(
                      label = s.phoneTitle,
                      text = KarobarSupportConfig.PHONE_DISPLAY,
                      isMessage = false,
                    )
                  },
                  modifier = cardMod
                    .staggeredEntrance(2)
                    .testTag("support_channel_call"),
                )
              }

              when {
                threeColChannels -> {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.md),
                  ) {
                    whatsAppChannel(Modifier.weight(1f))
                    emailChannel(Modifier.weight(1f))
                    phoneChannel(Modifier.weight(1f))
                  }
                }
                twoColChannels -> {
                  Column(verticalArrangement = Arrangement.spacedBy(KarobarSpacing.md)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.md),
                    ) {
                      whatsAppChannel(Modifier.weight(1f))
                      emailChannel(Modifier.weight(1f))
                    }
                    phoneChannel(Modifier.fillMaxWidth())
                  }
                }
                else -> {
                  Column(verticalArrangement = Arrangement.spacedBy(KarobarSpacing.md)) {
                    whatsAppChannel(Modifier.fillMaxWidth())
                    emailChannel(Modifier.fillMaxWidth())
                    phoneChannel(Modifier.fillMaxWidth())
                  }
                }
              }

              SupportInfoNotice(
                icon = Icons.Outlined.Info,
                text = s.reviewBeforeSendNotice,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                iconTint = MaterialTheme.colorScheme.primary,
              )
            }

            // Section 2: Support Categories
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(categoriesRequester),
              verticalArrangement = Arrangement.spacedBy(KarobarSpacing.md),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(KarobarSpacing.xs)) {
                Text(
                  text = s.categoriesSectionTitle,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = s.categoriesSectionSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              val categories = SupportCategory.entries
              val onCategorySelect: (SupportCategory) -> Unit = { category ->
                KarobarHaptics.tap(haptic)
                selectedCategory = category
                if (feedbackState == SupportFeedbackState.ValidationError ||
                  feedbackState == SupportFeedbackState.FormCleared
                ) {
                  feedbackState = null
                }
                coroutineScope.launch {
                  delay(60L)
                  formRequester.bringIntoView()
                }
              }

              if (twoColCategories) {
                Column(verticalArrangement = Arrangement.spacedBy(KarobarSpacing.md)) {
                  categories.chunked(2).forEachIndexed { rowIdx, pair ->
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.md),
                    ) {
                      pair.forEachIndexed { colIdx, category ->
                        SupportCategoryCard(
                          category = category,
                          strings = s,
                          selected = selectedCategory == category,
                          onClick = { onCategorySelect(category) },
                          modifier = Modifier
                            .weight(1f)
                            .staggeredEntrance(rowIdx * 2 + colIdx),
                        )
                      }
                      if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                      }
                    }
                  }
                }
              } else {
                Column(verticalArrangement = Arrangement.spacedBy(KarobarSpacing.sm)) {
                  categories.forEachIndexed { idx, category ->
                    SupportCategoryCard(
                      category = category,
                      strings = s,
                      selected = selectedCategory == category,
                      onClick = { onCategorySelect(category) },
                      modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(idx),
                    )
                  }
                }
              }
            }

            // Section 3: Tailored Form for Selected Category
            AnimatedContent(
              targetState = selectedCategory,
              transitionSpec = {
                if (reducedMotion) {
                  EnterTransition.None togetherWith ExitTransition.None
                } else {
                  springContentTransform<SupportCategory?>()
                }
              },
              modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(formRequester)
                .shakeOnError(validationShakeTrigger),
              label = "support_form_transition",
            ) { activeCategory ->
            if (activeCategory != null) {
              val activeDraft = drafts[activeCategory] ?: SupportFormDraft()
              val activeErrors = validationErrors[activeCategory].orEmpty()
              val previewBody = remember(activeCategory, activeDraft, s) {
                buildSupportMessageBody(activeCategory, activeDraft, s)
              }
              val emailSubject = remember(activeCategory, activeDraft, s) {
                buildSupportEmailSubject(activeCategory, activeDraft, s)
              }

              FlobizSectionCard(
                cornerRadius = 14.dp,
                modifier = Modifier
                  .fillMaxWidth()
                  .animateContentSize(
                    animationSpec = if (reducedMotion) {
                      snap()
                    } else {
                      spring<IntSize>(dampingRatio = 0.82f, stiffness = 360f)
                    },
                  ),
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(KarobarSpacing.lg),
                  verticalArrangement = Arrangement.spacedBy(KarobarSpacing.lg),
                ) {
                  // Form header
                  if (horizontalActions) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.md),
                    ) {
                      Box(
                        modifier = Modifier
                          .size(40.dp)
                          .clip(KarobarShapes.Control)
                          .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector = activeCategory.icon(),
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(22.dp),
                        )
                      }
                      Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                      ) {
                        Text(
                          text = activeCategory.title(s),
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                          text = activeCategory.description(s),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      TextButton(
                        onClick = {
                          KarobarHaptics.tap(haptic)
                          coroutineScope.launch {
                            categoriesRequester.bringIntoView()
                          }
                        },
                        modifier = Modifier
                          .defaultMinSize(minHeight = 48.dp)
                          .testTag("support_change_category"),
                      ) {
                        Text(s.changeCategoryAction)
                      }
                    }
                  } else {
                    Column(
                      modifier = Modifier.fillMaxWidth(),
                      verticalArrangement = Arrangement.spacedBy(KarobarSpacing.xs),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.md),
                      ) {
                        Box(
                          modifier = Modifier
                            .size(40.dp)
                            .clip(KarobarShapes.Control)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                          contentAlignment = Alignment.Center,
                        ) {
                          Icon(
                            imageVector = activeCategory.icon(),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                          )
                        }
                        Column(
                          modifier = Modifier.weight(1f),
                          verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                          Text(
                            text = activeCategory.title(s),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                          )
                          Text(
                            text = activeCategory.description(s),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                      TextButton(
                        onClick = {
                          KarobarHaptics.tap(haptic)
                          coroutineScope.launch {
                            categoriesRequester.bringIntoView()
                          }
                        },
                        modifier = Modifier
                          .defaultMinSize(minHeight = 48.dp)
                          .testTag("support_change_category"),
                      ) {
                        Text(s.changeCategoryAction)
                      }
                    }
                  }

                  // Category-specific honest/safety notice
                  when (activeCategory) {
                    SupportCategory.FEATURE_CUSTOMISATION -> {
                      SupportInfoNotice(
                        icon = Icons.Outlined.Info,
                        text = s.customisationNotice,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        iconTint = MaterialTheme.colorScheme.primary,
                      )
                    }
                    SupportCategory.TECHNICAL_ISSUE -> {
                      SupportInfoNotice(
                        icon = Icons.Outlined.Shield,
                        text = s.technicalPrivacyNotice,
                        containerColor = ledgerColors.gstContainer,
                        contentColor = ledgerColors.onGstContainer,
                        iconTint = ledgerColors.gstBadge,
                      )
                    }
                    SupportCategory.NEW_FEATURE_SUGGESTION,
                    SupportCategory.GENERAL_QUERY,
                    SupportCategory.OTHER_ASSISTANCE,
                    -> Unit
                  }

                  HorizontalDivider(color = ledgerColors.cardBorder)

                  // Tailored fields
                  Column(verticalArrangement = Arrangement.spacedBy(KarobarSpacing.md)) {
                    when (activeCategory) {
                      SupportCategory.FEATURE_CUSTOMISATION -> {
                        SupportTextField(
                          value = activeDraft.featureToCustomise,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(featureToCustomise = value) }
                            clearFieldError(activeCategory, SupportField.FEATURE_TO_CUSTOMISE)
                          },
                          label = s.featureToCustomiseLabel,
                          placeholder = s.featureToCustomisePlaceholder,
                          isError = SupportField.FEATURE_TO_CUSTOMISE in activeErrors,
                          errorText = s.errorRequiredField,
                          singleLine = true,
                          testTag = "support_field_${SupportField.FEATURE_TO_CUSTOMISE.name}",
                        )
                        SupportTextField(
                          value = activeDraft.currentBehaviour,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(currentBehaviour = value) }
                            clearFieldError(activeCategory, SupportField.CURRENT_BEHAVIOUR)
                          },
                          label = s.currentBehaviourLabel,
                          placeholder = s.currentBehaviourPlaceholder,
                          isError = SupportField.CURRENT_BEHAVIOUR in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          testTag = "support_field_${SupportField.CURRENT_BEHAVIOUR.name}",
                        )
                        SupportTextField(
                          value = activeDraft.expectedBehaviour,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(expectedBehaviour = value) }
                            clearFieldError(activeCategory, SupportField.EXPECTED_BEHAVIOUR)
                          },
                          label = s.expectedBehaviourLabel,
                          placeholder = s.expectedBehaviourPlaceholder,
                          isError = SupportField.EXPECTED_BEHAVIOUR in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          testTag = "support_field_${SupportField.EXPECTED_BEHAVIOUR.name}",
                        )
                        SupportTextField(
                          value = activeDraft.reasonNeeded,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(reasonNeeded = value) }
                            clearFieldError(activeCategory, SupportField.REASON_NEEDED)
                          },
                          label = s.reasonNeededLabel,
                          placeholder = s.reasonNeededPlaceholder,
                          isError = SupportField.REASON_NEEDED in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          testTag = "support_field_${SupportField.REASON_NEEDED.name}",
                        )
                        SupportTextField(
                          value = activeDraft.additionalDetails,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(additionalDetails = value) }
                          },
                          label = "${s.additionalDetailsLabel} (${s.optionalTag})",
                          placeholder = s.additionalDetailsPlaceholder,
                          isError = false,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          isLast = true,
                          testTag = "support_field_ADDITIONAL_DETAILS",
                        )
                      }

                      SupportCategory.NEW_FEATURE_SUGGESTION -> {
                        SupportTextField(
                          value = activeDraft.featureName,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(featureName = value) }
                            clearFieldError(activeCategory, SupportField.FEATURE_NAME)
                          },
                          label = s.featureNameLabel,
                          placeholder = s.featureNamePlaceholder,
                          isError = SupportField.FEATURE_NAME in activeErrors,
                          errorText = s.errorRequiredField,
                          singleLine = true,
                          testTag = "support_field_${SupportField.FEATURE_NAME.name}",
                        )
                        SupportTextField(
                          value = activeDraft.featureDescription,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(featureDescription = value) }
                            clearFieldError(activeCategory, SupportField.FEATURE_DESCRIPTION)
                          },
                          label = s.featureDescriptionLabel,
                          placeholder = s.featureDescriptionPlaceholder,
                          isError = SupportField.FEATURE_DESCRIPTION in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          testTag = "support_field_${SupportField.FEATURE_DESCRIPTION.name}",
                        )
                        SupportTextField(
                          value = activeDraft.problemSolved,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(problemSolved = value) }
                            clearFieldError(activeCategory, SupportField.PROBLEM_SOLVED)
                          },
                          label = s.problemSolvedLabel,
                          placeholder = s.problemSolvedPlaceholder,
                          isError = SupportField.PROBLEM_SOLVED in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          testTag = "support_field_${SupportField.PROBLEM_SOLVED.name}",
                        )
                        SupportTextField(
                          value = activeDraft.suggestionAdditionalDetails,
                          onValueChange = { value ->
                            updateDraft(activeCategory) {
                              it.copy(suggestionAdditionalDetails = value)
                            }
                          },
                          label = "${s.additionalDetailsLabel} (${s.optionalTag})",
                          placeholder = s.additionalDetailsPlaceholder,
                          isError = false,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          isLast = true,
                          testTag = "support_field_SUGGESTION_ADDITIONAL_DETAILS",
                        )
                      }

                      SupportCategory.TECHNICAL_ISSUE -> {
                        SupportTextField(
                          value = activeDraft.issueTitle,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(issueTitle = value) }
                            clearFieldError(activeCategory, SupportField.ISSUE_TITLE)
                          },
                          label = s.issueTitleLabel,
                          placeholder = s.issueTitlePlaceholder,
                          isError = SupportField.ISSUE_TITLE in activeErrors,
                          errorText = s.errorRequiredField,
                          singleLine = true,
                          testTag = "support_field_${SupportField.ISSUE_TITLE.name}",
                        )
                        SupportTextField(
                          value = activeDraft.issueDescription,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(issueDescription = value) }
                            clearFieldError(activeCategory, SupportField.ISSUE_DESCRIPTION)
                          },
                          label = s.issueDescriptionLabel,
                          placeholder = s.issueDescriptionPlaceholder,
                          isError = SupportField.ISSUE_DESCRIPTION in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          testTag = "support_field_${SupportField.ISSUE_DESCRIPTION.name}",
                        )
                        SupportTextField(
                          value = activeDraft.tryingToDo,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(tryingToDo = value) }
                            clearFieldError(activeCategory, SupportField.TRYING_TO_DO)
                          },
                          label = s.tryingToDoLabel,
                          placeholder = s.tryingToDoPlaceholder,
                          isError = SupportField.TRYING_TO_DO in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          testTag = "support_field_${SupportField.TRYING_TO_DO.name}",
                        )
                        SupportTextField(
                          value = activeDraft.whatHappened,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(whatHappened = value) }
                            clearFieldError(activeCategory, SupportField.WHAT_HAPPENED)
                          },
                          label = s.whatHappenedLabel,
                          placeholder = s.whatHappenedPlaceholder,
                          isError = SupportField.WHAT_HAPPENED in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          testTag = "support_field_${SupportField.WHAT_HAPPENED.name}",
                        )
                        SupportTextField(
                          value = activeDraft.whatExpected,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(whatExpected = value) }
                            clearFieldError(activeCategory, SupportField.WHAT_EXPECTED)
                          },
                          label = s.whatExpectedLabel,
                          placeholder = s.whatExpectedPlaceholder,
                          isError = SupportField.WHAT_EXPECTED in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 2,
                          maxLines = 5,
                          isLast = true,
                          testTag = "support_field_${SupportField.WHAT_EXPECTED.name}",
                        )
                      }

                      SupportCategory.GENERAL_QUERY,
                      SupportCategory.OTHER_ASSISTANCE,
                      -> {
                        SupportTextField(
                          value = activeDraft.topic,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(topic = value) }
                          },
                          label = "${s.topicLabel} (${s.optionalTag})",
                          placeholder = s.topicPlaceholder,
                          isError = false,
                          errorText = s.errorRequiredField,
                          singleLine = true,
                          testTag = "support_field_TOPIC",
                        )
                        SupportTextField(
                          value = activeDraft.message,
                          onValueChange = { value ->
                            updateDraft(activeCategory) { it.copy(message = value) }
                            clearFieldError(activeCategory, SupportField.MESSAGE)
                          },
                          label = s.messageLabel,
                          placeholder = s.messagePlaceholder,
                          isError = SupportField.MESSAGE in activeErrors,
                          errorText = s.errorRequiredField,
                          minLines = 3,
                          maxLines = 7,
                          isLast = true,
                          testTag = "support_field_${SupportField.MESSAGE.name}",
                        )
                      }
                    }
                  }

                  // Live Message Preview Card
                  Surface(
                    color = ledgerColors.canvasAlt,
                    shape = KarobarShapes.Card,
                    border = BorderStroke(1.dp, ledgerColors.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(KarobarSpacing.md),
                      verticalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
                    ) {
                      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                          text = s.previewTitle,
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                          text = s.previewHint,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = KarobarShapes.Small,
                        border = BorderStroke(1.dp, ledgerColors.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                      ) {
                        Text(
                          text = previewBody,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurface,
                          modifier = Modifier.padding(KarobarSpacing.md),
                        )
                      }
                      FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(KarobarSpacing.xs),
                      ) {
                        OutlinedButton(
                          onClick = {
                            triggerCopy(
                              label = s.previewTitle,
                              text = previewBody,
                              isMessage = true,
                            )
                          },
                          shape = KarobarShapes.Control,
                          modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .pulseSuccess(copySuccessTrigger, color = ledgerColors.collect)
                            .testTag("support_copy_message"),
                        ) {
                          BlurredIconCrossfade(targetState = messageCopiedRecently) { copied ->
                            Icon(
                              imageVector = if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy,
                              contentDescription = null,
                              tint = if (copied) ledgerColors.collect else MaterialTheme.colorScheme.primary,
                              modifier = Modifier.size(18.dp),
                            )
                          }
                          Spacer(modifier = Modifier.width(6.dp))
                          Text(s.copyMessageButton)
                        }
                        TextButton(
                          onClick = {
                            KarobarHaptics.tap(haptic)
                            drafts = drafts - activeCategory
                            validationErrors = validationErrors - activeCategory
                            feedbackState = SupportFeedbackState.FormCleared
                          },
                          colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                          ),
                          modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("support_clear_form"),
                        ) {
                          Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                          )
                          Spacer(modifier = Modifier.width(6.dp))
                          Text(s.clearFormButton)
                        }
                      }
                    }
                  }

                  // Action buttons
                  val onSubmitWhatsApp: () -> Unit = {
                    KarobarHaptics.tap(haptic)
                    val errors = validateSupportDraft(activeCategory, activeDraft)
                    if (errors.isNotEmpty()) {
                      validationErrors = validationErrors + (activeCategory to errors)
                      validationShakeTrigger++
                      feedbackState = SupportFeedbackState.ValidationError
                    } else {
                      validationErrors = validationErrors - activeCategory
                      feedbackState = when (whatsAppLauncher(previewBody)) {
                        SupportLaunchResult.Launched -> SupportFeedbackState.OpeningWhatsApp
                        SupportLaunchResult.Unavailable -> SupportFeedbackState.WhatsAppUnavailable(
                          fallbackCopyText = previewBody,
                          fallbackEmailSubject = emailSubject,
                          fallbackEmailBody = previewBody,
                        )
                      }
                    }
                  }

                  val onSubmitEmail: () -> Unit = {
                    KarobarHaptics.tap(haptic)
                    val errors = validateSupportDraft(activeCategory, activeDraft)
                    if (errors.isNotEmpty()) {
                      validationErrors = validationErrors + (activeCategory to errors)
                      validationShakeTrigger++
                      feedbackState = SupportFeedbackState.ValidationError
                    } else {
                      validationErrors = validationErrors - activeCategory
                      feedbackState = when (emailLauncher(emailSubject, previewBody)) {
                        SupportLaunchResult.Launched -> SupportFeedbackState.OpeningEmail
                        SupportLaunchResult.Unavailable -> SupportFeedbackState.EmailUnavailable(
                          fallbackCopyText = previewBody,
                        )
                      }
                    }
                  }

                  val callButtonText = if (s.callDirectlyButton.contains(KarobarSupportConfig.PHONE_DISPLAY)) {
                    s.callDirectlyButton
                  } else {
                    "${s.callDirectlyButton} (${KarobarSupportConfig.PHONE_DISPLAY})"
                  }

                  val whatsAppBg = ledgerColors.whatsappTeal
                  val whatsAppFg = contrastOnAccent(whatsAppBg)

                  if (horizontalActions) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Button(
                        onClick = onSubmitWhatsApp,
                        shape = KarobarShapes.Control,
                        colors = ButtonDefaults.buttonColors(
                          containerColor = whatsAppBg,
                          contentColor = whatsAppFg,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                          .weight(1.2f)
                          .defaultMinSize(minHeight = 48.dp)
                          .testTag("support_submit_whatsapp"),
                      ) {
                        Icon(
                          imageVector = Icons.AutoMirrored.Outlined.Chat,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = s.sendViaWhatsAppButton,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      OutlinedButton(
                        onClick = onSubmitEmail,
                        shape = KarobarShapes.Control,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        colors = ButtonDefaults.outlinedButtonColors(
                          contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                          .weight(1.1f)
                          .defaultMinSize(minHeight = 48.dp)
                          .testTag("support_submit_email"),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Email,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = s.sendViaEmailButton,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      TextButton(
                        onClick = ::triggerCall,
                        colors = ButtonDefaults.textButtonColors(
                          contentColor = ledgerColors.collect,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                          .defaultMinSize(minHeight = 48.dp)
                          .testTag("support_form_call"),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Call,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                          text = callButtonText,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  } else {
                    Column(
                      modifier = Modifier.fillMaxWidth(),
                      verticalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
                    ) {
                      Button(
                        onClick = onSubmitWhatsApp,
                        shape = KarobarShapes.Control,
                        colors = ButtonDefaults.buttonColors(
                          containerColor = whatsAppBg,
                          contentColor = whatsAppFg,
                        ),
                        modifier = Modifier
                          .fillMaxWidth()
                          .defaultMinSize(minHeight = 48.dp)
                          .testTag("support_submit_whatsapp"),
                      ) {
                        Icon(
                          imageVector = Icons.AutoMirrored.Outlined.Chat,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = s.sendViaWhatsAppButton,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      OutlinedButton(
                        onClick = onSubmitEmail,
                        shape = KarobarShapes.Control,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        colors = ButtonDefaults.outlinedButtonColors(
                          contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier
                          .fillMaxWidth()
                          .defaultMinSize(minHeight = 48.dp)
                          .testTag("support_submit_email"),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Email,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = s.sendViaEmailButton,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      TextButton(
                        onClick = ::triggerCall,
                        colors = ButtonDefaults.textButtonColors(
                          contentColor = ledgerColors.collect,
                        ),
                        modifier = Modifier
                          .fillMaxWidth()
                          .defaultMinSize(minHeight = 48.dp)
                          .testTag("support_form_call"),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Call,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                          text = callButtonText,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                  }
                }
              }
            }
            }

            Spacer(modifier = Modifier.height(KarobarSpacing.md))
          }
        }
      }
    }
  }
}

@Composable
private fun SupportChannelCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  contactValue: String,
  actionLabel: String,
  copyContentDescription: String,
  accentColor: Color,
  copied: Boolean = false,
  copyPulseTrigger: Int = 0,
  onActionClick: () -> Unit,
  onCopyClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val interactionSource = remember { MutableInteractionSource() }
  val onAccent = contrastOnAccent(accentColor)

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = KarobarShapes.Card,
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = modifier
      .pressScaleFeedback(interactionSource)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onActionClick,
      ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(KarobarSpacing.md),
      verticalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(KarobarShapes.Control)
            .background(accentColor.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp),
          )
        }
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = contactValue,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = accentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onCopyClick,
          modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .pulseSuccess(copyPulseTrigger, color = ledgerColors.collect)
            .semantics { contentDescription = copyContentDescription },
        ) {
          BlurredIconCrossfade(targetState = copied) { isCopied ->
            Icon(
              imageVector = if (isCopied) Icons.Filled.Check else Icons.Outlined.ContentCopy,
              contentDescription = null,
              tint = if (isCopied) ledgerColors.collect else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      Button(
        onClick = onActionClick,
        shape = KarobarShapes.Control,
        colors = ButtonDefaults.buttonColors(
          containerColor = accentColor,
          contentColor = onAccent,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun SupportCategoryCard(
  category: SupportCategory,
  strings: SupportStrings,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val interactionSource = remember { MutableInteractionSource() }
  val borderColor by animateColorAsState(
    targetValue = if (selected) MaterialTheme.colorScheme.primary else ledgerColors.cardBorder,
    animationSpec = tween(durationMillis = KarobarMotion.DURATION_FAST),
    label = "category_border",
  )
  val containerColor by animateColorAsState(
    targetValue = if (selected) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    } else {
      MaterialTheme.colorScheme.surface
    },
    animationSpec = tween(durationMillis = KarobarMotion.DURATION_FAST),
    label = "category_bg",
  )

  Card(
    colors = CardDefaults.cardColors(containerColor = containerColor),
    shape = KarobarShapes.Card,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .pressScaleFeedback(interactionSource)
      .semantics { this.selected = selected }
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .testTag("support_category_${category.name}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.md),
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(KarobarShapes.Control)
          .background(
            if (selected) {
              MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            } else {
              MaterialTheme.colorScheme.surfaceVariant
            },
          ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = category.icon(),
          contentDescription = null,
          tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = category.title(strings),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = category.description(strings),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BlurredIconCrossfade(targetState = selected) { isSelected ->
        if (isSelected) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
        } else {
          StatusPill(
            text = strings.selectCategoryAction,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun SupportInfoNotice(
  icon: ImageVector,
  text: String,
  containerColor: Color,
  contentColor: Color,
  iconTint: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = containerColor,
    shape = KarobarShapes.Control,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = KarobarSpacing.md, vertical = 10.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier
          .padding(top = 1.dp)
          .size(18.dp),
      )
      Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = contentColor,
      )
    }
  }
}

@Composable
private fun SupportTextField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  placeholder: String,
  isError: Boolean,
  errorText: String,
  testTag: String,
  modifier: Modifier = Modifier,
  singleLine: Boolean = false,
  minLines: Int = 1,
  maxLines: Int = if (singleLine) 1 else 5,
  isLast: Boolean = false,
) {
  val ledgerColors = LocalLedgerColors.current
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    placeholder = {
      Text(
        text = placeholder,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    isError = isError,
    supportingText = if (isError) {
      { Text(errorText) }
    } else {
      null
    },
    singleLine = singleLine,
    minLines = minLines,
    maxLines = maxLines,
    shape = KarobarShapes.Control,
    keyboardOptions = KeyboardOptions(
      capitalization = KeyboardCapitalization.Sentences,
      imeAction = if (isLast && singleLine) ImeAction.Done else if (singleLine) ImeAction.Next else ImeAction.Default,
    ),
    colors = OutlinedTextFieldDefaults.colors(
      focusedContainerColor = MaterialTheme.colorScheme.surface,
      unfocusedContainerColor = MaterialTheme.colorScheme.surface,
      focusedBorderColor = MaterialTheme.colorScheme.primary,
      unfocusedBorderColor = ledgerColors.cardBorder,
    ),
    modifier = modifier
      .fillMaxWidth()
      .testTag(testTag),
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupportFeedbackBanner(
  state: SupportFeedbackState,
  strings: AppStrings,
  onCopyFallback: (String, Boolean) -> Unit,
  onEmailFallback: (String, String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = strings.support
  val ledgerColors = LocalLedgerColors.current

  val (icon, message, bg, fg, iconTint) = when (state) {
    SupportFeedbackState.OpeningWhatsApp -> BannerStyle(
      icon = Icons.AutoMirrored.Outlined.Chat,
      message = s.openingWhatsAppFeedback,
      containerColor = ledgerColors.whatsappTeal.copy(alpha = 0.14f),
      contentColor = MaterialTheme.colorScheme.onSurface,
      iconTint = ledgerColors.whatsappTeal,
    )
    SupportFeedbackState.OpeningEmail -> BannerStyle(
      icon = Icons.Outlined.Email,
      message = s.openingEmailFeedback,
      containerColor = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      iconTint = MaterialTheme.colorScheme.primary,
    )
    SupportFeedbackState.OpeningDialer -> BannerStyle(
      icon = Icons.Outlined.Call,
      message = s.openingDialerFeedback,
      containerColor = ledgerColors.collectContainer,
      contentColor = ledgerColors.onCollectContainer,
      iconTint = ledgerColors.collect,
    )
    is SupportFeedbackState.WhatsAppUnavailable -> BannerStyle(
      icon = Icons.Filled.ErrorOutline,
      message = s.whatsappUnavailableFeedback,
      containerColor = MaterialTheme.colorScheme.errorContainer,
      contentColor = MaterialTheme.colorScheme.onErrorContainer,
      iconTint = MaterialTheme.colorScheme.error,
    )
    is SupportFeedbackState.EmailUnavailable -> BannerStyle(
      icon = Icons.Filled.ErrorOutline,
      message = s.emailUnavailableFeedback,
      containerColor = MaterialTheme.colorScheme.errorContainer,
      contentColor = MaterialTheme.colorScheme.onErrorContainer,
      iconTint = MaterialTheme.colorScheme.error,
    )
    SupportFeedbackState.DialerUnavailable -> BannerStyle(
      icon = Icons.Filled.ErrorOutline,
      message = s.dialerUnavailableFeedback,
      containerColor = MaterialTheme.colorScheme.errorContainer,
      contentColor = MaterialTheme.colorScheme.onErrorContainer,
      iconTint = MaterialTheme.colorScheme.error,
    )
    SupportFeedbackState.ValidationError -> BannerStyle(
      icon = Icons.Filled.ErrorOutline,
      message = s.errorFixHighlightedFields,
      containerColor = MaterialTheme.colorScheme.errorContainer,
      contentColor = MaterialTheme.colorScheme.onErrorContainer,
      iconTint = MaterialTheme.colorScheme.error,
    )
    SupportFeedbackState.CopiedMessage -> BannerStyle(
      icon = Icons.Filled.CheckCircle,
      message = s.copiedFeedback,
      containerColor = ledgerColors.collectContainer,
      contentColor = ledgerColors.onCollectContainer,
      iconTint = ledgerColors.collect,
    )
    SupportFeedbackState.CopiedContact -> BannerStyle(
      icon = Icons.Filled.CheckCircle,
      message = s.copiedFallbackContact,
      containerColor = ledgerColors.collectContainer,
      contentColor = ledgerColors.onCollectContainer,
      iconTint = ledgerColors.collect,
    )
    SupportFeedbackState.FormCleared -> BannerStyle(
      icon = Icons.Outlined.Info,
      message = s.formClearedFeedback,
      containerColor = MaterialTheme.colorScheme.surfaceVariant,
      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      iconTint = MaterialTheme.colorScheme.primary,
    )
  }

  Surface(
    color = bg,
    shape = KarobarShapes.Card,
    border = BorderStroke(1.dp, iconTint.copy(alpha = 0.28f)),
    modifier = modifier.testTag("support_feedback_banner"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = KarobarSpacing.md, end = KarobarSpacing.xs, top = 6.dp, bottom = 6.dp),
      verticalArrangement = Arrangement.spacedBy(KarobarSpacing.xs),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = message,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          color = fg,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = strings.closeLabel,
            tint = fg,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      when (state) {
        is SupportFeedbackState.WhatsAppUnavailable -> {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(KarobarSpacing.xs),
            modifier = Modifier.padding(bottom = 4.dp),
          ) {
            TextButton(
              onClick = {
                onCopyFallback(
                  state.fallbackCopyText,
                  state.fallbackCopyText != KarobarSupportConfig.WHATSAPP_DISPLAY,
                )
              },
              colors = ButtonDefaults.textButtonColors(contentColor = fg),
              modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
              Text(
                if (state.fallbackCopyText == KarobarSupportConfig.WHATSAPP_DISPLAY) {
                  strings.copyLabel
                } else {
                  s.copyMessageButton
                },
              )
            }
            if (state.fallbackEmailSubject != null) {
              TextButton(
                onClick = {
                  onEmailFallback(state.fallbackEmailSubject, state.fallbackEmailBody.orEmpty())
                },
                colors = ButtonDefaults.textButtonColors(contentColor = fg),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
              ) {
                Text(s.emailAction)
              }
            }
          }
        }
        is SupportFeedbackState.EmailUnavailable -> {
          TextButton(
            onClick = {
              onCopyFallback(
                state.fallbackCopyText,
                state.fallbackCopyText != KarobarSupportConfig.EMAIL_ADDRESS,
              )
            },
            colors = ButtonDefaults.textButtonColors(contentColor = fg),
            modifier = Modifier
              .defaultMinSize(minHeight = 48.dp)
              .padding(bottom = 4.dp),
          ) {
            Text(
              if (state.fallbackCopyText == KarobarSupportConfig.EMAIL_ADDRESS) {
                strings.copyLabel
              } else {
                s.copyMessageButton
              },
            )
          }
        }
        SupportFeedbackState.DialerUnavailable -> {
          TextButton(
            onClick = { onCopyFallback(KarobarSupportConfig.PHONE_DISPLAY, false) },
            colors = ButtonDefaults.textButtonColors(contentColor = fg),
            modifier = Modifier
              .defaultMinSize(minHeight = 48.dp)
              .padding(bottom = 4.dp),
          ) {
            Text("${strings.copyLabel} ${KarobarSupportConfig.PHONE_DISPLAY}")
          }
        }
        else -> Unit
      }
    }
  }
}

private data class BannerStyle(
  val icon: ImageVector,
  val message: String,
  val containerColor: Color,
  val contentColor: Color,
  val iconTint: Color,
)
