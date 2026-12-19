package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.example.auth.BiometricLockHelper
import com.example.data.local.BusinessEntity
import com.example.domain.InvoiceTheme
import com.example.ui.SyncUiState
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
) {
  val context = LocalContext.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }
  var showSignaturePad by remember { mutableStateOf(false) }
  var showThemePicker by remember { mutableStateOf(false) }
  var showCloseFyDialog by remember { mutableStateOf(false) }
  var fyNewPrefix by remember { mutableStateOf("${activeBusiness.invoicePrefix.trimEnd('-')}-26-") }

  val logoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        val dir = File(context.filesDir, "branding").apply { mkdirs() }
        val out = File(dir, "logo_${activeBusiness.id}.png")
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(out).use { output -> input.copyTo(output) }
        }
        onUpdateBranding(out.absolutePath, null, null, null, null, null, null, null)
      }
    }

  val restorePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (!text.isNullOrBlank()) onRestoreJsonBackup(text)
      }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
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
        "Business & Backup",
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
              Text("Edit Profile")
            }
            OutlinedButton(
              onClick = onAddBusiness,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("add_another_business_btn"),
            ) {
              Icon(Icons.Filled.AddBusiness, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text("New Biz")
            }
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
          Text("Hybrid Cloud Sync & Backup", style = MaterialTheme.typography.titleMedium)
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
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = onSyncNow,
              enabled = syncState !is SyncUiState.Syncing,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("manual_sync_btn"),
            ) {
              Icon(Icons.Filled.CloudSync, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text(if (syncState is SyncUiState.Syncing) "Syncing..." else "Sync Now")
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
              modifier = Modifier.weight(1f).testTag("export_backup_btn"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text("Backup")
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
              onClick = { restorePicker.launch("*/*") },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.Restore, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text("Restore JSON")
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
              modifier = Modifier.weight(1f),
            ) {
              Text("Items CSV")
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
              modifier = Modifier.weight(1f),
            ) {
              Text("Parties CSV")
            }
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
          Text("Invoice Branding & Print Style", style = MaterialTheme.typography.titleMedium)
          Text(
            "Theme: ${InvoiceTheme.fromId(activeBusiness.selectedThemeId).displayName} • Logo: ${if (activeBusiness.logoPath.isNotBlank()) "Added" else "None"} • Sign: ${if (activeBusiness.signaturePath.isNotBlank()) "Saved" else "None"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { logoPicker.launch("image/*") }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Filled.Image, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 2.dp))
              Text("Logo")
            }
            OutlinedButton(onClick = { showSignaturePad = true }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Filled.Draw, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 2.dp))
              Text("Sign")
            }
            OutlinedButton(onClick = { showThemePicker = true }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Filled.Palette, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 2.dp))
              Text("Theme")
            }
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
          Text("Business Modules & Financial Year", style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("REGULAR" to "Regular GST", "COMPOSITION" to "Composition", "UNREGISTERED" to "Unregistered")
              .forEach { (code, label) ->
                FilterChip(
                  selected = activeBusiness.gstRegType == code,
                  onClick = { onUpdateBranding(null, null, null, null, null, null, null, code) },
                  label = { Text(label) },
                )
              }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Multi-Godown / Warehouse", style = MaterialTheme.typography.bodyMedium)
              Text("Track stock across multiple warehouses", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
              Text("Customer Loyalty Points", style = MaterialTheme.typography.bodyMedium)
              Text("Earn ${activeBusiness.loyaltyPointsPer100Rs} pt per ₹100 billed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
              checked = activeBusiness.loyaltyEnabled,
              onCheckedChange = { onUpdateBranding(null, null, null, null, it, null, null, null) },
            )
          }
          OutlinedButton(onClick = { showCloseFyDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.EventRepeat, contentDescription = null)
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            Text("Close Financial Year & Reset Numbering")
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
              Text("Biometric App Lock", style = MaterialTheme.typography.titleSmall)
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
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("App Language", style = MaterialTheme.typography.titleSmall)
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
          Text("Appearance", style = MaterialTheme.typography.titleMedium)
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

    item {
      Button(
        onClick = onSignOut,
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
        Text("Sign Out")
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

  if (showThemePicker) {
    InvoiceThemePickerSheet(
      currentThemeId = activeBusiness.selectedThemeId,
      currentColorHex = activeBusiness.themeColorHex,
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
        TextButton(onClick = { showCloseFyDialog = false }) { Text("Cancel") }
      },
    )
  }
}
