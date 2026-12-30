package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.ui.theme.KarobarHaptics
import com.example.ui.theme.KarobarMotion
import com.example.ui.theme.KarobarShapes
import com.example.ui.theme.KarobarSprings
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.pulseSuccess
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 1. Tactile toggle switch whose knob stretches horizontally during travel, then settles round.
 */
@Composable
fun KarobarSquashSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val reducedMotion = LocalReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val trackColor by animateColorAsState(
    targetValue = when {
      !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
      checked -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    },
    animationSpec = if (reducedMotion) snap() else tween(KarobarMotion.DURATION_FAST),
    label = "squash_switch_track",
  )

  var isTravelling by remember { mutableStateOf(false) }
  LaunchedEffect(checked) {
    if (reducedMotion) return@LaunchedEffect
    isTravelling = true
    delay(90L)
    isTravelling = false
  }

  val thumbWidth: Dp by animateDpAsState(
    targetValue = if (isTravelling && !reducedMotion) 26.dp else 20.dp,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 560f),
    label = "squash_switch_thumb_w",
  )

  val slideFraction by animateFloatAsState(
    targetValue = if (checked) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else KarobarSprings.Tactile,
    label = "squash_switch_slide",
  )

  val trackWidth = 50.dp
  val trackHeight = 28.dp
  val horizontalPadding = 4.dp

  Box(
    modifier = modifier
      .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
      .toggleable(
        value = checked,
        enabled = enabled,
        role = Role.Switch,
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onValueChange = { next ->
          KarobarHaptics.tap(haptic)
          onCheckedChange(next)
        },
      ),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(width = trackWidth, height = trackHeight)
        .clip(CircleShape)
        .background(trackColor),
      contentAlignment = Alignment.CenterStart,
    ) {
      val maxTravel = (trackWidth - thumbWidth - horizontalPadding * 2).coerceAtLeast(0.dp)
      Box(
        modifier = Modifier
          .offset(x = horizontalPadding + maxTravel * slideFraction)
          .size(width = thumbWidth, height = 20.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.onPrimary),
      )
    }
  }
}

/**
 * 2. Destructive / high-stakes action button requiring a press-and-hold fill before confirming.
 */
@Composable
fun HoldToConfirmButton(
  label: String,
  onConfirm: () -> Unit,
  modifier: Modifier = Modifier,
  holdDurationMs: Long = 900L,
  containerColor: Color = MaterialTheme.colorScheme.error,
  contentColor: Color = MaterialTheme.colorScheme.onError,
  enabled: Boolean = true,
) {
  val reducedMotion = LocalReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val scope = rememberCoroutineScope()
  val progress = remember { Animatable(0f) }

  Surface(
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .clip(KarobarShapes.Control)
      .pointerInput(enabled, holdDurationMs, onConfirm) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          var confirmed = false
          val fillJob: Job = scope.launch {
            progress.animateTo(
              targetValue = 1f,
              animationSpec = tween(
                durationMillis = holdDurationMs.coerceAtLeast(250L).toInt(),
                easing = FastOutSlowInEasing,
              ),
            )
            confirmed = true
            KarobarHaptics.success(haptic, view)
            onConfirm()
          }
          do {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed) {
              break
            }
          } while (!confirmed)
          if (!confirmed) {
            fillJob.cancel()
            scope.launch {
              if (reducedMotion) {
                progress.snapTo(0f)
              } else {
                progress.animateTo(0f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
              }
            }
          } else {
            scope.launch {
              delay(180L)
              progress.snapTo(0f)
            }
          }
        }
      },
    shape = KarobarShapes.Control,
    color = if (enabled) containerColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(
      width = 1.dp,
      color = if (enabled) containerColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
    ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
        .drawBehind {
          val fraction = progress.value.coerceIn(0f, 1f)
          if (fraction > 0.001f) {
            drawRect(
              color = containerColor,
              size = size.copy(width = size.width * fraction),
            )
          }
        },
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = when {
          !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
          progress.value > 0.45f -> contentColor
          else -> containerColor
        },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      )
    }
  }
}

enum class MorphButtonState { IDLE, LOADING, SUCCESS }

/**
 * 3. Action button that morphs width/corners into an active progress pill while loading
 * and pulses a checkmark on success.
 */
@Composable
fun MorphProgressButton(
  label: String,
  state: MorphButtonState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.primary,
  contentColor: Color = MaterialTheme.colorScheme.onPrimary,
  loadingLabel: String? = null,
  successLabel: String? = null,
) {
  val reducedMotion = LocalReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  var successTrigger by remember { mutableIntStateOf(0) }

  LaunchedEffect(state) {
    if (state == MorphButtonState.SUCCESS) {
      successTrigger += 1
      KarobarHaptics.success(haptic, view)
    }
  }

  val cornerRadius by animateDpAsState(
    targetValue = if (state == MorphButtonState.LOADING) 24.dp else 10.dp,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.8f, stiffness = 420f),
    label = "morph_btn_corner",
  )

  val targetColor by animateColorAsState(
    targetValue = when (state) {
      MorphButtonState.SUCCESS -> LocalLedgerColors.current.collect
      MorphButtonState.IDLE, MorphButtonState.LOADING -> containerColor
    },
    animationSpec = if (reducedMotion) snap() else tween(KarobarMotion.DURATION_STANDARD),
    label = "morph_btn_color",
  )

  val shape = RoundedCornerShape(cornerRadius)
  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier
        .pulseSuccess(trigger = successTrigger, color = LocalLedgerColors.current.collect)
        .animateContentSize(
          animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.8f, stiffness = 420f),
        )
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clip(shape)
        .clickable(enabled = state == MorphButtonState.IDLE) {
          KarobarHaptics.tap(haptic)
          onClick()
        },
      shape = shape,
      color = targetColor,
      contentColor = contentColor,
    ) {
      Box(
        modifier = Modifier.padding(
          horizontal = if (state == MorphButtonState.LOADING && loadingLabel == null) 14.dp else 20.dp,
          vertical = 12.dp,
        ),
        contentAlignment = Alignment.Center,
      ) {
        BlurredIconCrossfade(targetState = state) { s ->
          when (s) {
            MorphButtonState.IDLE -> {
              Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
              )
            }
            MorphButtonState.LOADING -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = contentColor,
                  strokeWidth = 2.dp,
                )
                if (!loadingLabel.isNullOrBlank()) {
                  Text(
                    text = loadingLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              }
            }
            MorphButtonState.SUCCESS -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                if (!successLabel.isNullOrBlank()) {
                  Text(
                    text = successLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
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
 * 4. Dropdown menu that scales outward from the tapped [transformOrigin] corner with spring feel.
 */
@Composable
fun OriginAwareDropdownMenu(
  expanded: Boolean,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  transformOrigin: TransformOrigin = TransformOrigin(1f, 0f),
  dimBackdrop: Boolean = true,
  content: @Composable ColumnScope.() -> Unit,
) {
  val reducedMotion = LocalReducedMotion.current
  if (!expanded) return

  val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
  LaunchedEffect(expanded) {
    if (reducedMotion) {
      progress.snapTo(1f)
    } else {
      progress.snapTo(0f)
      progress.animateTo(1f, KarobarSprings.Tactile)
    }
  }

  if (dimBackdrop) {
    Popup(
      alignment = Alignment.TopStart,
      onDismissRequest = onDismissRequest,
      properties = PopupProperties(focusable = false),
    ) {
      FocusStageScrim(
        active = true,
        onDismiss = onDismissRequest,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }

  Popup(
    onDismissRequest = onDismissRequest,
    properties = PopupProperties(focusable = true),
    offset = IntOffset(0, 8),
  ) {
    Surface(
      modifier = modifier
        .graphicsLayer {
          val p = progress.value
          this.transformOrigin = transformOrigin
          scaleX = 0.84f + 0.16f * p
          scaleY = 0.84f + 0.16f * p
          alpha = p.coerceIn(0f, 1f)
        }
        .widthIn(min = 180.dp, max = 280.dp),
      shape = KarobarShapes.Card,
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 4.dp,
      shadowElevation = 6.dp,
      border = BorderStroke(1.dp, LocalLedgerColors.current.cardBorder),
    ) {
      Column(
        modifier = Modifier.padding(vertical = 6.dp),
        content = content,
      )
    }
  }
}

/**
 * 5. Crossfades icons/labels with a subtle blur transition (API 31+ uses RenderEffect blur;
 * older APIs fall back smoothly to alpha + micro-scale).
 */
@Composable
fun <T> BlurredIconCrossfade(
  targetState: T,
  modifier: Modifier = Modifier,
  content: @Composable (T) -> Unit,
) {
  val reducedMotion = LocalReducedMotion.current
  AnimatedContent(
    targetState = targetState,
    modifier = modifier,
    transitionSpec = {
      if (reducedMotion) {
        ContentTransform(EnterTransition.None, ExitTransition.None)
      } else {
        fadeIn(tween(KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing)) togetherWith
          fadeOut(tween(KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing))
      }
    },
    label = "blurred_icon_crossfade",
  ) { state ->
    val isCurrent = state == targetState
    val blurAmount by animateDpAsState(
      targetValue = if (isCurrent || reducedMotion) 0.dp else 3.dp,
      animationSpec = if (reducedMotion) snap() else tween(KarobarMotion.DURATION_FAST),
      label = "icon_crossfade_blur",
    )
    val scaleAmount by animateFloatAsState(
      targetValue = if (isCurrent || reducedMotion) 1f else 0.86f,
      animationSpec = if (reducedMotion) snap() else KarobarSprings.Snappy,
      label = "icon_crossfade_scale",
    )
    val blurModifier =
      if (!reducedMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurAmount > 0.dp) {
        Modifier.blur(blurAmount)
      } else {
        Modifier
      }
    Box(
      modifier = blurModifier.graphicsLayer {
        scaleX = scaleAmount
        scaleY = scaleAmount
      },
      contentAlignment = Alignment.Center,
    ) {
      content(state)
    }
  }
}

/**
 * 6. Circular search icon button that unrolls smoothly into a full search input field.
 */
@Composable
fun ExpandingSearchControl(
  query: String,
  onQueryChange: (String) -> Unit,
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  placeholder: String = "Search",
  modifier: Modifier = Modifier,
) {
  val reducedMotion = LocalReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val progress by animateFloatAsState(
    targetValue = if (expanded) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else KarobarSprings.Gentle,
    label = "expanding_search_progress",
  )

  Surface(
    modifier = modifier
      .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
      .height(48.dp)
      .animateContentSize(
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 360f),
      ),
    shape = CircleShape,
    color = if (expanded) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(
      width = 1.dp,
      color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else LocalLedgerColors.current.cardBorder,
    ),
  ) {
    Row(
      modifier = if (expanded) Modifier.fillMaxWidth().padding(horizontal = 4.dp) else Modifier.width(48.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = {
          KarobarHaptics.tap(haptic)
          onExpandedChange(!expanded)
        },
        modifier = Modifier.size(48.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Search,
          contentDescription = placeholder,
          tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (expanded) {
        Box(
          modifier = Modifier
            .weight(1f)
            .graphicsLayer { alpha = progress.coerceIn(0f, 1f) },
          contentAlignment = Alignment.CenterStart,
        ) {
          if (query.isEmpty()) {
            Text(
              text = placeholder,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
          BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
              color = MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        IconButton(
          onClick = {
            KarobarHaptics.tap(haptic)
            if (query.isNotEmpty()) {
              onQueryChange("")
            } else {
              onExpandedChange(false)
            }
          },
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

/**
 * 7. Smooth crossfade/mask handoff from shimmer skeleton into loaded content (no hard swap).
 */
@Composable
fun SkeletonHandoffContainer(
  isLoading: Boolean,
  skeletonContent: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val reducedMotion = LocalReducedMotion.current
  AnimatedContent(
    targetState = isLoading,
    modifier = modifier,
    transitionSpec = {
      if (reducedMotion) {
        ContentTransform(EnterTransition.None, ExitTransition.None)
      } else {
        fadeIn(tween(KarobarMotion.DURATION_STANDARD, easing = FastOutSlowInEasing)) togetherWith
          fadeOut(tween(KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing))
      }
    },
    label = "skeleton_handoff",
  ) { loading ->
    if (loading) skeletonContent() else content()
  }
}

/**
 * 8. Subtle animated dim scrim that stages focus onto an active overlay or menu.
 */
@Composable
fun FocusStageScrim(
  active: Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = LocalReducedMotion.current
  val alpha by animateFloatAsState(
    targetValue = if (active) 0.28f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(KarobarMotion.DURATION_FAST),
    label = "focus_stage_scrim",
  )
  if (active || alpha > 0.005f) {
    Box(
      modifier = modifier
        .background(Color.Black.copy(alpha = alpha))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        ),
    )
  }
}

/**
 * 9. Card container that animates its size smoothly so expanded content flows in place.
 */
@Composable
fun SharedExpandCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val reducedMotion = LocalReducedMotion.current
  Surface(
    modifier = modifier.animateContentSize(
      animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 360f),
    ),
    shape = KarobarShapes.Card,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, LocalLedgerColors.current.cardBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      content = content,
    )
  }
}

/**
 * 10. Heart toggle button that fills upward like liquid with a gentle slosh rotation and settle.
 */
@Composable
fun LiquidFillHeartButton(
  filled: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
  tintColor: Color = Color(0xFFE11D48),
) {
  val reducedMotion = LocalReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current

  val fillLevel by animateFloatAsState(
    targetValue = if (filled) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(
      durationMillis = KarobarMotion.DURATION_EMPHASIZED,
      easing = FastOutSlowInEasing,
    ),
    label = "liquid_heart_fill",
  )
  val sloshDeg = remember { Animatable(0f) }
  LaunchedEffect(filled) {
    if (reducedMotion || !filled) {
      sloshDeg.snapTo(0f)
      return@LaunchedEffect
    }
    sloshDeg.snapTo(-10f)
    sloshDeg.animateTo(
      targetValue = 0f,
      animationSpec = spring(dampingRatio = 0.48f, stiffness = 380f),
    )
  }

  val scale by animateFloatAsState(
    targetValue = if (filled && !reducedMotion) 1.08f else 1f,
    animationSpec = if (reducedMotion) snap() else KarobarSprings.Pop,
    label = "liquid_heart_scale",
  )

  IconButton(
    onClick = {
      if (filled) KarobarHaptics.tap(haptic) else KarobarHaptics.success(haptic, view)
      onToggle()
    },
    modifier = modifier.size(48.dp),
  ) {
    Box(
      modifier = Modifier
        .size(24.dp)
        .graphicsLayer {
          rotationZ = sloshDeg.value
          scaleX = scale
          scaleY = scale
        },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.FavoriteBorder,
        contentDescription = null,
        tint = if (filled) tintColor else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxSize(),
      )
      if (fillLevel > 0.01f) {
        Icon(
          imageVector = Icons.Filled.Favorite,
          contentDescription = null,
          tint = tintColor,
          modifier = Modifier
            .fillMaxSize()
            .drawWithContent {
              val topY = size.height * (1f - fillLevel.coerceIn(0f, 1f))
              clipRect(top = topY) {
                this@drawWithContent.drawContent()
              }
            },
        )
      }
    }
  }
}
