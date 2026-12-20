package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.BillingCycle
import com.example.domain.EntitlementState
import com.example.domain.GatedFeature
import com.example.domain.KarobarPricingCatalog
import com.example.domain.KarobarBillingConfig
import com.example.domain.PlanTier
import com.example.ui.theme.LocalLedgerColors

/**
 * Reusable contextual upgrade bottom sheet shown ONLY when a user taps a gated feature.
 * Always offers a clear "Maybe Later" dismiss button and never traps or deletes data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpgradePromptSheet(
  feature: GatedFeature,
  entitlement: EntitlementState,
  onDismiss: () -> Unit,
  onStartTrial: () -> Unit,
  onOpenPricing: (PlanTier) -> Unit,
) {
  val ledgerColors = LocalLedgerColors.current
  val neededTier = feature.minTier
  val offer = KarobarPricingCatalog.offerFor(neededTier, BillingCycle.ANNUAL)
  val canTryTrial = !entitlement.trialUsed && neededTier == PlanTier.PLUS

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 8.dp)
        .testTag("upgrade_prompt_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.size(44.dp),
        ) {
          androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Icon(
              Icons.Filled.WorkspacePremium,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = feature.label,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          StatusPill(
            text = "Included in ${neededTier.displayName}",
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }

      Text(
        text = feature.pitch,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (offer != null) {
        Surface(
          color = ledgerColors.collectContainer,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, ledgerColors.collect.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Only ${offer.dailyEquivalentText} • No autopay",
                style = MaterialTheme.typography.titleSmall,
                color = ledgerColors.onCollectContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Typical apps charge ₹799–₹4,999/yr • 7-day refund guarantee",
                style = MaterialTheme.typography.labelSmall,
                color = ledgerColors.onCollectContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = "₹${offer.amountInr}/yr",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = ledgerColors.onCollectContainer,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.Filled.Verified, contentDescription = null, tint = ledgerColors.collect, modifier = Modifier.size(16.dp))
        Text(
          text = "Your existing bills, Khata & backups always stay 100% yours.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      val priceSuffix = offer?.let { " — ₹${it.amountInr}/yr" }.orEmpty()
      if (canTryTrial) {
        Button(
          onClick = {
            onStartTrial()
            onDismiss()
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("upgrade_sheet_trial_btn"),
        ) {
          Text("Try Free for 14 Days (No Card)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = {
            onDismiss()
            onOpenPricing(neededTier)
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("upgrade_sheet_view_plans_btn"),
        ) {
          Text("View Plans$priceSuffix", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
      } else {
        Button(
          onClick = {
            onDismiss()
            onOpenPricing(neededTier)
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("upgrade_sheet_view_plans_btn"),
        ) {
          Text("Upgrade to ${neededTier.displayName}$priceSuffix", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
      }

      TextButton(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().testTag("upgrade_sheet_dismiss_btn"),
      ) {
        Text("Maybe Later", maxLines = 1, softWrap = false)
      }
      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}

@Composable
fun GatedLockChip(
  minTier: PlanTier = PlanTier.PLUS,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.primaryContainer,
    shape = RoundedCornerShape(6.dp),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Icon(
        Icons.Filled.Lock,
        contentDescription = "${minTier.displayName} feature",
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(11.dp),
      )
      Text(
        text = if (minTier == PlanTier.BUSINESS) "BIZ" else "PLUS",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

/**
 * Helper to open the user's support WhatsApp chat (`+91 99343 09053`) or fall back to generic share.
 */
fun openKarobarSupportWhatsApp(context: android.content.Context, message: String) {
  val waUri = Uri.parse(KarobarBillingConfig.buildSupportWhatsAppUri(message))
  val opened = runCatching {
    context.startActivity(Intent(Intent.ACTION_VIEW, waUri))
  }.isSuccess
  if (!opened) {
    val share = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, "$message\nSupport: ${KarobarBillingConfig.SUPPORT_WHATSAPP_DISPLAY}")
    }
    runCatching { context.startActivity(Intent.createChooser(share, "Share with Karobar Support")) }
  }
}
