package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.IndianState
import com.example.domain.IndianStates
import com.example.ui.SyncUiState
import com.example.ui.theme.LocalLedgerColors

@Composable
fun StatusPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = containerColor,
    shape = RoundedCornerShape(8.dp),
    modifier = modifier,
  ) {
    Text(
      text = text,
      color = contentColor,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun InvoiceStatusPill(status: String) {
  val ledgerColors = LocalLedgerColors.current
  val (bg, fg) =
    when (status) {
      "PAID" -> ledgerColors.collectContainer to ledgerColors.onCollectContainer
      "PARTIAL" -> ledgerColors.gstContainer to ledgerColors.onGstContainer
      "CANCELLED" -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
      else -> ledgerColors.payContainer to ledgerColors.onPayContainer
    }
  StatusPill(text = status, containerColor = bg, contentColor = fg)
}

@Composable
fun SyncStatusBadge(
  syncState: SyncUiState,
  pendingCount: Int,
  onClick: () -> Unit,
) {
  val ledgerColors = LocalLedgerColors.current
  val (label, icon, bg, fg) =
    when {
      syncState is SyncUiState.Syncing ->
        Quad("Syncing", Icons.Filled.Sync, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
      pendingCount > 0 || syncState is SyncUiState.OfflineOrError ->
        Quad(
          if (pendingCount > 0) "$pendingCount Pending" else "Offline",
          Icons.Filled.CloudOff,
          ledgerColors.gstContainer,
          ledgerColors.onGstContainer,
        )
      else ->
        Quad("Synced", Icons.Filled.CloudDone, ledgerColors.collectContainer, ledgerColors.onCollectContainer)
    }

  Surface(
    onClick = onClick,
    color = bg,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.padding(vertical = 2.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = "Cloud sync status: $label",
        tint = fg,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = label,
        color = fg,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      )
    }
  }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun EmptyLedgerCard(
  title: String,
  subtitle: String,
  actionLabel: String,
  onAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_ledger),
        contentDescription = null,
        modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(14.dp)),
        contentScale = ContentScale.Crop,
      )
      Spacer(modifier = Modifier.height(16.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(16.dp))
      Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
        Text(actionLabel)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndianStatePicker(
  selectedStateCode: String,
  onStateSelected: (IndianState) -> Unit,
  label: String = "State (Place of Supply)",
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  val selected = IndianStates.findByCode(selectedStateCode) ?: IndianStates.findByCode("27")!!

  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { expanded = !expanded },
    modifier = modifier,
  ) {
    OutlinedTextField(
      value = "${selected.code} - ${selected.name}",
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier =
        Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable)
          .fillMaxWidth(),
    )
    ExposedDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
    ) {
      IndianStates.all.forEach { state ->
        DropdownMenuItem(
          text = { Text("${state.code} - ${state.name}") },
          onClick = {
            onStateSelected(state)
            expanded = false
          },
        )
      }
    }
  }
}
