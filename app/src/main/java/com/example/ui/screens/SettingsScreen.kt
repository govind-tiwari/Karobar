package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.ui.SyncUiState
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
) {
  val context = LocalContext.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }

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
}
