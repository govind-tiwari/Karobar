package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.ui.components.BackToTopButton
import com.example.ui.components.BottomSearchAndFilterDock
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.KarobarBottomSheetDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors

/**
 * Offline GST Rate & HSN/SAC Finder mirroring myBillBook's `gst_rate_finder` tool.
 * Uses bottom-anchored thumb-zone search, bottom-sheet GST slab filters, and back-to-top navigation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GstRateFinderScreen(
  onBack: () -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val ledgerColors = LocalLedgerColors.current
  val listState = rememberLazyListState()
  var query by remember { mutableStateOf("") }
  var rateFilter by remember { mutableStateOf<Int?>(null) }
  var showFilterSheet by remember { mutableStateOf(false) }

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
    Box(modifier = Modifier.fillMaxSize()) {
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
          top = innerPadding.calculateTopPadding() + 10.dp,
          bottom = innerPadding.calculateBottomPadding() + 104.dp,
          start = 16.dp,
          end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        item {
          Row(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Offline HSN/SAC reference • Verify latest CBIC GST notifications before filing.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            if (rateFilter != null) {
              StatusPill(
                text = "GST ${GstCalculator.formatTaxRate(rateFilter!!)}",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
        if (filtered.isEmpty()) {
          item {
            EmptyLedgerCard(
              title = strings.noMatchingHsnLabel,
              subtitle = strings.noMatchingHsnSubtitle,
              actionLabel = if (query.isNotBlank() || rateFilter != null) "Clear Filters" else null,
              onAction = {
                query = ""
                rateFilter = null
              },
              modifier = Modifier.widthIn(max = 720.dp),
            )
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

      Column(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        horizontalAlignment = Alignment.End,
      ) {
        BackToTopButton(
          listState = listState,
          modifier = Modifier.padding(end = 16.dp, bottom = 8.dp),
        )
        BottomSearchAndFilterDock(
          query = query,
          onQueryChange = { query = it },
          placeholder = strings.searchHsnHint,
          searchTestTag = "gst_finder_search_input",
          clearTestTag = "gst_finder_clear_search_btn",
          activeFilterCount = if (rateFilter != null) 1 else 0,
          onFilterClick = { showFilterSheet = true },
          filterTestTag = "gst_finder_filter_btn",
          filterContentDescription = "Filter by GST slab",
          bottomPadding = innerPadding.calculateBottomPadding(),
        )
      }
    }
  }

  if (showFilterSheet) {
    KarobarBottomSheetDialog(
      title = "Filter by GST Slab",
      onDismissRequest = { showFilterSheet = false },
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
          null to strings.allSlabsLabel,
          0 to "0% (Exempt / Nil)",
          500 to "5%",
          1200 to "12%",
          1800 to "18%",
          2800 to "28%",
        ).forEach { (bps, label) ->
          FlobizFilterChip(
            selected = rateFilter == bps,
            onClick = {
              rateFilter = bps
              showFilterSheet = false
            },
            label = label,
            modifier = Modifier.fillMaxWidth().testTag("gst_slab_option_${bps ?: "all"}"),
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = {
            rateFilter = null
            showFilterSheet = false
          },
          modifier = Modifier.weight(1f),
        ) { Text("Reset") }
        Button(
          onClick = { showFilterSheet = false },
          modifier = Modifier.weight(1f),
        ) { Text("Done") }
      }
    }
  }
}
