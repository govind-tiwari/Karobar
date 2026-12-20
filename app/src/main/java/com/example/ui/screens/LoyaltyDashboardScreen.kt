package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.PartyWithBalance
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.PartyAvatarBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium

/**
 * Loyalty Rewards Dashboard mirroring myBillBook's `fragment_loyalty_dashboard`:
 * program controls, active customer points pool, leaderboard & redemption log.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoyaltyDashboardScreen(
  business: BusinessEntity?,
  parties: List<PartyWithBalance>,
  invoices: List<InvoiceWithLines>,
  onUpdateLoyalty: (enabled: Boolean, pointsPer100: Int) -> Unit,
  onOpenPartyDetail: (String) -> Unit,
  onBack: () -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val ledgerColors = LocalLedgerColors.current
  val sortedCustomers = remember(parties) {
    parties.filter { it.party.loyaltyPoints > 0L }.sortedByDescending { it.party.loyaltyPoints }
  }
  val totalActivePoints = remember(parties) { parties.sumOf { it.party.loyaltyPoints } }
  val redemptionInvoices = remember(invoices) {
    invoices.filter { it.invoice.notes.contains("Redeemed", ignoreCase = true) }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.loyaltyTitle) },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        top = innerPadding.calculateTopPadding() + 10.dp,
        bottom = innerPadding.calculateBottomPadding() + 24.dp,
        start = 16.dp,
        end = 16.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (business != null) {
        item {
          FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Column(modifier = Modifier.weight(1f)) {
                    Text(strings.loyaltyProgram, style = MaterialTheme.typography.titleMedium)
                    Text(strings.loyaltyProgramSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
                Switch(
                  checked = business.loyaltyEnabled,
                  onCheckedChange = { onUpdateLoyalty(it, business.loyaltyPointsPer100Rs) },
                )
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                  "Earn Rate: ${business.loyaltyPointsPer100Rs} ${if (business.loyaltyPointsPer100Rs == 1) "pt" else "pts"} per ₹100",
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  OutlinedButton(onClick = { onUpdateLoyalty(business.loyaltyEnabled, (business.loyaltyPointsPer100Rs - 1).coerceAtLeast(1)) }) { Text("-") }
                  OutlinedButton(onClick = { onUpdateLoyalty(business.loyaltyEnabled, (business.loyaltyPointsPer100Rs + 1).coerceAtMost(20)) }) { Text("+") }
                }
              }
            }
          }
        }
      }

      item {
        Row(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          FlobizSectionCard(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(14.dp)) {
              Text(strings.activePointsPoolLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("$totalActivePoints ${if (totalActivePoints == 1L) "pt" else "pts"}", style = TabularMoneyLarge, color = MaterialTheme.colorScheme.primary)
            }
          }
          FlobizSectionCard(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(14.dp)) {
              Text(strings.loyalCustomersLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("${sortedCustomers.size}", style = TabularMoneyLarge, color = ledgerColors.collect)
            }
          }
        }
      }

      item {
        Text("${strings.customerLeaderboardLabel} (${sortedCustomers.size})", style = MaterialTheme.typography.titleMedium)
      }

      if (sortedCustomers.isEmpty()) {
        item {
          EmptyLedgerCard(
            title = strings.noLoyaltyPointsTitle,
            subtitle = strings.loyaltyProgramSubtitle,
          )
        }
      } else {
        items(sortedCustomers, key = { it.party.id }) { row ->
          FlobizSectionCard(
            onClick = { onOpenPartyDetail(row.party.id) },
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                PartyAvatarBadge(name = row.party.name, size = 32.dp)
                Column(modifier = Modifier.weight(1f)) {
                  Text(row.party.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(row.party.phone.ifBlank { row.party.stateName }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
              StatusPill(
                text = "${row.party.loyaltyPoints} ${if (row.party.loyaltyPoints == 1L) "pt" else "pts"}",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      if (redemptionInvoices.isNotEmpty()) {
        item {
          Text("Recent Redemptions (${redemptionInvoices.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(redemptionInvoices.take(15), key = { it.invoice.id }) { iw ->
          FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${iw.invoice.invoiceNumber} • ${iw.invoice.partyName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(iw.invoice.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
              }
              Text(com.example.domain.GstCalculator.formatInr(iw.invoice.grandTotalPaise), style = TabularMoneyMedium, maxLines = 1, softWrap = false)
            }
          }
        }
      }
    }
  }
}
