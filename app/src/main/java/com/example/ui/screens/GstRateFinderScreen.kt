package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.GstCalculator
import com.example.domain.OfflineHsnCatalog
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.FlobizSearchBar
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors

/**
 * Offline GST Rate & HSN/SAC Finder mirroring myBillBook's `gst_rate_finder` tool.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GstRateFinderScreen(
  onBack: () -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val ledgerColors = LocalLedgerColors.current
  var query by remember { mutableStateOf("") }
  var rateFilter by remember { mutableStateOf<Int?>(null) }

  val filtered = remember(query, rateFilter) {
    val q = query.trim().lowercase()
    OfflineHsnCatalog.presets.filter { entry ->
      val rateOk = rateFilter == null || entry.defaultGstBps == rateFilter
      val typeLabel = if (entry.isService) "service" else "product"
      val queryOk =
        q.isEmpty() ||
          entry.code.lowercase().contains(q) ||
          entry.description.lowercase().contains(q) ||
          typeLabel.contains(q)
      rateOk && queryOk
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.gstFinderTitle) },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(top = innerPadding.calculateTopPadding() + 8.dp, start = 16.dp, end = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      FlobizSearchBar(
        query = query,
        onQueryChange = { query = it },
        placeholder = strings.searchHsnHint,
        modifier = Modifier.testTag("gst_finder_search_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(
          null to strings.allSlabsLabel,
          0 to "0%",
          500 to "5%",
          1200 to "12%",
          1800 to "18%",
          2800 to "28%",
        ).forEach { (bps, label) ->
          FlobizFilterChip(
            selected = rateFilter == bps,
            onClick = { rateFilter = bps },
            label = label,
          )
        }
      }

      Text(
        text = "Offline HSN/SAC reference • Verify latest CBIC GST notifications before filing.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        if (filtered.isEmpty()) {
          item {
            EmptyLedgerCard(title = strings.noMatchingHsnLabel, subtitle = strings.noMatchingHsnSubtitle)
          }
        } else {
          items(filtered, key = { it.code }) { entry ->
            FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.code, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    StatusPill(
                      text = if (entry.isService) "SERVICE" else "GOODS",
                      containerColor = MaterialTheme.colorScheme.surfaceVariant,
                      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(
                  text = "GST ${GstCalculator.formatTaxRate(entry.defaultGstBps)}",
                  containerColor = ledgerColors.gstContainer,
                  contentColor = ledgerColors.onGstContainer,
                )
              }
            }
          }
        }
      }
    }
  }
}
