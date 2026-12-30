package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.GstCalculator
import com.example.ui.theme.KarobarHaptics
import com.example.ui.theme.KarobarMotion
import com.example.ui.theme.KarobarShapes
import com.example.ui.theme.KarobarSpacing
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.pressScaleFeedback
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * Shimmer skeleton placeholder used instead of bare spinning loaders so layouts never jump.
 */
@Composable
fun KarobarSkeletonCard(
  modifier: Modifier = Modifier,
  height: Dp = 76.dp,
  cornerRadius: Dp = 12.dp,
) {
  val reducedMotion = LocalReducedMotion.current
  val baseColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
  val highlightColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
  val brush = if (reducedMotion) {
    Brush.linearGradient(listOf(baseColor, baseColor))
  } else {
    val transition = rememberInfiniteTransition(label = "skeleton_shimmer")
    val shift by transition.animateFloat(
      initialValue = -300f,
      targetValue = 900f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1250, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "shimmer_shift",
    )
    Brush.linearGradient(
      colors = listOf(baseColor, highlightColor, baseColor),
      start = Offset(shift, 0f),
      end = Offset(shift + 320f, 180f),
    )
  }

  Surface(
    shape = RoundedCornerShape(cornerRadius),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    color = Color.Transparent,
    modifier = modifier.fillMaxWidth().height(height),
  ) {
    Row(
      modifier = Modifier
        .background(brush)
        .padding(KarobarSpacing.md),
      horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.md),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth(0.62f)
            .height(14.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
        )
        Box(
          modifier = Modifier
            .fillMaxWidth(0.38f)
            .height(10.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
        )
      }
      Box(
        modifier = Modifier
          .width(56.dp)
          .height(16.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
      )
    }
  }
}

@Composable
fun KarobarSkeletonList(
  count: Int = 3,
  modifier: Modifier = Modifier,
  cardHeight: Dp = 76.dp,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
  ) {
    repeat(count) {
      KarobarSkeletonCard(height = cardHeight)
    }
  }
}

/**
 * Segmented tab bar with a spring-animated gliding pill highlight instead of jarring swaps.
 */
data class GlidingTabItem(
  val label: String,
  val testTag: String = "",
)

@Composable
fun GlidingSegmentedTabs(
  items: List<GlidingTabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty()) return
  val haptic = LocalHapticFeedback.current
  val reducedMotion = LocalReducedMotion.current
  val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)

  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
    shape = KarobarShapes.Card,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().height(56.dp),
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
      val tabWidth = maxWidth / items.size
      val targetOffset = tabWidth * safeIndex
      val animatedOffset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "gliding_tab_offset",
      )
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(9.dp),
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
        modifier = Modifier
          .offset(x = animatedOffset)
          .width(tabWidth)
          .fillMaxHeight(),
      ) {}

      Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
        items.forEachIndexed { idx, tab ->
          val selected = idx == safeIndex
          val textColor by animateColorAsState(
            targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec = tween(if (reducedMotion) 0 else KarobarMotion.DURATION_FAST),
            label = "tab_text_color_$idx",
          )
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .defaultMinSize(minHeight = 48.dp)
              .clip(RoundedCornerShape(9.dp))
              .clickable {
                if (idx != safeIndex) {
                  KarobarHaptics.tap(haptic)
                  onSelect(idx)
                }
              }
              .then(if (tab.testTag.isNotBlank()) Modifier.testTag(tab.testTag) else Modifier),
          ) {
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
              ),
              color = textColor,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = KarobarSpacing.sm),
            )
          }
        }
      }
    }
  }
}

/**
 * Animates monetary figures smoothly to their target value using tabular numerals (`tnum`)
 * so digits never jump horizontally while rolling.
 */
@Composable
fun RollingCurrencyText(
  amountPaise: Long,
  style: TextStyle,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = LocalReducedMotion.current
  val animatedPaise = remember { Animatable(amountPaise.toFloat()) }
  LaunchedEffect(amountPaise, reducedMotion) {
    if (reducedMotion) {
      animatedPaise.snapTo(amountPaise.toFloat())
    } else {
      animatedPaise.animateTo(
        targetValue = amountPaise.toFloat(),
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
      )
    }
  }
  val displayText = GstCalculator.formatInr(animatedPaise.value.roundToLong())
  Text(
    text = displayText,
    style = style.copy(fontFeatureSettings = "tnum"),
    color = color,
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
  )
}

/**
 * Favorite / like button that pops with radiating mini-hearts and crisp haptic feedback.
 */
@Composable
fun HeartPopButton(
  liked: Boolean,
  onToggle: () -> Unit,
  contentDescription: String = if (liked) "Remove favorite" else "Mark favorite",
  modifier: Modifier = Modifier,
  testTag: String = "",
) {
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val reducedMotion = LocalReducedMotion.current
  val scale = remember { Animatable(1f) }
  val burstProgress = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()
  val heartColor = Color(0xFFE11D48)

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(48.dp)
      .clip(CircleShape)
      .clickable {
        val nextLiked = !liked
        if (nextLiked) KarobarHaptics.success(haptic, view) else KarobarHaptics.tap(haptic)
        onToggle()
        if (!reducedMotion && nextLiked) {
          scope.launch {
            scale.snapTo(0.72f)
            scale.animateTo(1.22f, spring(dampingRatio = 0.45f, stiffness = 620f))
            scale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 420f))
          }
          scope.launch {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(1f, tween(durationMillis = 540, easing = FastOutSlowInEasing))
          }
        }
      }
      .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
  ) {
    if (!reducedMotion && burstProgress.value > 0f && burstProgress.value < 1f) {
      val p = burstProgress.value
      Canvas(modifier = Modifier.size(48.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension * 0.46f
        val particleCount = 6
        for (i in 0 until particleCount) {
          val angle = (i * (360f / particleCount) - 90f) * (Math.PI / 180.0)
          val dist = maxR * p
          val px = cx + (cos(angle) * dist).toFloat()
          val py = cy + (sin(angle) * dist).toFloat()
          val r = (3.4f * (1f - p)).dp.toPx()
          val heartAlpha = (1f - p).coerceIn(0f, 1f)
          drawCircle(color = heartColor.copy(alpha = heartAlpha), radius = r, center = Offset(px, py))
        }
      }
    }
    Icon(
      imageVector = if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
      contentDescription = contentDescription,
      tint = if (liked) heartColor else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier
        .size(22.dp)
        .graphicsLayer {
          scaleX = scale.value
          scaleY = scale.value
        },
    )
  }
}

/**
 * Payment action state for [PayMorphButton].
 */
enum class PayMorphState {
  IDLE,
  PROCESSING,
  DONE,
}

/**
 * Primary payment CTA that smoothly morphs into a glowing emerald checkmark tick on completion,
 * paired with press-scale feedback and haptic confirmation.
 */
@Composable
fun PayMorphButton(
  label: String,
  state: PayMorphState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  doneLabel: String = "Paid!",
  icon: ImageVector = Icons.Filled.Payments,
  testTag: String = "",
) {
  val reducedMotion = LocalReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val ledgerColors = LocalLedgerColors.current

  val bgColor by animateColorAsState(
    targetValue = when (state) {
      PayMorphState.DONE -> ledgerColors.collect
      else -> MaterialTheme.colorScheme.primary
    },
    animationSpec = tween(if (reducedMotion) 0 else 260),
    label = "pay_morph_bg",
  )

  LaunchedEffect(state) {
    if (state == PayMorphState.DONE) {
      KarobarHaptics.success(haptic, view)
    }
  }

  Button(
    onClick = {
      if (state == PayMorphState.IDLE) {
        KarobarHaptics.tap(haptic)
        onClick()
      }
    },
    shape = if (state == PayMorphState.IDLE) KarobarShapes.Card else KarobarShapes.Pill,
    colors = ButtonDefaults.buttonColors(
      containerColor = bgColor,
      contentColor = Color.White,
    ),
    interactionSource = interactionSource,
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .pressScaleFeedback(interactionSource)
      .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
  ) {
    AnimatedContent(
      targetState = state,
      transitionSpec = {
        if (reducedMotion) {
          fadeIn(tween(0)) togetherWith fadeOut(tween(0))
        } else {
          (fadeIn(tween(180)) + scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f))) togetherWith
            (fadeOut(tween(120)) + scaleOut(targetScale = 0.85f))
        }
      },
      label = "pay_morph_content",
    ) { s ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
      ) {
        when (s) {
          PayMorphState.IDLE -> {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          }
          PayMorphState.PROCESSING -> {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              color = Color.White,
              modifier = Modifier.size(18.dp),
            )
            Text("Recording...", maxLines = 1, softWrap = false)
          }
          PayMorphState.DONE -> {
            Icon(Icons.Filled.Check, contentDescription = "Payment recorded", modifier = Modifier.size(20.dp))
            Text(doneLabel, maxLines = 1, softWrap = false)
          }
        }
      }
    }
  }
}

/**
 * Compact alert pill that expands smoothly outward with spring animation when tapped,
 * so urgent info feels calm and organized rather than noisy.
 */
@Composable
fun ExpandingPillAlert(
  pillText: String,
  detailTitle: String,
  detailBody: String,
  actionLabel: String,
  onAction: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
  contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
  icon: ImageVector = Icons.Filled.ErrorOutline,
) {
  var expanded by remember { mutableStateOf(false) }
  val haptic = LocalHapticFeedback.current
  val reducedMotion = LocalReducedMotion.current
  val corner by animateDpAsState(
    targetValue = if (expanded) 16.dp else 24.dp,
    animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = 400f),
    label = "pill_alert_corner",
  )

  Surface(
    color = containerColor,
    contentColor = contentColor,
    shape = RoundedCornerShape(corner),
    border = BorderStroke(1.dp, contentColor.copy(alpha = 0.2f)),
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .clip(RoundedCornerShape(corner))
      .clickable {
        KarobarHaptics.tap(haptic)
        expanded = !expanded
      },
  ) {
    Column(
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = KarobarSpacing.md, vertical = KarobarSpacing.sm),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
      ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(
          text = pillText,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
          contentDescription = if (expanded) "Collapse alert" else "Expand alert",
          modifier = Modifier.size(18.dp),
        )
      }
      if (expanded) {
        Spacer(modifier = Modifier.height(KarobarSpacing.sm))
        Text(detailTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(detailBody, style = MaterialTheme.typography.bodySmall, color = contentColor.copy(alpha = 0.9f))
        Spacer(modifier = Modifier.height(KarobarSpacing.xs))
        TextButton(onClick = {
          KarobarHaptics.tap(haptic)
          onAction()
        }) {
          Text(actionLabel, color = contentColor, fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}

/**
 * Error banner that clearly explains what happened AND how to fix it, with a direct recovery action.
 */
@Composable
fun ActionableErrorBanner(
  title: String,
  howToFix: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.errorContainer,
    contentColor = MaterialTheme.colorScheme.onErrorContainer,
    shape = KarobarShapes.Card,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(KarobarSpacing.md),
      horizontalArrangement = Arrangement.spacedBy(KarobarSpacing.sm),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        Icons.Filled.ErrorOutline,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(20.dp).padding(top = 2.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(howToFix, style = MaterialTheme.typography.bodySmall)
        if (!actionLabel.isNullOrBlank() && onAction != null) {
          TextButton(
            onClick = onAction,
            modifier = Modifier.offset(x = (-12).dp),
          ) {
            Text(actionLabel, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

/**
 * Reveals short display subtitles word by word with gentle alpha progression (snaps on reduced motion).
 */
@Composable
fun WordByWordFadeText(
  text: String,
  style: TextStyle,
  color: Color,
  modifier: Modifier = Modifier,
  wordStepMs: Int = 75,
) {
  val reducedMotion = LocalReducedMotion.current
  val words = remember(text) { text.split(" ").filter { it.isNotEmpty() } }
  if (reducedMotion || words.size <= 1) {
    Text(text = text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
    return
  }
  var revealedCount by remember(text) { mutableIntStateOf(1) }
  LaunchedEffect(text) {
    revealedCount = 1
    while (revealedCount < words.size) {
      kotlinx.coroutines.delay(wordStepMs.toLong())
      revealedCount += 1
    }
  }
  val annotated = remember(words, revealedCount, color) {
    buildAnnotatedString {
      words.forEachIndexed { idx, word ->
        val alpha = if (idx < revealedCount) 1f else 0f
        withStyle(SpanStyle(color = color.copy(alpha = alpha))) {
          append(word)
          if (idx < words.lastIndex) append(" ")
        }
      }
    }
  }
  Text(
    text = annotated,
    style = style,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier,
  )
}
