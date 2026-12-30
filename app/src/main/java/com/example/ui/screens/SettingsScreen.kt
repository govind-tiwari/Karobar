package com.example.ui.screens

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.auth.BiometricLockHelper
import com.example.data.local.BusinessEntity
import com.example.data.local.CategoryEntity
import com.example.domain.InvoiceTheme
import com.example.pdf.EscPosThermalPrinter
import com.example.ui.components.CropPreset
import com.example.ui.components.ImageCropperDialog
import com.example.ui.components.TypedSignatureGeneratorSheet
import com.example.ui.components.TypedSignaturePreviewBox
import com.example.ui.components.TypedSignatureStyle
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.SyncUiState
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons.AutoMirrored
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.domain.BusinessConfigCodec
import com.example.domain.BusinessCustomConfig
import com.example.ui.theme.overscrollBounce
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  activeBusiness: BusinessEntity,
  userEmail: String?,
  lastSyncMs: Long,
  pendingSyncCount: Int,
  syncState: SyncUiState,
  themeMode: String,
  onSetThemeMode: (String) -> Unit,
  onEditBusiness: () -> Unit,
  onAddBusiness: () -> Unit,
  onSyncNow: () -> Unit,
  onBuildBackupJson: () -> String,
  onSignOut: () -> Unit,
  contentPadding: PaddingValues,
  appLanguage: String = "en",
  onSetLanguage: (String) -> Unit = {},
  biometricEnabled: Boolean = false,
  onSetBiometric: (Boolean) -> Unit = {},
  onUpdateBranding: (
    logoPath: String?,
    signaturePath: String?,
    themeId: String?,
    colorHex: String?,
    loyaltyEnabled: Boolean?,
    loyaltyRate: Int?,
    godownEnabled: Boolean?,
    gstRegType: String?,
  ) -> Unit = { _, _, _, _, _, _, _, _ -> },
  onCloseFiscalYear: (String) -> Unit = {},
  onRestoreJsonBackup: (String) -> Unit = {},
  onBuildItemsCsv: () -> String = { "" },
  onBuildPartiesCsv: () -> String = { "" },
  thermalWidthMm: Int = 80,
  onSetThermalWidth: (Int) -> Unit = {},
  printerMac: String = "",
  onSetPrinterMac: (String) -> Unit = {},
  strings: AppStrings = AppLocalization.forLang("en"),
  pinLockEnabled: Boolean = false,
  hasPinConfigured: Boolean = activeBusiness.pinHash.isNotBlank(),
  onSetBusinessPin: (String) -> Unit = {},
  onDisableBusinessPin: () -> Unit = {},
  onSetAllowNegativeStock: (Boolean) -> Unit = {},
  onUpdateReferredByCode: (String) -> Unit = {},
  onResetBusinessData: () -> Unit = {},
  onOpenInvoiceSettings: () -> Unit = {},
  onOpenStaffAttendance: () -> Unit = {},
  onOpenLoyalty: () -> Unit = {},
  onOpenGstFinder: () -> Unit = {},
  onOpenRecycleBin: () -> Unit = {},
  overdueAlertsEnabled: Boolean = true,
  onToggleOverdueAlerts: (Boolean) -> Unit = {},
  dailySummaryEnabled: Boolean = true,
  onToggleDailySummary: (Boolean) -> Unit = {},
  staffReminderEnabled: Boolean = false,
  onToggleStaffReminder: (Boolean) -> Unit = {},
  onSaveCustomFieldsConfig: (String) -> Unit = {},
  canResetData: Boolean = true,
  openHelpTrigger: Int = 0,
  categories: List<CategoryEntity> = emptyList(),
  onSaveCategory: ((name: String, categoryType: String) -> Unit)? = null,
  onRenameCategory: ((CategoryEntity, String) -> Unit)? = null,
  onDeleteCategory: ((CategoryEntity) -> Unit)? = null,
  isJoinedStaffDevice: Boolean = false,
  onJoinByCode: ((String) -> Unit)? = null,
  onDeleteBusiness: ((businessId: String) -> Unit)? = null,
  onSaveTypedSignature: ((text: String, styleId: String, colorHex: String) -> Unit)? = null,
  onClearTypedSignature: (() -> Unit)? = null,
  entitlement: com.example.domain.EntitlementState = com.example.domain.EntitlementState(billingEnforcementEnabled = false),
  staffInheritedPlanTier: com.example.domain.PlanTier? = null,
  onOpenPricing: (() -> Unit)? = null,
  onDeleteAccount: ((onResult: (Result<Unit>) -> Unit) -> Unit)? = null,
  accountDeletionInProgress: Boolean = false,
  onOpenContactSupport: () -> Unit = {},
) {
  val context = LocalContext.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }
  var showSignaturePad by remember { mutableStateOf(false) }
  var showTypedSigSheet by remember { mutableStateOf(false) }
  var showThemePicker by remember { mutableStateOf(false) }
  var showCloseFyDialog by remember { mutableStateOf(false) }
  var showPrinterPicker by remember { mutableStateOf(false) }
  var showPinDialog by remember { mutableStateOf(false) }
  var showResetDialog by remember { mutableStateOf(false) }
  var showDeleteBusinessDialog by remember { mutableStateOf(false) }
  var deleteBusinessConfirmText by remember { mutableStateOf("") }
  var showTemplateSettings by remember { mutableStateOf(false) }
  var showCategoryManager by remember { mutableStateOf(false) }
  var showHelpDialog by remember(openHelpTrigger) { mutableStateOf(openHelpTrigger > 0) }
  var showJoinDialog by remember { mutableStateOf(false) }
  var joinCodeInput by remember { mutableStateOf("") }
  val currentCustomCfg = remember(activeBusiness.customFieldsConfigJson) {
    BusinessConfigCodec.parseCustomConfig(activeBusiness.customFieldsConfigJson)
  }
  var pinDraft by remember { mutableStateOf("") }
  var pinConfirm by remember { mutableStateOf("") }
  var pinError by remember { mutableStateOf<String?>(null) }
  var resetConfirmText by remember { mutableStateOf("") }
  var referredByDraft by remember(activeBusiness.id, activeBusiness.referredByCode) { mutableStateOf(activeBusiness.referredByCode) }
  var pairedDevices by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }
  var fyNewPrefix by remember { mutableStateOf("${activeBusiness.invoicePrefix.trimEnd('-')}-26-") }

  val btPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        pairedDevices = EscPosThermalPrinter.getPairedDevices(context)
        showPrinterPicker = true
      }
    }

  var pendingLogoCropUri by remember { mutableStateOf<Uri?>(null) }
  var pendingSigCropUri by remember { mutableStateOf<Uri?>(null) }
  var brandingError by remember { mutableStateOf<String?>(null) }

  val logoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) pendingLogoCropUri = uri
    }

  val sigImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) pendingSigCropUri = uri
    }

  pendingLogoCropUri?.let { uri ->
    ImageCropperDialog(
      title = "Crop Business Logo",
      sourceUri = uri,
      filePrefix = "logo_${activeBusiness.id}",
      defaultPreset = CropPreset.LOGO,
      outputMaxWidthPx = 600,
      onReplaceImage = { pendingLogoCropUri = null; logoPicker.launch("image/*") },
      onDismiss = { pendingLogoCropUri = null },
      onCroppedSaved = { path ->
        brandingError = null
        onUpdateBranding(path, null, null, null, null, null, null, null)
        pendingLogoCropUri = null
      },
      onError = { err -> brandingError = err },
    )
  }

  pendingSigCropUri?.let { uri ->
    ImageCropperDialog(
      title = "Crop Signature",
      sourceUri = uri,
      filePrefix = "sig_${activeBusiness.id}",
      defaultPreset = CropPreset.SIGNATURE,
      outputMaxWidthPx = 800,
      onReplaceImage = { pendingSigCropUri = null; sigImagePicker.launch("image/*") },
      onDismiss = { pendingSigCropUri = null },
      onCroppedSaved = { path ->
        brandingError = null
        onUpdateBranding(null, path, null, null, null, null, null, null)
        pendingSigCropUri = null
      },
      onError = { err -> brandingError = err },
    )
  }

  val restorePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (!text.isNullOrBlank()) onRestoreJsonBackup(text)
      }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().overscrollBounce().testTag("settings_lazy_column"),
    contentPadding =
      PaddingValues(
        top = contentPadding.calculateTopPadding() + 12.dp,
        bottom = contentPadding.calculateBottomPadding() + 92.dp,
        start = 16.dp,
        end = 16.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Text(
        strings.settingsTitle,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      )
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
          if (isJoinedStaffDevice && com.example.domain.KarobarBillingConfig.PAID_PLANS_ENABLED) {
            val inherited = staffInheritedPlanTier ?: com.example.domain.PlanTier.FREE
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().testTag("settings_staff_plan_badge_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    "Plan: ${inherited.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    "Provided by business owner • Read-only badge",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          } else if (onOpenPricing != null) {
            Surface(
              onClick = onOpenPricing,
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth().testTag("settings_open_pricing_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    "Plan: ${entitlement.effectiveTier().displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val planSubtitle = when {
                    entitlement.isPaidPlanActive() && (entitlement.planTier == com.example.domain.PlanTier.BUSINESS || entitlement.planTier == com.example.domain.PlanTier.PLUS) -> {
                      val expiryPart = if (entitlement.expiresAtMs > 0L) {
                        val fmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.ENGLISH)
                        " • Valid till ${fmt.format(java.util.Date(entitlement.expiresAtMs))}"
                      } else {
                        " • Manage plan & invoices"
                      }
                      "Active • ${entitlement.planTier.displayName}$expiryPart"
                    }
                    entitlement.isTrialActive() -> {
                      val days = entitlement.trialDaysRemaining()
                      "Trial active ($days day${if (days == 1) "" else "s"} left)"
                    }
                    else -> "Upgrade • Founder ₹99 Yr 1 • Refer & Earn (+1 mo free)"
                  }
                  Text(
                    planSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text("View", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
              }
            }
          }
          Text(activeBusiness.legalName, style = MaterialTheme.typography.titleLarge)
          Text(
            "${activeBusiness.stateName} (${activeBusiness.stateCode})${if (activeBusiness.gstin.isNotBlank()) " • GSTIN: ${activeBusiness.gstin}" else ""}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            "Prefix: ${activeBusiness.invoicePrefix} • Next Bill #: ${activeBusiness.nextInvoiceNumber}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
              onClick = onEditBusiness,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("edit_business_profile_btn"),
            ) {
              Icon(Icons.Filled.Edit, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text(strings.editProfileLabel)
            }
            OutlinedButton(
              onClick = onAddBusiness,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("add_another_business_btn"),
            ) {
              Icon(Icons.Filled.AddBusiness, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text(strings.newBusinessLabel)
            }
          }
          if (onJoinByCode != null) {
            OutlinedButton(
              onClick = {
                joinCodeInput = ""
                showJoinDialog = true
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("settings_join_business_btn"),
            ) {
              Icon(Icons.Filled.GroupAdd, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text(strings.joinBusinessLabel)
            }
          }
        }
      }
    }

    item {
      com.example.ui.components.FlobizSectionCard(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        com.example.ui.components.ActionTileRow(
          icon = Icons.Filled.Tune,
          title = strings.invoiceSettingsTitle,
          subtitle = strings.invoiceSettingsSubtitle,
          onClick = onOpenInvoiceSettings,
          showDivider = true,
        )
        com.example.ui.components.ActionTileRow(
          icon = Icons.Filled.Badge,
          title = strings.staffAttendanceTitle,
          subtitle = strings.staffAttendanceSubtitle,
          onClick = onOpenStaffAttendance,
          showDivider = true,
        )
        com.example.ui.components.ActionTileRow(
          icon = Icons.Filled.CardGiftcard,
          title = strings.loyaltyTitle,
          subtitle = strings.loyaltySubtitle,
          onClick = onOpenLoyalty,
          showDivider = true,
        )
        com.example.ui.components.ActionTileRow(
          icon = Icons.Filled.RestoreFromTrash,
          title = strings.recoverDeletedInvoicesLabel,
          subtitle = strings.recycleBinSubtitle,
          onClick = onOpenRecycleBin,
          showDivider = true,
        )
        com.example.ui.components.ActionTileRow(
          icon = Icons.Filled.Tune,
          title = strings.templateSettingsTitle,
          subtitle = strings.templateSettingsSubtitle,
          onClick = { showTemplateSettings = true },
          showDivider = true,
        )
        com.example.ui.components.ActionTileRow(
          icon = Icons.AutoMirrored.Filled.HelpOutline,
          title = strings.helpAndFaqLabel,
          subtitle = strings.helpChecklistSubtitle,
          onClick = { showHelpDialog = true },
          showDivider = true,
        )
        com.example.ui.components.ActionTileRow(
          icon = Icons.Outlined.SupportAgent,
          title = strings.support.entryTitle,
          subtitle = strings.support.entrySubtitle,
          onClick = onOpenContactSupport,
          showDivider = true,
          modifier = Modifier.testTag("settings_contact_support"),
        )
        com.example.ui.components.ActionTileRow(
          icon = Icons.Filled.Percent,
          title = strings.gstFinderTitle,
          subtitle = strings.gstFinderSubtitle,
          onClick = onOpenGstFinder,
        )
      }
    }

    item {
      val notifPermGranted = remember {
        mutableStateOf(
          android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
            androidx.core.content.ContextCompat.checkSelfPermission(
              context,
              android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED,
        )
      }
      val notifPermLauncher =
        androidx.activity.compose.rememberLauncherForActivityResult(
          androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
        ) { granted ->
          notifPermGranted.value = granted
        }
      com.example.ui.components.FlobizSectionCard(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && !notifPermGranted.value) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "Notifications blocked",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                "Allow notifications to receive payment and staff alerts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = { notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) },
            ) {
              Text("Allow")
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        com.example.ui.components.ActionTileRow(
          icon = Icons.Filled.Notifications,
          title = strings.overdueAlertsTitle,
          subtitle = strings.overdueAlertsSubtitle,
          checked = overdueAlertsEnabled,
          onCheckedChange = { enabled ->
            if (enabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && !notifPermGranted.value) {
              notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            onToggleOverdueAlerts(enabled)
          },
          showDivider = true,
        )
        com.example.ui.components.ActionTileRow(
          icon = Icons.Filled.Notifications,
          title = strings.dailySummaryTitle,
          subtitle = strings.dailySummarySubtitle,
          checked = dailySummaryEnabled,
          onCheckedChange = { enabled ->
            if (enabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && !notifPermGranted.value) {
              notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            onToggleDailySummary(enabled)
          },
          showDivider = true,
        )
        com.example.ui.components.ActionTileRow(
          icon = Icons.Filled.Groups,
          title = strings.staffReminderTitle,
          subtitle = strings.staffReminderSubtitle,
          checked = staffReminderEnabled,
          onCheckedChange = { enabled ->
            if (enabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && !notifPermGranted.value) {
              notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            onToggleStaffReminder(enabled)
          },
        )
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(strings.cloudSync, style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Signed in as ${userEmail ?: "Google Account"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text =
              if (lastSyncMs > 0L) "Last synced: ${dateFmt.format(Date(lastSyncMs))} • Pending: $pendingSyncCount"
              else "Pending offline changes: $pendingSyncCount",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "Multi-device sync resolves conflicts automatically via Last-Write-Wins timestamps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          val compactBtnPad = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
              onClick = onSyncNow,
              enabled = syncState !is SyncUiState.Syncing,
              shape = RoundedCornerShape(12.dp),
              contentPadding = compactBtnPad,
              modifier = Modifier.weight(1f).testTag("manual_sync_btn"),
            ) {
              Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.padding(horizontal = 3.dp))
              Text(
                if (syncState is SyncUiState.Syncing) strings.syncingLabel else strings.syncNowLabel,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
            OutlinedButton(
              onClick = {
                val json = onBuildBackupJson()
                val intent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "${activeBusiness.legalName} Backup")
                    putExtra(Intent.EXTRA_TEXT, json)
                  }
                context.startActivity(Intent.createChooser(intent, "Export Backup JSON"))
              },
              shape = RoundedCornerShape(12.dp),
              contentPadding = compactBtnPad,
              modifier = Modifier.weight(1f).testTag("export_backup_btn"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.padding(horizontal = 3.dp))
              Text(strings.backupLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = { restorePicker.launch("*/*") },
              shape = RoundedCornerShape(12.dp),
              contentPadding = compactBtnPad,
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.padding(horizontal = 3.dp))
              Text(strings.restoreJsonLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
              onClick = {
                val csv = onBuildItemsCsv()
                val intent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_SUBJECT, "${activeBusiness.legalName} Items CSV")
                    putExtra(Intent.EXTRA_TEXT, csv)
                  }
                context.startActivity(Intent.createChooser(intent, "Export Items CSV"))
              },
              shape = RoundedCornerShape(12.dp),
              contentPadding = compactBtnPad,
              modifier = Modifier.weight(1f),
            ) {
              Text("Items CSV", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
          OutlinedButton(
            onClick = {
              val csv = onBuildPartiesCsv()
              val intent =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/csv"
                  putExtra(Intent.EXTRA_SUBJECT, "${activeBusiness.legalName} Parties CSV")
                  putExtra(Intent.EXTRA_TEXT, csv)
                }
              context.startActivity(Intent.createChooser(intent, "Export Parties CSV"))
            },
            shape = RoundedCornerShape(12.dp),
            contentPadding = compactBtnPad,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Export Parties CSV", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }

    // Invoice Branding, Logo, Signature & Themes
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(strings.invoiceBrandingTitle, style = MaterialTheme.typography.titleMedium)
          val invExtCfg = remember(activeBusiness.invoiceSettingsJson) {
            BusinessConfigCodec.parseInvoiceConfig(activeBusiness.invoiceSettingsJson)
          }
          val useTypedSig =
            (invExtCfg.signatureMode.equals("TYPED", ignoreCase = true) && invExtCfg.typedSignatureText.isNotBlank()) ||
              (activeBusiness.signaturePath.isBlank() && invExtCfg.typedSignatureText.isNotBlank())
          val sigStatusText =
            when {
              useTypedSig -> "Typed (${TypedSignatureStyle.fromId(invExtCfg.typedSignatureStyle).label})"
              activeBusiness.signaturePath.isNotBlank() -> "Saved"
              else -> "None"
            }
          Text(
            "Theme: ${InvoiceTheme.fromId(activeBusiness.selectedThemeId).displayName} • Logo: ${if (activeBusiness.logoPath.isNotBlank()) "Added" else "None"} • Sign: $sigStatusText",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          brandingError?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
          }
          val curLogoBmp = remember(activeBusiness.logoPath) {
            if (activeBusiness.logoPath.isNotBlank() && File(activeBusiness.logoPath).exists()) BitmapFactory.decodeFile(activeBusiness.logoPath) else null
          }
          val curSigBmp = remember(activeBusiness.signaturePath) {
            if (activeBusiness.signaturePath.isNotBlank() && File(activeBusiness.signaturePath).exists()) BitmapFactory.decodeFile(activeBusiness.signaturePath) else null
          }
          if (curLogoBmp != null || useTypedSig || curSigBmp != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              if (curLogoBmp != null) {
                Surface(color = Color.White, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.weight(1f).height(58.dp)) {
                  Image(bitmap = curLogoBmp.asImageBitmap(), contentDescription = "Business logo", contentScale = ContentScale.Fit, modifier = Modifier.padding(4.dp))
                }
              }
              if (useTypedSig) {
                TypedSignaturePreviewBox(
                  text = invExtCfg.typedSignatureText,
                  styleId = invExtCfg.typedSignatureStyle,
                  colorHex = invExtCfg.typedSignatureColorHex,
                  modifier = Modifier.weight(1f).height(58.dp).testTag("settings_typed_sig_preview"),
                )
              } else if (curSigBmp != null) {
                Surface(color = Color.White, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.weight(1f).height(58.dp)) {
                  Image(bitmap = curSigBmp.asImageBitmap(), contentDescription = "Saved signature", contentScale = ContentScale.Fit, modifier = Modifier.padding(4.dp))
                }
              }
            }
          }
          val bPad = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { logoPicker.launch("image/*") }, contentPadding = bPad, modifier = Modifier.weight(1f)) {
              Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.padding(horizontal = 3.dp))
              Text(if (curLogoBmp != null) "Replace Logo" else "Upload Logo", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
              onClick = { sigImagePicker.launch("image/*") },
              contentPadding = bPad,
              modifier = Modifier.weight(1f).testTag("settings_upload_signature_btn"),
            ) {
              Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.padding(horizontal = 3.dp))
              Text(if (curSigBmp != null) "Replace Sign" else "Upload Sign", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { showSignaturePad = true }, contentPadding = bPad, modifier = Modifier.weight(1f)) {
              Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.padding(horizontal = 3.dp))
              Text("Draw Sign", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            if (onSaveTypedSignature != null) {
              OutlinedButton(
                onClick = { showTypedSigSheet = true },
                contentPadding = bPad,
                modifier = Modifier.weight(1f).testTag("settings_type_signature_btn"),
              ) {
                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text(if (useTypedSig) "Edit Typed" else "Type Sign", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }
            }
          }
          OutlinedButton(onClick = { showThemePicker = true }, contentPadding = bPad, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.padding(horizontal = 3.dp))
            Text("Theme Preview", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = onOpenInvoiceSettings,
            contentPadding = bPad,
            modifier = Modifier.fillMaxWidth().testTag("settings_header_footer_btn"),
          ) {
            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            Text("Header, Footer & Print Settings", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }

    // Business Preferences, GST Registration, Godowns, Loyalty & FY Close
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(strings.businessModulesTitle, style = MaterialTheme.typography.titleMedium)
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf("REGULAR" to "Regular GST", "COMPOSITION" to "Composition", "UNREGISTERED" to "Unregistered")
              .forEach { (code, label) ->
                FilterChip(
                  selected = activeBusiness.gstRegType == code,
                  onClick = { onUpdateBranding(null, null, null, null, null, null, null, code) },
                  label = { Text(label, maxLines = 1, softWrap = false) },
                )
              }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.multiGodownTitle, style = MaterialTheme.typography.bodyMedium)
              Text(strings.multiGodownSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = activeBusiness.isGodownEnabled,
              onCheckedChange = { onUpdateBranding(null, null, null, null, null, null, it, null) },
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.loyaltyProgram, style = MaterialTheme.typography.bodyMedium)
              Text("Earn ${activeBusiness.loyaltyPointsPer100Rs} pt per ₹100 billed (1 pt = ₹1)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = activeBusiness.loyaltyEnabled,
              onCheckedChange = { onUpdateBranding(null, null, null, null, it, null, null, null) },
            )
          }
          if (activeBusiness.loyaltyEnabled) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Points per ₹100", style = MaterialTheme.typography.labelLarge)
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                  onClick = {
                    val next = (activeBusiness.loyaltyPointsPer100Rs - 1).coerceAtLeast(1)
                    onUpdateBranding(null, null, null, null, null, next, null, null)
                  },
                  modifier = Modifier.testTag("loyalty_rate_dec"),
                ) {
                  Icon(Icons.Filled.Remove, contentDescription = "Decrease loyalty rate")
                }
                Text("${activeBusiness.loyaltyPointsPer100Rs} pt", style = MaterialTheme.typography.titleMedium)
                IconButton(
                  onClick = {
                    val next = (activeBusiness.loyaltyPointsPer100Rs + 1).coerceAtMost(50)
                    onUpdateBranding(null, null, null, null, null, next, null, null)
                  },
                  modifier = Modifier.testTag("loyalty_rate_inc"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = "Increase loyalty rate")
                }
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.allowNegativeStockLabel, style = MaterialTheme.typography.bodyMedium)
              Text("Allow selling items even when stock hits 0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = activeBusiness.allowNegativeStock,
              onCheckedChange = onSetAllowNegativeStock,
              modifier = Modifier.testTag("negative_stock_switch"),
            )
          }
          OutlinedButton(onClick = { showCloseFyDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.EventRepeat, contentDescription = null)
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            Text(strings.closeFyLabel)
          }
          if (onSaveCategory != null) {
            OutlinedButton(
              onClick = { showCategoryManager = true },
              modifier = Modifier.fillMaxWidth().testTag("open_category_manager_btn"),
            ) {
              Icon(Icons.Filled.Category, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text("${strings.manageCategoriesLabel} (${categories.size})")
            }
          }
        }
      }
    }

    // Thermal Printer & POS Hardware
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Print, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(strings.printerSettings, style = MaterialTheme.typography.titleMedium)
          }
          Text("Thermal Paper Roll Width", style = MaterialTheme.typography.labelLarge)
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf(58 to "58mm Roll", 80 to "80mm Roll").forEachIndexed { idx, (mm, label) ->
              SegmentedButton(
                selected = thermalWidthMm == mm,
                onClick = { onSetThermalWidth(mm) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                modifier = Modifier.testTag("thermal_width_$mm"),
              ) { Text(label) }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.savedPrinterLabel, style = MaterialTheme.typography.bodyMedium)
              Text(
                printerMac.ifBlank { "None selected (choose at print time)" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              if (printerMac.isNotBlank()) {
                TextButton(onClick = { onSetPrinterMac("") }) { Text("Clear") }
              }
              OutlinedButton(
                onClick = {
                  if (Build.VERSION.SDK_INT >= 31 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                      PackageManager.PERMISSION_GRANTED
                  ) {
                    btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                  } else {
                    pairedDevices = EscPosThermalPrinter.getPairedDevices(context)
                    showPrinterPicker = true
                  }
                },
                modifier = Modifier.testTag("pick_saved_printer_btn"),
              ) { Text("Select") }
            }
          }
        }
      }
    }

    // Security & Language
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.biometricLockTitle, style = MaterialTheme.typography.titleSmall)
              Text(
                if (BiometricLockHelper.isBiometricAvailable(context)) "Require fingerprint / device PIN on launch"
                else "No device lock enrolled on this phone",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = biometricEnabled,
              enabled = BiometricLockHelper.isBiometricAvailable(context) || biometricEnabled,
              onCheckedChange = onSetBiometric,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.appPinLockLabel, style = MaterialTheme.typography.titleSmall)
              Text(
                if (pinLockEnabled && hasPinConfigured) "Active • 4-6 digit PIN required on launch"
                else "Protect access with a dedicated Karobar PIN",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(onClick = {
              pinDraft = ""
              pinConfirm = ""
              pinError = null
              showPinDialog = true
            }) { Text(if (pinLockEnabled && hasPinConfigured) "Manage" else "Set PIN") }
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(strings.appLanguageLabel, style = MaterialTheme.typography.titleSmall)
          }
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("en" to "English", "hi" to "हिन्दी", "gu" to "ગુજરાતી", "hig" to "Hinglish")
              .forEachIndexed { idx, (code, label) ->
                SegmentedButton(
                  selected = appLanguage == code,
                  onClick = { onSetLanguage(code) },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = 4),
                ) {
                  Text(label, maxLines = 1)
                }
              }
          }
        }
      }
    }

    // Refer & Earn (hidden in Play build: paid plans disabled)
    if (com.example.domain.KarobarBillingConfig.PAID_PLANS_ENABLED) item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(strings.referAndEarnLabel, style = MaterialTheme.typography.titleMedium)
          }
          Text(
            "Your Referral Code: ${activeBusiness.referralCode.ifBlank { "Generating..." }}",
            style = MaterialTheme.typography.labelLarge,
          )
          OutlinedButton(
            onClick = {
              val text =
                "Try Karobar for free GST billing, offline inventory & e-Way Bills! Use my code: ${activeBusiness.referralCode}"
              context.startActivity(
                Intent.createChooser(
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                  },
                  "Share Referral Code",
                )
              )
            },
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Invite Fellow Businesses") }
          val referralLocked = activeBusiness.referredByCode.isNotBlank()
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = if (referralLocked) activeBusiness.referredByCode else referredByDraft,
              onValueChange = { if (!referralLocked) referredByDraft = it.uppercase().take(24) },
              label = { Text("Referred By Code") },
              singleLine = true,
              readOnly = referralLocked,
              enabled = !referralLocked,
              modifier = Modifier.weight(1f),
            )
            OutlinedButton(
              onClick = { onUpdateReferredByCode(referredByDraft) },
              enabled = !referralLocked,
            ) { Text(strings.applyLabel) }
          }
          if (referralLocked) {
            Text(
              "Referral code locked for this business",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(strings.appearanceLabel, style = MaterialTheme.typography.titleMedium)
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("SYSTEM" to "System", "LIGHT" to "Light", "DARK" to "Dark")
              .forEachIndexed { idx, (key, label) ->
                SegmentedButton(
                  selected = themeMode == key,
                  onClick = { onSetThemeMode(key) },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                ) {
                  Text(label)
                }
              }
          }
        }
      }
    }

    if (canResetData) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.errorContainer),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings.resetBusinessLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
            Text(
              "Permanently clears vouchers, payments, expenses & resets stock for ${activeBusiness.legalName}. Business profile stays intact.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = {
                resetConfirmText = ""
                showResetDialog = true
              },
              modifier = Modifier.fillMaxWidth().testTag("reset_business_btn"),
            ) {
              Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text("Reset All Transactions", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            if (!isJoinedStaffDevice && onDeleteBusiness != null) {
              Spacer(modifier = Modifier.height(6.dp))
              Button(
                onClick = {
                  deleteBusinessConfirmText = ""
                  showDeleteBusinessDialog = true
                },
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.error,
                  contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.fillMaxWidth().testTag("delete_business_btn"),
              ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Delete Business Permanently", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }
    }

    item {
      var showSignOutConfirm by remember { mutableStateOf(false) }
      Button(
        onClick = { showSignOutConfirm = true },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
          ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().height(50.dp).testTag("sign_out_btn"),
      ) {
        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
        Spacer(modifier = Modifier.padding(horizontal = 6.dp))
        Text(strings.signOutLabel)
      }
      if (showSignOutConfirm) {
        AlertDialog(
          onDismissRequest = { showSignOutConfirm = false },
          title = { Text("${strings.signOutLabel} — ${activeBusiness.legalName}?") },
          text = {
            Text(
              if (pendingSyncCount > 0) {
                "You still have $pendingSyncCount local ${if (pendingSyncCount == 1) "change" else "changes"} pending cloud sync. Sync Now before signing out, or sign out anyway?"
              } else {
                "Your local database stays saved on this device, and you can sign back in anytime."
              }
            )
          },
          confirmButton = {
            Button(
              onClick = {
                showSignOutConfirm = false
                onSignOut()
              },
              modifier = Modifier.testTag("confirm_sign_out_btn"),
            ) { Text(strings.signOutLabel) }
          },
          dismissButton = {
            TextButton(onClick = { showSignOutConfirm = false }) { Text(strings.cancelLabel) }
          },
        )
      }
    }

    if (onDeleteAccount != null) {
      item {
        var showDeleteAccountDialog by remember { mutableStateOf(false) }
        var deleteAccountConfirmText by remember { mutableStateOf("") }
        var deleteAccountError by remember { mutableStateOf<String?>(null) }
        OutlinedButton(
          onClick = {
            deleteAccountConfirmText = ""
            deleteAccountError = null
            showDeleteAccountDialog = true
          },
          enabled = !accountDeletionInProgress,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().height(50.dp).testTag("delete_account_btn"),
        ) {
          Icon(Icons.Filled.DeleteForever, contentDescription = null)
          Spacer(modifier = Modifier.padding(horizontal = 6.dp))
          Text(if (accountDeletionInProgress) "Deleting account…" else "Delete account")
        }
        if (showDeleteAccountDialog) {
          AlertDialog(
            onDismissRequest = { if (!accountDeletionInProgress) showDeleteAccountDialog = false },
            title = { Text("Delete account permanently?") },
            text = {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                  "This permanently deletes your Karobar account, your businesses and cloud data, " +
                    "and local data on this phone. This cannot be undone. " +
                    "You will be asked to verify your identity with Google first.",
                )
                OutlinedTextField(
                  value = deleteAccountConfirmText,
                  onValueChange = { deleteAccountConfirmText = it },
                  label = { Text("Type DELETE to confirm") },
                  singleLine = true,
                  enabled = !accountDeletionInProgress,
                  modifier = Modifier.fillMaxWidth().testTag("delete_account_confirm_input"),
                )
                if (deleteAccountError != null) {
                  Text(deleteAccountError!!, color = MaterialTheme.colorScheme.error)
                }
                if (accountDeletionInProgress) {
                  Text("Deleting your account… please keep the app open.")
                }
              }
            },
            confirmButton = {
              Button(
                onClick = {
                  deleteAccountError = null
                  onDeleteAccount { result ->
                    result.onSuccess { showDeleteAccountDialog = false }
                      .onFailure { err ->
                        deleteAccountError = err.message
                          ?: "Account deletion could not be completed. Please try again."
                      }
                  }
                },
                enabled = deleteAccountConfirmText.trim() == "DELETE" && !accountDeletionInProgress,
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.error,
                  contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.testTag("confirm_delete_account_btn"),
              ) { Text("Delete account") }
            },
            dismissButton = {
              TextButton(
                onClick = { showDeleteAccountDialog = false },
                enabled = !accountDeletionInProgress,
              ) { Text(strings.cancelLabel) }
            },
          )
        }
      }
    }
  }

  if (showSignaturePad) {
    val sigFile = remember(activeBusiness.id) { File(context.filesDir, "branding/sig_${activeBusiness.id}.png") }
    SignaturePadSheet(
      outputFile = sigFile,
      onDismiss = { showSignaturePad = false },
      onSaved = { path ->
        onUpdateBranding(null, path, null, null, null, null, null, null)
        showSignaturePad = false
      },
    )
  }

  if (showTypedSigSheet && onSaveTypedSignature != null) {
    val curExt = remember(activeBusiness.invoiceSettingsJson) {
      BusinessConfigCodec.parseInvoiceConfig(activeBusiness.invoiceSettingsJson)
    }
    TypedSignatureGeneratorSheet(
      initialText = curExt.typedSignatureText,
      initialStyleId = curExt.typedSignatureStyle.ifBlank { TypedSignatureStyle.CLASSIC_SCRIPT.id },
      initialColorHex = curExt.typedSignatureColorHex.ifBlank { "#0F172A" },
      onDismiss = { showTypedSigSheet = false },
      onSave = { text, styleId, colorHex ->
        onSaveTypedSignature(text, styleId, colorHex)
        showTypedSigSheet = false
      },
      onClear = onClearTypedSignature,
    )
  }

  if (showThemePicker) {
    InvoiceThemePickerSheet(
      currentThemeId = activeBusiness.selectedThemeId,
      currentColorHex = activeBusiness.themeColorHex,
      business = activeBusiness,
      onDismiss = { showThemePicker = false },
      onSelect = { tid, color ->
        onUpdateBranding(null, null, tid, color, null, null, null, null)
        showThemePicker = false
      },
    )
  }

  if (showCloseFyDialog) {
    AlertDialog(
      onDismissRequest = { showCloseFyDialog = false },
      title = { Text("Close Financial Year") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("All old vouchers stay intact. Next invoice numbers reset to 1 for the new year.")
          OutlinedTextField(
            value = fyNewPrefix,
            onValueChange = { fyNewPrefix = it },
            label = { Text("New Invoice Prefix") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(onClick = {
          onCloseFiscalYear(fyNewPrefix)
          showCloseFyDialog = false
        }) { Text("Reset & Close FY") }
      },
      dismissButton = {
        TextButton(onClick = { showCloseFyDialog = false }) { Text(strings.cancelLabel) }
      },
    )
  }

  if (showPrinterPicker) {
    AlertDialog(
      onDismissRequest = { showPrinterPicker = false },
      title = { Text("Select Default Thermal Printer") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (pairedDevices.isEmpty()) {
            Text("No paired Bluetooth printers found. Pair your printer in Android Bluetooth settings first.")
          } else {
            pairedDevices.forEach { dev ->
              @Suppress("MissingPermission")
              val label = "${dev.name ?: "Printer"} (${dev.address})"
              Surface(
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().clickable {
                  onSetPrinterMac(dev.address)
                  showPrinterPicker = false
                },
              ) {
                Text(label, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showPrinterPicker = false }) { Text("Close") }
      },
    )
  }

  if (showPinDialog) {
    AlertDialog(
      onDismissRequest = { showPinDialog = false },
      title = { Text(strings.appPinLockLabel) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = pinDraft,
            onValueChange = { if (it.length <= 6) { pinDraft = it; pinError = null } },
            label = { Text("Enter 4-6 digit PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = pinConfirm,
            onValueChange = { if (it.length <= 6) { pinConfirm = it; pinError = null } },
            label = { Text("Confirm PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = pinError != null,
            supportingText = pinError?.let { msg -> { Text(msg) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (pinLockEnabled && hasPinConfigured) {
            TextButton(
              onClick = {
                onDisableBusinessPin()
                showPinDialog = false
              }
            ) { Text("Disable App PIN Lock", color = MaterialTheme.colorScheme.error) }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (pinDraft.length < 4) {
              pinError = "PIN must be at least 4 digits"
            } else if (pinDraft != pinConfirm) {
              pinError = "PINs do not match"
            } else {
              onSetBusinessPin(pinDraft)
              showPinDialog = false
            }
          }
        ) { Text("Save PIN") }
      },
      dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(strings.cancelLabel) } },
    )
  }

  if (showResetDialog) {
    AlertDialog(
      onDismissRequest = { showResetDialog = false },
      title = { Text("Reset Business Data?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("This permanently clears all bills, payments, expenses, stock movements & resets stock to 0. Type RESET to confirm.")
          OutlinedTextField(
            value = resetConfirmText,
            onValueChange = { resetConfirmText = it.uppercase() },
            label = { Text("Type RESET") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onResetBusinessData()
            showResetDialog = false
          },
          enabled = resetConfirmText.trim() == "RESET",
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) { Text("Reset Data") }
      },
      dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(strings.cancelLabel) } },
    )
  }

  if (showDeleteBusinessDialog && onDeleteBusiness != null) {
    val targetName = activeBusiness.legalName.trim()
    val confirmed = deleteBusinessConfirmText.trim().equals(targetName, ignoreCase = true) ||
      deleteBusinessConfirmText.trim().equals("DELETE", ignoreCase = true)
    AlertDialog(
      onDismissRequest = { showDeleteBusinessDialog = false },
      title = { Text("Delete \"${activeBusiness.legalName}\"?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "This PERMANENTLY deletes this business and ALL linked invoices, quotations, parties, items, stock history, payments, expenses, bank accounts, and staff records from this device and Firestore cloud. This cannot be undone.",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = deleteBusinessConfirmText,
            onValueChange = { deleteBusinessConfirmText = it },
            label = { Text("Type \"$targetName\" or DELETE") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("delete_business_confirm_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteBusiness(activeBusiness.id)
            showDeleteBusinessDialog = false
          },
          enabled = confirmed,
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_delete_business_btn"),
        ) { Text("Delete Forever") }
      },
      dismissButton = { TextButton(onClick = { showDeleteBusinessDialog = false }) { Text(strings.cancelLabel) } },
    )
  }

  if (showTemplateSettings) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var creditDaysStr by remember(currentCustomCfg) { mutableStateOf(currentCustomCfg.defaultCreditDays.toString()) }
    var lowStockStr by remember(currentCustomCfg) { mutableStateOf((currentCustomCfg.defaultLowStockQty / 1000L).toString()) }
    var partyLabelsStr by remember(currentCustomCfg) { mutableStateOf(currentCustomCfg.partyFieldNames.joinToString(", ")) }
    var itemLabelsStr by remember(currentCustomCfg) { mutableStateOf(currentCustomCfg.itemFieldNames.joinToString(", ")) }
    var showPurchPrice by remember(currentCustomCfg) { mutableStateOf(currentCustomCfg.showPurchasePriceInItems) }
    var showGstChip by remember(currentCustomCfg) { mutableStateOf(currentCustomCfg.showGstInItems) }

    ModalBottomSheet(onDismissRequest = { showTemplateSettings = false }, sheetState = sheetState) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("Party & Item Template Settings", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
          value = creditDaysStr,
          onValueChange = { s -> creditDaysStr = s.filter { it.isDigit() }.take(3) },
          label = { Text("Default Party Credit Days") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("template_credit_days_input"),
        )
        OutlinedTextField(
          value = lowStockStr,
          onValueChange = { s -> lowStockStr = s.filter { it.isDigit() }.take(5) },
          label = { Text("Default Low-Stock Alert Qty") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("template_low_stock_input"),
        )
        OutlinedTextField(
          value = partyLabelsStr,
          onValueChange = { partyLabelsStr = it },
          label = { Text("Party Custom Field Presets (comma separated)") },
          placeholder = { Text("e.g. DL No, Transport Route, Zone") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = itemLabelsStr,
          onValueChange = { itemLabelsStr = it },
          label = { Text("Item Extra Attribute Labels (comma separated)") },
          placeholder = { Text("e.g. Brand, Color, Warranty") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            "Show Purchase Price on Item Cards",
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Switch(checked = showPurchPrice, onCheckedChange = { showPurchPrice = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            "Show GST Badge on Item Cards",
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Switch(checked = showGstChip, onCheckedChange = { showGstChip = it })
        }
        Button(
          onClick = {
            val updated = BusinessCustomConfig(
              partyFieldNames = partyLabelsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() },
              itemFieldNames = itemLabelsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() },
              defaultCreditDays = creditDaysStr.toIntOrNull()?.coerceIn(0, 365) ?: 15,
              showPurchasePriceInItems = showPurchPrice,
              showGstInItems = showGstChip,
              defaultLowStockQty = (lowStockStr.toLongOrNull()?.coerceIn(0L, 10000L) ?: 5L) * 1000L,
              businessType = currentCustomCfg.businessType,
            )
            onSaveCustomFieldsConfig(BusinessConfigCodec.encodeCustomConfig(updated))
            showTemplateSettings = false
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("save_template_settings_btn"),
        ) { Text(strings.saveLabel) }
      }
    }
  }

  if (showHelpDialog) {
    AlertDialog(
      onDismissRequest = { showHelpDialog = false },
      title = { Text(strings.helpAndFaqLabel) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Monthly GST Compliance Checklist", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
          Text(
            "1. GSTR-1 (by 11th): Verify party GSTINs & HSN/SAC codes in Reports -> HSN & 3B, then export GSTR-1 JSON or CA Zip.\n" +
              "2. GSTR-2B Match (by 14th): Paste or import your portal GSTR-2B CSV in Reports -> ${strings.gstr2bMatchLabel} to verify supplier ITC invoices offline.\n" +
              "3. GSTR-3B (by 20th): Review Output Tax minus Purchase/Expense ITC in Reports -> HSN & 3B.",
            style = MaterialTheme.typography.bodySmall,
          )
          HorizontalDivider()
          Text("Thermal Printers & Offline Backups", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
          Text(
            "- Pair any 58mm/80mm ESC/POS Bluetooth printer in Android Settings, then pick it under Thermal Printer settings.\n" +
              "- Use Preview Text in Invoice Detail to check thermal formatting even without hardware.\n" +
              "- Export a JSON Backup ZIP regularly — zero paid cloud lock-in, works 100% offline.",
            style = MaterialTheme.typography.bodySmall,
          )
        }
      },
      confirmButton = { TextButton(onClick = { showHelpDialog = false }) { Text("Got It") } },
      dismissButton = {
        TextButton(
          onClick = {
            showHelpDialog = false
            onOpenContactSupport()
          },
          modifier = Modifier.testTag("help_dialog_contact_support_btn"),
        ) {
          Text(strings.support.helpDialogSupportAction)
        }
      },
    )
  }

  if (showCategoryManager) {
    var catType by remember { mutableStateOf("ITEM") }
    var newCatName by remember { mutableStateOf("") }
    var renamingCat by remember { mutableStateOf<CategoryEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    val filteredCats = remember(categories, catType) { categories.filter { !it.deleted && it.categoryType == catType } }
    AlertDialog(
      onDismissRequest = { showCategoryManager = false },
      title = { Text(strings.manageCategoriesLabel) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ITEM", "PARTY", "EXPENSE").forEach { t ->
              FilterChip(
                selected = catType == t,
                onClick = { catType = t },
                label = { Text(t) },
                modifier = Modifier.testTag("cat_mgr_type_$t"),
              )
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = newCatName,
              onValueChange = { newCatName = it },
              label = { Text("New $catType category") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("cat_mgr_new_input"),
            )
            Button(
              onClick = {
                if (newCatName.isNotBlank()) {
                  onSaveCategory?.invoke(newCatName.trim(), catType)
                  newCatName = ""
                }
              },
              modifier = Modifier.testTag("cat_mgr_add_btn"),
            ) { Text("Add") }
          }
          if (filteredCats.isEmpty()) {
            Text("No $catType categories yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            filteredCats.forEach { c ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(c.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                  Row {
                    if (onRenameCategory != null) {
                      IconButton(
                        onClick = {
                          renamingCat = c
                          renameText = c.name
                        },
                        modifier = Modifier.testTag("cat_rename_${c.name}"),
                      ) { Icon(Icons.Filled.Edit, contentDescription = "Rename ${c.name}") }
                    }
                    if (onDeleteCategory != null) {
                      IconButton(
                        onClick = { onDeleteCategory(c) },
                        modifier = Modifier.testTag("cat_delete_${c.name}"),
                      ) { Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${c.name}", tint = MaterialTheme.colorScheme.error) }
                    }
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showCategoryManager = false }) { Text(strings.closeLabel) } },
    )
    renamingCat?.let { target ->
      AlertDialog(
        onDismissRequest = { renamingCat = null },
        title = { Text("Rename Category") },
        text = {
          OutlinedTextField(
            value = renameText,
            onValueChange = { renameText = it },
            label = { Text("Category Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("cat_rename_input"),
          )
        },
        confirmButton = {
          Button(
            onClick = {
              if (renameText.isNotBlank()) {
                onRenameCategory?.invoke(target, renameText.trim())
                renamingCat = null
              }
            },
            modifier = Modifier.testTag("cat_rename_confirm_btn"),
          ) { Text("Rename") }
        },
        dismissButton = { TextButton(onClick = { renamingCat = null }) { Text(strings.cancelLabel) } },
      )
    }
  }

  if (showJoinDialog && onJoinByCode != null) {
    AlertDialog(
      onDismissRequest = { showJoinDialog = false },
      title = { Text(strings.joinBusinessLabel) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Enter the invite code shared by your Business Owner (e.g. LK-XXXXXX).", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(
            value = joinCodeInput,
            onValueChange = { joinCodeInput = it.uppercase().take(16) },
            label = { Text(strings.enterInviteCodeLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_join_code_input"),
          )
        }
      },
      confirmButton = {
        Button(
          enabled = joinCodeInput.isNotBlank(),
          onClick = {
            showJoinDialog = false
            onJoinByCode(joinCodeInput.trim())
          },
          modifier = Modifier.testTag("settings_confirm_join_btn"),
        ) { Text(strings.joinBusinessLabel) }
      },
      dismissButton = { TextButton(onClick = { showJoinDialog = false }) { Text(strings.cancelLabel) } },
    )
  }
}
