package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.IndianState
import com.example.domain.IndianStates
import com.example.ui.AppStrings
import com.example.ui.SyncUiState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.ui.theme.KarobarHaptics
import com.example.ui.theme.KarobarShapes
import com.example.ui.theme.KarobarSpacing
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ReducedMotionAnimatedVisibility
import com.example.ui.theme.pressScaleFeedback
import com.example.ui.theme.springSheetEntrance

@Composable
fun LedgerAmountText(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = MaterialTheme.colorScheme.onSurface,
  style: androidx.compose.ui.text.TextStyle = com.example.ui.theme.TabularMoneyMedium,
) {
  Text(
    text = text,
    style = style,
    color = color,
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
  )
}

@Composable
fun LedgerMetricCardRow(
  title: String,
  subtitle: String,
  amountText: String,
  modifier: Modifier = Modifier,
  amountColor: Color = MaterialTheme.colorScheme.onSurface,
  amountSubtitle: String? = null,
  onClick: (() -> Unit)? = null,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier
      .fillMaxWidth()
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        LedgerAmountText(text = amountText, color = amountColor)
        if (!amountSubtitle.isNullOrBlank()) {
          Text(
            text = amountSubtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
          )
        }
      }
    }
  }
}

@Composable
fun StatusPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = containerColor,
    shape = RoundedCornerShape(6.dp),
    modifier = modifier,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

@Composable
fun InvoiceStatusPill(status: String) {
  val ledgerColors = LocalLedgerColors.current
  val (bg, fg) =
    when (status.uppercase()) {
      "PAID", "CONVERTED" -> ledgerColors.collectContainer to ledgerColors.onCollectContainer
      "PARTIAL" -> ledgerColors.gstContainer to ledgerColors.onGstContainer
      "CANCELLED" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
      else -> ledgerColors.payContainer to ledgerColors.onPayContainer
    }
  StatusPill(text = status.uppercase(), containerColor = bg, contentColor = fg)
}

@Composable
fun SyncStatusBadge(
  syncState: SyncUiState,
  pendingCount: Int,
  onClick: () -> Unit,
  strings: AppStrings? = null,
) {
  val ledgerColors = LocalLedgerColors.current
  val reducedMotion = LocalReducedMotion.current
  val isSyncing = syncState is SyncUiState.Syncing
  val syncRotation = if (isSyncing && !reducedMotion) {
    val transition = rememberInfiniteTransition(label = "sync_badge_spin")
    val angle by transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1100, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "sync_badge_angle",
    )
    angle
  } else {
    0f
  }
  val pendingLabel = strings?.syncPendingCount?.let { String.format(it, pendingCount) } ?: "$pendingCount pending"
  val (icon, label, tint) =
    when {
      isSyncing -> Triple(Icons.Filled.CloudSync, strings?.syncSyncing ?: "Syncing...", MaterialTheme.colorScheme.primary)
      syncState is SyncUiState.OfflineOrError -> Triple(Icons.Filled.CloudOff, if (pendingCount > 0) pendingLabel else (strings?.syncOffline ?: "Offline"), ledgerColors.gstBadge)
      pendingCount > 0 -> Triple(Icons.Filled.CloudOff, pendingLabel, ledgerColors.gstBadge)
      else -> Triple(Icons.Filled.CloudDone, strings?.syncCloudSynced ?: "Cloud Synced", ledgerColors.collect)
    }
  Surface(
    color = tint.copy(alpha = 0.12f),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .semantics(mergeDescendants = true) {}
      .clickable(onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
      Icon(
        icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
          .size(15.dp)
          .graphicsLayer { rotationZ = syncRotation },
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = tint,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Reconstructs myBillBook's crisp bordered surface card (`card_radius_medium = 8-12dp`,
 * `1dp` light hairline border `#EBEFF5`).
 */
@Composable
fun FlobizSectionCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 10.dp,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val ledgerColors = LocalLedgerColors.current
  val baseMod = if (onClick != null) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    modifier
      .pressScaleFeedback(interactionSource)
      .clickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        onClick = {
          KarobarHaptics.tap(haptic)
          onClick()
        },
      )
  } else {
    modifier
  }
  Card(
    colors = CardDefaults.cardColors(containerColor = containerColor),
    shape = RoundedCornerShape(cornerRadius),
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    modifier = baseMod,
    content = content,
  )
}

/**
 * Compact rounded-square monogram tile matching Flobiz's 24dp/40dp party and item avatars.
 */
@Composable
fun PartyAvatarBadge(
  name: String,
  size: Dp = 32.dp,
  tintColor: Color = MaterialTheme.colorScheme.primary,
) {
  val initials = remember(name) {
    name.trim()
      .split(Regex("\\s+"))
      .filter { it.isNotEmpty() }
      .take(2)
      .joinToString("") { it.first().uppercase() }
      .ifBlank { "?" }
  }
  Box(
    modifier = Modifier
      .size(size)
      .clip(RoundedCornerShape(8.dp))
      .background(tintColor.copy(alpha = 0.12f)),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initials,
      style = if (size >= 36.dp) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = tintColor,
      maxLines = 1,
    )
  }
}

/**
 * Flobiz-styled choice/filter chip (`#EDECFA` filled + primary border when selected).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlobizFilterChip(
  selected: Boolean,
  onClick: () -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  leadingIcon: (@Composable () -> Unit)? = null,
) {
  val ledgerColors = LocalLedgerColors.current
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) },
    leadingIcon = leadingIcon,
    shape = RoundedCornerShape(18.dp),
    colors = FilterChipDefaults.filterChipColors(
      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
      selectedLabelColor = MaterialTheme.colorScheme.primary,
      containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
      labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    border = FilterChipDefaults.filterChipBorder(
      enabled = true,
      selected = selected,
      borderColor = ledgerColors.cardBorder,
      selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
    ),
    modifier = modifier.minimumInteractiveComponentSize().defaultMinSize(minHeight = 36.dp),
  )
}

@Composable
fun FlobizSearchBar(
  query: String,
  onQueryChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  trailingIcon: (@Composable () -> Unit)? = null,
) {
  val ledgerColors = LocalLedgerColors.current
  OutlinedTextField(
    value = query,
    onValueChange = onQueryChange,
    placeholder = {
      Text(
        placeholder,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    leadingIcon = {
      Icon(
        Icons.Filled.Search,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
    },
    trailingIcon = trailingIcon,
    singleLine = true,
    shape = RoundedCornerShape(10.dp),
    colors = OutlinedTextFieldDefaults.colors(
      focusedContainerColor = MaterialTheme.colorScheme.surface,
      unfocusedContainerColor = MaterialTheme.colorScheme.surface,
      focusedBorderColor = MaterialTheme.colorScheme.primary,
      unfocusedBorderColor = ledgerColors.cardBorder,
    ),
    modifier = modifier.fillMaxWidth(),
  )
}

/**
 * Reproduces Flobiz's reusable `TileView`: icon badge + title + optional subtitle + chevron/switch/value.
 */
@Composable
fun ActionTileRow(
  icon: ImageVector,
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  valueText: String? = null,
  iconTint: Color = MaterialTheme.colorScheme.primary,
  checked: Boolean? = null,
  onCheckedChange: ((Boolean) -> Unit)? = null,
  onClick: (() -> Unit)? = null,
  showDivider: Boolean = false,
) {
  val ledgerColors = LocalLedgerColors.current
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isInteractive = onClick != null || (checked != null && onCheckedChange != null)
  val rowInteractionMod =
    when {
      checked != null && onCheckedChange != null && onClick == null ->
        Modifier.toggleable(
          value = checked,
          role = Role.Switch,
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          onValueChange = { next ->
            KarobarHaptics.tap(haptic)
            onCheckedChange(next)
          },
        )
      onClick != null ->
        Modifier.clickable(
          interactionSource = interactionSource,
          indication = LocalIndication.current,
          onClick = {
            KarobarHaptics.tap(haptic)
            onClick()
          },
        )
      else -> Modifier
    }
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .then(if (isInteractive) Modifier.pressScaleFeedback(interactionSource) else Modifier)
        .then(rowInteractionMod)
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(iconTint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!subtitle.isNullOrBlank()) {
          Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      if (!valueText.isNullOrBlank()) {
        StatusPill(
          text = valueText,
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.primary,
        )
      }
      when {
        checked != null && onCheckedChange != null && onClick == null -> {
          Switch(checked = checked, onCheckedChange = null)
        }
        checked != null && onCheckedChange != null -> {
          Switch(
            checked = checked,
            onCheckedChange = { next ->
              KarobarHaptics.tap(haptic)
              onCheckedChange(next)
            },
          )
        }
        onClick != null -> {
          Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    if (showDivider) {
      HorizontalDivider(
        color = ledgerColors.cardBorder,
        modifier = Modifier.padding(start = 60.dp, end = 14.dp),
      )
    }
  }
}

/**
 * Dual bottom floating action cluster mirroring myBillBook's `btn_bulk_upload` + primary `Create` CTA.
 */
@Composable
fun DualFloatingActionBar(
  secondaryLabel: String,
  secondaryIcon: ImageVector,
  onSecondaryClick: () -> Unit,
  primaryLabel: String,
  primaryIcon: ImageVector,
  onPrimaryClick: () -> Unit,
  modifier: Modifier = Modifier,
  secondaryTestTag: String = "",
  primaryTestTag: String = "",
) {
  val haptic = LocalHapticFeedback.current
  val secondaryInteraction = remember { MutableInteractionSource() }
  val primaryInteraction = remember { MutableInteractionSource() }
  Row(
    modifier = modifier
      .widthIn(max = 720.dp)
      .fillMaxWidth()
      .padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Button(
      onClick = {
        KarobarHaptics.tap(haptic)
        onSecondaryClick()
      },
      interactionSource = secondaryInteraction,
      shape = KarobarShapes.Pill,
      colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.onBackground,
        contentColor = MaterialTheme.colorScheme.surface,
      ),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
      modifier = Modifier
        .weight(1f)
        .defaultMinSize(minHeight = 48.dp)
        .pressScaleFeedback(secondaryInteraction)
        .then(if (secondaryTestTag.isNotBlank()) Modifier.testTag(secondaryTestTag) else Modifier),
    ) {
      Icon(secondaryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(secondaryLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Button(
      onClick = {
        KarobarHaptics.tap(haptic)
        onPrimaryClick()
      },
      interactionSource = primaryInteraction,
      shape = KarobarShapes.Pill,
      colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      modifier = Modifier
        .weight(1.25f)
        .defaultMinSize(minHeight = 48.dp)
        .pressScaleFeedback(primaryInteraction)
        .then(if (primaryTestTag.isNotBlank()) Modifier.testTag(primaryTestTag) else Modifier),
    ) {
      Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text(primaryLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
fun EmptyLedgerCard(
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  icon: ImageVector = Icons.Filled.Inbox,
) {
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  FlobizSectionCard(
    cornerRadius = 12.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth().padding(KarobarSpacing.xl),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        shape = CircleShape,
        modifier = Modifier.size(48.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(KarobarSpacing.md))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(KarobarSpacing.xs))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (actionLabel != null && onAction != null) {
        Spacer(modifier = Modifier.height(KarobarSpacing.lg))
        Button(
          onClick = {
            KarobarHaptics.tap(haptic)
            onAction()
          },
          shape = KarobarShapes.Control,
          interactionSource = interactionSource,
          modifier = Modifier.defaultMinSize(minHeight = 48.dp).pressScaleFeedback(interactionSource),
        ) {
          Text(actionLabel)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndianStatePicker(
  selectedStateCode: String,
  onStateSelected: (IndianState) -> Unit,
  modifier: Modifier = Modifier,
  label: String = "State",
) {
  var showSheet by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  val selected = IndianStates.findByCode(selectedStateCode) ?: IndianState(selectedStateCode, "Select State")

  OutlinedButton(
    onClick = { showSheet = true },
    shape = RoundedCornerShape(8.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Text("$label: ${selected.name} (${selected.code})")
  }

  if (showSheet) {
    ModalBottomSheet(
      onDismissRequest = { showSheet = false },
      shape = KarobarShapes.Sheet,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp),
      ) {
        Text("Select State / UT (Place of Supply)", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        val filtered =
          remember(searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) IndianStates.all
            else IndianStates.all.filter { it.name.lowercase().contains(q) || it.code.contains(q) }
          }
        LazyColumn(modifier = Modifier.height(300.dp)) {
          items(filtered, key = { it.code }) { state ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable {
                  onStateSelected(state)
                  showSheet = false
                }
                .padding(vertical = 12.dp, horizontal = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(state.name, style = MaterialTheme.typography.bodyLarge)
              Text(
                state.code,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlobizSearchBar(
          query = searchQuery,
          onQueryChange = { searchQuery = it },
          placeholder = "Search state or GST code (e.g. 27)",
          trailingIcon = {
            if (searchQuery.isNotBlank()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search")
              }
            }
          },
          modifier = Modifier.padding(bottom = 16.dp),
        )
      }
    }
  }
}

fun openAppPermissionSettings(context: Context) {
  runCatching {
    val intent =
      Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
      ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(intent)
  }
}

@Composable
fun PermissionDeniedRecoveryCard(
  title: String,
  rationale: String,
  onRetry: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.errorContainer,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
      )
      Text(
        text = rationale,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onRetry, modifier = Modifier.weight(1f)) {
          Text("Try Again")
        }
        Button(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
          Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("App Settings")
        }
      }
    }
  }
}

/**
 * Reusable bottom-anchored search bar + optional filter sheet button that sits in the thumb zone
 * and lifts cleanly above the soft keyboard (`imePadding`).
 */
@Composable
fun BottomSearchAndFilterDock(
  query: String,
  onQueryChange: (String) -> Unit,
  placeholder: String,
  searchTestTag: String,
  modifier: Modifier = Modifier,
  clearTestTag: String = "",
  trailingIcon: (@Composable () -> Unit)? = null,
  activeFilterCount: Int = 0,
  onFilterClick: (() -> Unit)? = null,
  filterTestTag: String = "",
  filterContentDescription: String = "Filters",
  bottomPadding: Dp = 0.dp,
  aboveRowContent: (@Composable () -> Unit)? = null,
) {
  val ledgerColors = LocalLedgerColors.current
  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
    tonalElevation = 4.dp,
    shadowElevation = 8.dp,
    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
    border = BorderStroke(1.dp, ledgerColors.cardBorder),
    modifier = modifier.fillMaxWidth().imePadding(),
  ) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Column(
      modifier = Modifier
        .widthIn(max = 720.dp)
        .fillMaxWidth()
        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp + bottomPadding),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (aboveRowContent != null) {
        aboveRowContent()
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = onQueryChange,
          placeholder = {
            Text(
              placeholder,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          leadingIcon = {
            Icon(
              Icons.Filled.Search,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          },
          trailingIcon = trailingIcon ?: {
            ReducedMotionAnimatedVisibility(visible = query.isNotBlank()) {
              IconButton(
                onClick = { onQueryChange("") },
                modifier = if (clearTestTag.isNotBlank()) Modifier.testTag(clearTestTag) else Modifier,
              ) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { /* live filter already updated */ }),
          shape = KarobarShapes.Control,
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.background,
            unfocusedContainerColor = MaterialTheme.colorScheme.background,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = ledgerColors.cardBorder,
          ),
          modifier = Modifier.weight(1f).testTag(searchTestTag),
        )
        if (onFilterClick != null) {
          Surface(
            color = if (activeFilterCount > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = KarobarShapes.Control,
            border = BorderStroke(
              1.dp,
              if (activeFilterCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ledgerColors.cardBorder,
            ),
            modifier = Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
              .minimumInteractiveComponentSize()
              .clip(KarobarShapes.Control)
              .clickable(onClick = onFilterClick)
              .then(if (filterTestTag.isNotBlank()) Modifier.testTag(filterTestTag) else Modifier),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
              BadgedBox(
                badge = {
                  ReducedMotionAnimatedVisibility(visible = activeFilterCount > 0) {
                    Badge { Text(activeFilterCount.toString()) }
                  }
                },
              ) {
                Icon(
                  Icons.Filled.FilterList,
                  contentDescription = filterContentDescription,
                  tint = if (activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
    }
  }
}

/**
 * Compact floating button that appears when scrolled down past [threshold] items so users never
 * have to scroll endlessly back up to the top of a ledger or catalog.
 */
@Composable
fun BackToTopButton(
  listState: LazyListState,
  modifier: Modifier = Modifier,
  threshold: Int = 3,
  testTag: String = "back_to_top_btn",
) {
  val scope = rememberCoroutineScope()
  val reducedMotion = LocalReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val showButton by remember(listState, threshold) {
    derivedStateOf { listState.firstVisibleItemIndex >= threshold }
  }
  ReducedMotionAnimatedVisibility(visible = showButton, modifier = modifier) {
    Surface(
      onClick = {
        KarobarHaptics.tap(haptic)
        scope.launch {
          if (reducedMotion) listState.scrollToItem(0)
          else listState.animateScrollToItem(0)
        }
      },
      color = MaterialTheme.colorScheme.secondaryContainer,
      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      shape = KarobarShapes.Pill,
      shadowElevation = 4.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      interactionSource = interactionSource,
      modifier = Modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .pressScaleFeedback(interactionSource)
        .testTag(testTag),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      ) {
        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Back to top", modifier = Modifier.size(18.dp))
        Text("Top", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
      }
    }
  }
}

/**
 * Bottom sheet replacement for centered AlertDialogs so confirmations and quick actions open
 * comfortably within thumb reach and support swipe-down dismissal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KarobarBottomSheetDialog(
  title: String,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  skipPartiallyExpanded: Boolean = true,
  content: @Composable ColumnScope.() -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismissRequest,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded),
    shape = KarobarShapes.Sheet,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .springSheetEntrance()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(KarobarSpacing.md),
    ) {
      Text(title, style = MaterialTheme.typography.titleLarge)
      content()
    }
  }
}

/**
 * Whole-row tappable toggle item so users never have to aim at a tiny switch or text label.
 */
@Composable
fun FullRowToggleItem(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
) {
  val haptic = LocalHapticFeedback.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .minimumInteractiveComponentSize()
      .clip(KarobarShapes.Small)
      .toggleable(
        value = checked,
        role = Role.Switch,
        onValueChange = { next ->
          KarobarHaptics.tap(haptic)
          onCheckedChange(next)
        },
      )
      .padding(horizontal = 6.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(label, style = MaterialTheme.typography.bodyMedium)
      if (!subtitle.isNullOrBlank()) {
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    Switch(checked = checked, onCheckedChange = null)
  }
}

