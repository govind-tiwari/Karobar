package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.remote.FreePublicApis
import com.example.data.remote.GstinLookupResult
import com.example.domain.BusinessConfigCodec
import com.example.domain.IndianStates
import com.example.domain.OfflineProductLibrary
import com.example.domain.StarterProductTemplate
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.CropPreset
import com.example.ui.components.ImageCropperDialog
import com.example.ui.components.IndianStatePicker
import com.example.ui.components.TypedSignatureGeneratorSheet
import com.example.ui.components.TypedSignaturePreviewBox
import com.example.ui.components.TypedSignatureStyle
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.graphics.BitmapFactory
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun BusinessSetupScreen(
  existingBusiness: BusinessEntity?,
  canNavigateBack: Boolean,
  onNavigateBack: () -> Unit,
  onSave: (
    legalName: String,
    tradeName: String,
    phone: String,
    email: String,
    gstin: String,
    gstRegistered: Boolean,
    stateCode: String,
    address: String,
    invoicePrefix: String,
    nextInvoiceNumber: Long,
    upiId: String,
    terms: String,
  ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
  onSaveWithReferral: ((
    legalName: String,
    tradeName: String,
    phone: String,
    email: String,
    gstin: String,
    gstRegistered: Boolean,
    stateCode: String,
    address: String,
    invoicePrefix: String,
    nextInvoiceNumber: Long,
    upiId: String,
    terms: String,
    referredByCode: String,
  ) -> Unit)? = null,
  onImportStarterCatalog: ((List<StarterProductTemplate>) -> Unit)? = null,
  strings: AppStrings = AppLocalization.forLang("en"),
  onSaveFullSetup: ((
    legalName: String,
    tradeName: String,
    phone: String,
    email: String,
    gstin: String,
    gstRegistered: Boolean,
    stateCode: String,
    address: String,
    invoicePrefix: String,
    nextInvoiceNumber: Long,
    upiId: String,
    terms: String,
    referredByCode: String,
    businessType: String,
    logoPath: String,
    signaturePath: String,
  ) -> Unit)? = null,
  onJoinByCode: ((code: String, onJoined: () -> Unit) -> Unit)? = null,
  onLookupGstin: ((String, (Result<GstinLookupResult>) -> Unit) -> Unit)? = null,
  onSaveTypedSignatureSetup: ((text: String, styleId: String, colorHex: String) -> Unit)? = null,
  snackbarHost: @Composable () -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val fontScale = LocalDensity.current.fontScale
  var currentStep by rememberSaveable { mutableIntStateOf(0) }
  var legalName by remember(existingBusiness) { mutableStateOf(existingBusiness?.legalName ?: "") }
  var tradeName by remember(existingBusiness) { mutableStateOf(existingBusiness?.tradeName ?: "") }
  var phone by remember(existingBusiness) { mutableStateOf(existingBusiness?.phone ?: "") }
  var email by remember(existingBusiness) { mutableStateOf(existingBusiness?.email ?: "") }
  var gstRegistered by remember(existingBusiness) {
    mutableStateOf(existingBusiness?.gstRegistered ?: true)
  }
  var gstin by remember(existingBusiness) { mutableStateOf(existingBusiness?.gstin ?: "") }
  var stateCode by remember(existingBusiness) {
    mutableStateOf(existingBusiness?.stateCode ?: "27")
  }
  var address by remember(existingBusiness) { mutableStateOf(existingBusiness?.address ?: "") }
  var invoicePrefix by remember(existingBusiness) {
    mutableStateOf(existingBusiness?.invoicePrefix ?: "INV-")
  }
  var nextNumberText by remember(existingBusiness) {
    mutableStateOf((existingBusiness?.nextInvoiceNumber ?: 1L).toString())
  }
  var upiId by remember(existingBusiness) { mutableStateOf(existingBusiness?.upiId ?: "") }
  var terms by remember(existingBusiness) {
    mutableStateOf(
      existingBusiness?.termsAndConditions
        ?: "Goods once sold will not be taken back. Subject to local jurisdiction."
    )
  }
  var referredByCode by remember(existingBusiness) {
    mutableStateOf(existingBusiness?.referredByCode ?: "")
  }
  var selectedIndustry by remember { mutableStateOf("") }
  var seedStarterCatalog by remember { mutableStateOf(true) }
  var businessType by remember(existingBusiness) {
    mutableStateOf(BusinessConfigCodec.parseCustomConfig(existingBusiness?.customFieldsConfigJson.orEmpty()).businessType)
  }
  var logoPath by remember(existingBusiness) { mutableStateOf(existingBusiness?.logoPath.orEmpty()) }
  var signaturePath by remember(existingBusiness) { mutableStateOf(existingBusiness?.signaturePath.orEmpty()) }
  val initInvExt = remember(existingBusiness) {
    BusinessConfigCodec.parseInvoiceConfig(existingBusiness?.invoiceSettingsJson.orEmpty())
  }
  var signatureMode by remember(existingBusiness) { mutableStateOf(initInvExt.signatureMode) }
  var typedSigText by remember(existingBusiness) { mutableStateOf(initInvExt.typedSignatureText) }
  var typedSigStyle by remember(existingBusiness) { mutableStateOf(initInvExt.typedSignatureStyle.ifBlank { TypedSignatureStyle.CLASSIC_SCRIPT.id }) }
  var typedSigColorHex by remember(existingBusiness) { mutableStateOf(initInvExt.typedSignatureColorHex.ifBlank { "#0F172A" }) }
  var showSignaturePad by remember { mutableStateOf(false) }
  var showTypedSigSheet by remember { mutableStateOf(false) }
  var isLookingUpGstin by remember { mutableStateOf(false) }
  var gstinLookupStatus by remember { mutableStateOf<String?>(null) }
  var gstinLookupFailed by remember { mutableStateOf(false) }
  var pendingLogoCropUri by remember { mutableStateOf<Uri?>(null) }
  var pendingSigCropUri by remember { mutableStateOf<Uri?>(null) }
  var mediaErrorMessage by remember { mutableStateOf<String?>(null) }
  var showValidationError by remember { mutableStateOf(false) }
  var showJoinDialog by remember { mutableStateOf(false) }
  var joinCodeInput by remember { mutableStateOf("") }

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
      filePrefix = "logo_${existingBusiness?.id ?: "new"}",
      defaultPreset = CropPreset.LOGO,
      outputMaxWidthPx = 600,
      onReplaceImage = { pendingLogoCropUri = null; logoPicker.launch("image/*") },
      onDismiss = { pendingLogoCropUri = null },
      onCroppedSaved = { path -> logoPath = path; mediaErrorMessage = null; pendingLogoCropUri = null },
      onError = { err -> mediaErrorMessage = err },
    )
  }

  pendingSigCropUri?.let { uri ->
    ImageCropperDialog(
      title = "Crop Signature",
      sourceUri = uri,
      filePrefix = "sig_${existingBusiness?.id ?: "new"}",
      defaultPreset = CropPreset.SIGNATURE,
      outputMaxWidthPx = 800,
      onReplaceImage = { pendingSigCropUri = null; sigImagePicker.launch("image/*") },
      onDismiss = { pendingSigCropUri = null },
      onCroppedSaved = { path -> signaturePath = path; signatureMode = "IMAGE"; mediaErrorMessage = null; pendingSigCropUri = null },
      onError = { err -> mediaErrorMessage = err },
    )
  }

  val gstinInvalid = gstRegistered && gstin.isNotBlank() && !IndianStates.isValidGstin(gstin)
  val emailInvalid = email.isNotBlank() && (!email.contains("@") || !email.contains("."))
  val legalNameMissing = legalName.isBlank()
  val derivedPan = remember(gstin) { IndianStates.extractPanFromGstin(gstin).orEmpty() }

  BackHandler(enabled = currentStep > 0) {
    currentStep -= 1
  }

  fun performSave() {
    if (legalNameMissing || gstinInvalid || emailInvalid) {
      showValidationError = true
      if (legalNameMissing || gstinInvalid) currentStep = 0
      else if (emailInvalid) currentStep = 1
      return
    }
    val nextNum = nextNumberText.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
    if (existingBusiness == null && seedStarterCatalog && selectedIndustry.isNotBlank()) {
      val templates = OfflineProductLibrary.forIndustry(selectedIndustry)
      if (templates.isNotEmpty()) {
        onImportStarterCatalog?.invoke(templates)
      }
    }
    if (onSaveFullSetup != null) {
      onSaveFullSetup(
        legalName,
        tradeName,
        phone,
        email,
        gstin,
        gstRegistered,
        stateCode,
        address,
        invoicePrefix,
        nextNum,
        upiId,
        terms,
        referredByCode,
        businessType,
        logoPath,
        signaturePath,
      )
    } else if (onSaveWithReferral != null) {
      onSaveWithReferral(
        legalName,
        tradeName,
        phone,
        email,
        gstin,
        gstRegistered,
        stateCode,
        address,
        invoicePrefix,
        nextNum,
        upiId,
        terms,
        referredByCode,
      )
    } else {
      onSave(
        legalName,
        tradeName,
        phone,
        email,
        gstin,
        gstRegistered,
        stateCode,
        address,
        invoicePrefix,
        nextNum,
        upiId,
        terms,
      )
    }
  }

  Scaffold(
    snackbarHost = snackbarHost,
    contentWindowInsets = WindowInsets.systemBars,
    topBar = {
      TopAppBar(
        title = {
          Text(
            if (existingBusiness == null) "Setup Your Business (${currentStep + 1}/3)"
            else "Edit Business Profile",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = {
          if (currentStep > 0) {
            IconButton(
              onClick = { currentStep -= 1 },
              modifier = Modifier.testTag("business_setup_step_back"),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous step")
            }
          } else if (canNavigateBack) {
            IconButton(
              onClick = onNavigateBack,
              modifier = Modifier.testTag("business_setup_back"),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 6.dp,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (currentStep > 0) {
            OutlinedButton(
              onClick = { currentStep -= 1 },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(if (currentStep == 2 || existingBusiness != null) 0.35f else 1f).height(52.dp),
            ) {
              Text(strings.backLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
          if (currentStep < 2) {
            Button(
              onClick = {
                keyboardController?.hide()
                if (currentStep == 0 && (legalNameMissing || gstinInvalid)) {
                  showValidationError = true
                } else if (currentStep == 1 && emailInvalid) {
                  showValidationError = true
                } else {
                  showValidationError = false
                  currentStep += 1
                }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(52.dp).testTag("business_next_step_btn"),
            ) {
              Text(strings.nextStepLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
          if (currentStep == 2 || existingBusiness != null) {
            Button(
              onClick = {
                keyboardController?.hide()
                performSave()
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(if (currentStep > 0) 0.65f else 1f).height(52.dp).testTag("save_business_button"),
            ) {
              Text(
                if (existingBusiness == null) strings.saveOpenDashboardLabel else strings.updateBusinessLabel,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        LinearProgressIndicator(
          progress = { (currentStep + 1) / 3f },
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf("1. Tax", "2. Contact", "3. Billing").forEachIndexed { idx, label ->
            FilterChip(
              selected = currentStep == idx,
              onClick = {
                if (idx == 0 || !legalNameMissing) {
                  currentStep = idx
                } else {
                  showValidationError = true
                }
              },
              label = {
                Text(
                  label,
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              modifier = Modifier.weight(1f).testTag("business_step_chip_$idx"),
            )
          }
        }

        when (currentStep) {
          0 -> {
            if (existingBusiness == null && onJoinByCode != null) {
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(strings.joinBusinessHint, style = MaterialTheme.typography.titleSmall)
                    Text(
                      "Sign in with your owner's invite code instead of creating a new business.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  }
                  Button(
                    onClick = {
                      joinCodeInput = ""
                      showJoinDialog = true
                    },
                    modifier = Modifier.testTag("setup_join_business_btn"),
                  ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                    Text(strings.joinBusinessLabel)
                  }
                }
              }
            }

            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(18.dp),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(strings.setupStep1Title, style = MaterialTheme.typography.titleMedium)

                val nameBringIntoView = remember { BringIntoViewRequester() }
                OutlinedTextField(
                  value = legalName,
                  onValueChange = {
                    legalName = it
                    if (it.isNotBlank()) showValidationError = false
                  },
                  label = { Text(strings.legalNameRequiredLabel) },
                  isError = showValidationError && legalNameMissing,
                  supportingText = {
                    if (showValidationError && legalNameMissing) {
                      Text("Business legal name is required")
                    }
                  },
                  keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                  ),
                  keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                  singleLine = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(nameBringIntoView)
                    .onFocusEvent { state ->
                      if (state.isFocused) {
                        scope.launch { nameBringIntoView.bringIntoView() }
                        keyboardController?.show()
                      }
                    }
                    .testTag("business_name_input"),
                )

                val tradeBringIntoView = remember { BringIntoViewRequester() }
                OutlinedTextField(
                  value = tradeName,
                  onValueChange = { tradeName = it },
                  label = { Text("Trade / Shop Name (Optional)") },
                  keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = if (gstRegistered) ImeAction.Next else ImeAction.Done,
                  ),
                  keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    onDone = { focusManager.clearFocus(); keyboardController?.hide() },
                  ),
                  singleLine = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(tradeBringIntoView)
                    .onFocusEvent { state ->
                      if (state.isFocused) {
                        scope.launch { tradeBringIntoView.bringIntoView() }
                        keyboardController?.show()
                      }
                    },
                )

                Text(strings.setupBusinessTypeLabel, style = MaterialTheme.typography.titleSmall)
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  listOf("Retailer", "Wholesaler", "Distributor", "Manufacturer", "Service Provider").forEach { bt ->
                    FilterChip(
                      selected = businessType == bt,
                      onClick = { businessType = bt },
                      label = { Text(bt, maxLines = 1, softWrap = false) },
                      modifier = Modifier.testTag("biz_type_$bt"),
                    )
                  }
                }

                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                      value = gstRegistered,
                      role = Role.Switch,
                      onValueChange = { gstRegistered = it },
                    )
                    .padding(vertical = 4.dp)
                    .testTag("gst_registered_switch"),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(strings.gstRegisteredLabel, style = MaterialTheme.typography.titleSmall)
                    Text(
                      "Enable tax invoices with CGST, SGST & IGST",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Switch(
                    checked = gstRegistered,
                    onCheckedChange = null,
                  )
                }

                if (gstRegistered) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    OutlinedTextField(
                      value = gstin,
                      onValueChange = { raw ->
                        val upper = raw.uppercase().take(15)
                        gstin = upper
                        gstinLookupStatus = null
                        IndianStates.fromGstin(upper)?.let { matched -> stateCode = matched.code }
                      },
                      label = { Text("15-Digit GSTIN (Optional)") },
                      placeholder = { Text("e.g. 27ABCDE1234F1Z5") },
                      singleLine = true,
                      isError = gstinInvalid,
                      supportingText = {
                        when {
                          gstinInvalid -> Text("Invalid 15-character GSTIN format")
                          gstinLookupStatus != null -> Text(
                            gstinLookupStatus!!,
                            color = if (gstinLookupFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                          )
                          derivedPan.isNotBlank() -> Text("Auto-detected PAN: $derivedPan")
                        }
                      },
                      keyboardOptions =
                        KeyboardOptions(
                          capitalization = KeyboardCapitalization.Characters,
                          imeAction = ImeAction.Done,
                        ),
                      keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); keyboardController?.hide() }),
                      modifier = Modifier
                        .weight(1f)
                        .onFocusEvent { if (it.isFocused) keyboardController?.show() }
                        .testTag("business_gstin_input"),
                    )
                    TextButton(
                      enabled = gstin.length == 15 && !gstinInvalid && !isLookingUpGstin,
                      onClick = {
                        val checkErr = IndianStates.validateGstinForLookup(gstin)
                        if (checkErr != null) {
                          gstinLookupFailed = true
                          gstinLookupStatus = checkErr
                          return@TextButton
                        }
                        isLookingUpGstin = true
                        gstinLookupFailed = false
                        gstinLookupStatus = strings.fetchingGstinLabel
                        val handler: (Result<GstinLookupResult>) -> Unit = { res ->
                          isLookingUpGstin = false
                          res.fold(
                            onSuccess = { info ->
                              gstinLookupFailed = false
                              if (info.legalName.isNotBlank()) legalName = info.legalName
                              if (info.tradeName.isNotBlank()) tradeName = info.tradeName
                              if (info.address.isNotBlank()) address = info.address
                              if (info.stateCode.isNotBlank()) stateCode = info.stateCode
                              gstinLookupStatus = "${info.status.ifBlank { "Active" }} • ${info.taxpayerType}".trim(' ', '•')
                            },
                            onFailure = { e ->
                              gstinLookupFailed = true
                              gstinLookupStatus = e.message ?: "Lookup failed. Tap Retry or fill manually."
                            },
                          )
                        }
                        if (onLookupGstin != null) {
                          onLookupGstin(gstin, handler)
                        } else {
                          scope.launch { handler(FreePublicApis.lookupGstin(gstin, forceRefresh = gstinLookupFailed)) }
                        }
                      },
                      modifier = Modifier.testTag("verify_business_gstin_btn"),
                    ) {
                      if (isLookingUpGstin) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                      } else {
                        Text(if (gstinLookupFailed) "Retry" else strings.verifyGstinLabel, maxLines = 1, softWrap = false)
                      }
                    }
                  }
                }

                IndianStatePicker(
                  selectedStateCode = stateCode,
                  onStateSelected = { stateCode = it.code },
                  label = "Business State (For CGST/SGST vs IGST)",
                )
              }
            }
          }

          1 -> {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(18.dp),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(strings.setupStep2Title, style = MaterialTheme.typography.titleMedium)

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                  val stackFields = maxWidth < 360.dp || fontScale >= 1.25f
                  if (stackFields) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                      OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(15) },
                        label = { Text("Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().onFocusEvent { if (it.isFocused) keyboardController?.show() },
                      )
                      OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        isError = showValidationError && emailInvalid,
                        supportingText = {
                          if (showValidationError && emailInvalid) Text("Enter valid email")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().onFocusEvent { if (it.isFocused) keyboardController?.show() },
                      )
                    }
                  } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                      OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(15) },
                        label = { Text("Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Right) }),
                        singleLine = true,
                        modifier = Modifier.weight(1f).onFocusEvent { if (it.isFocused) keyboardController?.show() },
                      )
                      OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        isError = showValidationError && emailInvalid,
                        supportingText = {
                          if (showValidationError && emailInvalid) Text("Enter valid email")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        singleLine = true,
                        modifier = Modifier.weight(1f).onFocusEvent { if (it.isFocused) keyboardController?.show() },
                      )
                    }
                  }
                }

                OutlinedTextField(
                  value = address,
                  onValueChange = { address = it },
                  label = { Text(strings.businessAddressLabel) },
                  keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                  keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                  minLines = 2,
                  maxLines = 3,
                  modifier = Modifier.fillMaxWidth().onFocusEvent { if (it.isFocused) keyboardController?.show() },
                )

                OutlinedTextField(
                  value = upiId,
                  onValueChange = { upiId = it },
                  label = { Text(strings.upiIdLabel) },
                  placeholder = { Text("business@upi") },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                  keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); keyboardController?.hide() }),
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().onFocusEvent { if (it.isFocused) keyboardController?.show() },
                )
              }
            }
          }

          else -> {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(18.dp),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(strings.setupStep3Title, style = MaterialTheme.typography.titleMedium)

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                  val stackSeries = maxWidth < 360.dp || fontScale >= 1.25f
                  if (stackSeries) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                      OutlinedTextField(
                        value = invoicePrefix,
                        onValueChange = { invoicePrefix = it.take(16) },
                        label = { Text(strings.invoicePrefixLabel) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().onFocusEvent { if (it.isFocused) keyboardController?.show() },
                      )
                      OutlinedTextField(
                        value = nextNumberText,
                        onValueChange = { nextNumberText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(strings.nextBillNoLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().onFocusEvent { if (it.isFocused) keyboardController?.show() },
                      )
                    }
                  } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                      OutlinedTextField(
                        value = invoicePrefix,
                        onValueChange = { invoicePrefix = it.take(16) },
                        label = { Text(strings.invoicePrefixLabel) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Right) }),
                        singleLine = true,
                        modifier = Modifier.weight(1f).onFocusEvent { if (it.isFocused) keyboardController?.show() },
                      )
                      OutlinedTextField(
                        value = nextNumberText,
                        onValueChange = { nextNumberText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(strings.nextBillNoLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        singleLine = true,
                        modifier = Modifier.weight(1f).onFocusEvent { if (it.isFocused) keyboardController?.show() },
                      )
                    }
                  }
                }

                OutlinedTextField(
                  value = referredByCode,
                  onValueChange = { referredByCode = it.uppercase().take(24) },
                  label = { Text("Referral Code (Optional)") },
                  placeholder = { Text("e.g. KB-A1B2C3") },
                  keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                  keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().onFocusEvent { if (it.isFocused) keyboardController?.show() },
                )

                OutlinedTextField(
                  value = terms,
                  onValueChange = { terms = it },
                  label = { Text(strings.termsConditionsLabel) },
                  keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                  keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); keyboardController?.hide() }),
                  minLines = 2,
                  maxLines = 3,
                  modifier = Modifier.fillMaxWidth().onFocusEvent { if (it.isFocused) keyboardController?.show() },
                )

                Text("Business Logo & Signature (Optional)", style = MaterialTheme.typography.titleSmall)
                mediaErrorMessage?.let { err ->
                  Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                val setupLogoBmp = remember(logoPath) {
                  if (logoPath.isNotBlank() && File(logoPath).exists()) BitmapFactory.decodeFile(logoPath) else null
                }
                val setupSigBmp = remember(signaturePath) {
                  if (signaturePath.isNotBlank() && File(signaturePath).exists()) BitmapFactory.decodeFile(signaturePath) else null
                }
                val showTypedSetup =
                  (signatureMode.equals("TYPED", ignoreCase = true) && typedSigText.isNotBlank()) ||
                    (setupSigBmp == null && typedSigText.isNotBlank())
                if (setupLogoBmp != null || showTypedSetup || setupSigBmp != null) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (setupLogoBmp != null) {
                      Surface(color = Color.White, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f).height(64.dp)) {
                        Image(bitmap = setupLogoBmp.asImageBitmap(), contentDescription = "Logo preview", contentScale = ContentScale.Fit, modifier = Modifier.padding(6.dp))
                      }
                    }
                    if (showTypedSetup) {
                      TypedSignaturePreviewBox(
                        text = typedSigText,
                        styleId = typedSigStyle,
                        colorHex = typedSigColorHex,
                        modifier = Modifier.weight(1f).height(64.dp).testTag("setup_typed_sig_preview"),
                      )
                    } else if (setupSigBmp != null) {
                      Surface(color = Color.White, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f).height(64.dp)) {
                        Image(bitmap = setupSigBmp.asImageBitmap(), contentDescription = "Signature preview", contentScale = ContentScale.Fit, modifier = Modifier.padding(6.dp))
                      }
                    }
                  }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = { logoPicker.launch("image/*") },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("setup_pick_logo_btn"),
                  ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    Text(if (logoPath.isNotBlank()) "Replace Logo" else "Upload Logo", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                  }
                  OutlinedButton(
                    onClick = { sigImagePicker.launch("image/*") },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("setup_upload_sig_btn"),
                  ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    Text(if (signaturePath.isNotBlank()) "Replace Sign" else "Upload Sign", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                  }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = { showSignaturePad = true },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("setup_draw_sig_btn"),
                  ) {
                    Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    Text(if (signaturePath.isNotBlank()) "Re-draw" else "Draw Sign", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                  }
                  OutlinedButton(
                    onClick = { showTypedSigSheet = true },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).testTag("setup_type_sig_btn"),
                  ) {
                    Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    Text(if (showTypedSetup) "Edit Typed" else "Type Sign", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                  }
                }

                if (existingBusiness == null && onImportStarterCatalog != null) {
                  Text("Business Category / Starter Catalogue (Optional)", style = MaterialTheme.typography.titleSmall)
                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    FilterChip(
                      selected = selectedIndustry.isBlank(),
                      onClick = { selectedIndustry = "" },
                      label = { Text("Empty Start") },
                    )
                    OfflineProductLibrary.industries.forEach { ind ->
                      FilterChip(
                        selected = selectedIndustry == ind,
                        onClick = { selectedIndustry = ind },
                        label = { Text(ind) },
                      )
                    }
                  }
                  if (selectedIndustry.isNotBlank()) {
                    val count = OfflineProductLibrary.forIndustry(selectedIndustry).size
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        "Pre-seed $count $selectedIndustry items with HSN & GST",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                      )
                      Switch(checked = seedStarterCatalog, onCheckedChange = { seedStarterCatalog = it })
                    }
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  if (showJoinDialog && onJoinByCode != null) {
    AlertDialog(
      onDismissRequest = { showJoinDialog = false },
      title = { Text(strings.joinBusinessLabel) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Enter the invite code from your Business Owner (e.g. LK-XXXXXX).", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(
            value = joinCodeInput,
            onValueChange = { joinCodeInput = it.uppercase().take(16) },
            label = { Text(strings.enterInviteCodeLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("setup_join_code_input"),
          )
        }
      },
      confirmButton = {
        Button(
          enabled = joinCodeInput.isNotBlank(),
          onClick = {
            val code = joinCodeInput.trim()
            onJoinByCode(code) { showJoinDialog = false }
          },
          modifier = Modifier.testTag("setup_confirm_join_btn"),
        ) { Text(strings.joinBusinessLabel) }
      },
      dismissButton = { TextButton(onClick = { showJoinDialog = false }) { Text(strings.cancelLabel) } },
    )
  }

  if (showSignaturePad) {
    val sigFile = remember(existingBusiness?.id) {
      File(context.filesDir, "branding/sig_draft_${existingBusiness?.id ?: "new"}.png")
    }
    SignaturePadSheet(
      outputFile = sigFile,
      onDismiss = { showSignaturePad = false },
      onSaved = { path ->
        signaturePath = path
        signatureMode = "IMAGE"
        showSignaturePad = false
      },
    )
  }

  if (showTypedSigSheet) {
    TypedSignatureGeneratorSheet(
      initialText = typedSigText,
      initialStyleId = typedSigStyle,
      initialColorHex = typedSigColorHex,
      onDismiss = { showTypedSigSheet = false },
      onSave = { text, styleId, colorHex ->
        typedSigText = text
        typedSigStyle = styleId
        typedSigColorHex = colorHex
        signatureMode = "TYPED"
        onSaveTypedSignatureSetup?.invoke(text, styleId, colorHex)
        showTypedSigSheet = false
      },
      onClear = {
        typedSigText = ""
        if (signatureMode == "TYPED") signatureMode = if (signaturePath.isNotBlank()) "IMAGE" else ""
        onSaveTypedSignatureSetup?.invoke("", "", "")
      },
    )
  }
}
