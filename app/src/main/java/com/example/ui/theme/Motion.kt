package com.example.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Standardized surface shape tokens across all Karobar screens to avoid ad-hoc corner-radius drift.
 */
object KarobarShapes {
  val Badge = RoundedCornerShape(6.dp)
  val Small = RoundedCornerShape(8.dp)
  val Control = RoundedCornerShape(10.dp)
  val Card = RoundedCornerShape(12.dp)
  val FeatureCard = RoundedCornerShape(16.dp)
  val Sheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
  val Pill = RoundedCornerShape(24.dp)
}

/**
 * Restrained, high-frequency M3 motion tokens suitable for daily merchant bookkeeping.
 * Avoids bouncy physics or multi-item stagger delays so repeated entry remains instantaneous.
 */
object KarobarMotion {
  const val DURATION_FAST = 120
  const val DURATION_STANDARD = 180
  const val DURATION_EMPHASIZED = 240
}

/**
 * CompositionLocal indicating whether animations should be suppressed (`animator_duration_scale == 0f`
 * or explicitly overridden by tests/user setting).
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

fun isSystemReducedMotionEnabled(context: Context): Boolean =
  runCatching {
    Settings.Global.getFloat(
      context.contentResolver,
      Settings.Global.ANIMATOR_DURATION_SCALE,
      1.0f,
    ) == 0f
  }.getOrDefault(false)

@Composable
fun ProvideReducedMotion(
  reducedMotion: Boolean,
  content: @Composable () -> Unit,
) {
  CompositionLocalProvider(LocalReducedMotion provides reducedMotion, content = content)
}

/**
 * Collapsible/expandable section transition that uses crisp M3 fade+expand when motion is active
 * and snaps instantaneously without spatial movement when reduced motion is enabled.
 */
@Composable
fun ReducedMotionAnimatedVisibility(
  visible: Boolean,
  modifier: Modifier = Modifier,
  content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
  val reducedMotion = LocalReducedMotion.current
  AnimatedVisibility(
    visible = visible,
    modifier = modifier,
    enter = if (reducedMotion) {
      EnterTransition.None
    } else {
      fadeIn(tween(KarobarMotion.DURATION_STANDARD, easing = FastOutSlowInEasing)) +
        expandVertically(tween(KarobarMotion.DURATION_STANDARD, easing = FastOutSlowInEasing))
    },
    exit = if (reducedMotion) {
      ExitTransition.None
    } else {
      fadeOut(tween(KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing)) +
        shrinkVertically(tween(KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing))
    },
    content = content,
  )
}

/**
 * Subtle tactile press feedback for cards and quick-action tiles (disabled automatically when
 * reduced motion is active).
 */
fun Modifier.pressScaleFeedback(interactionSource: InteractionSource): Modifier = composed {
  val reducedMotion = LocalReducedMotion.current
  if (reducedMotion) return@composed this
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.98f else 1f,
    animationSpec = tween(durationMillis = KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing),
    label = "press_scale",
  )
  this.graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

@Composable
fun rememberSystemReducedMotion(context: Context): Boolean =
  remember(context) { isSystemReducedMotionEnabled(context) }
