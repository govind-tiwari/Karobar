package com.example.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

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

/**
 * Single consistent spacing scale (4dp/8dp grid) used across Karobar layouts.
 */
object KarobarSpacing {
  val xs: Dp = 4.dp
  val sm: Dp = 8.dp
  val md: Dp = 12.dp
  val lg: Dp = 16.dp
  val xl: Dp = 24.dp
  val xxl: Dp = 32.dp
}

/**
 * Subtle tactile haptic helpers so confirmations and actions feel crisp and physical.
 */
object KarobarHaptics {
  fun tap(haptic: HapticFeedback) {
    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
  }

  fun success(haptic: HapticFeedback, view: android.view.View? = null) {
    if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    } else {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }
}

/**
 * Springs a bottom sheet content container gently upward into place (instant on reduced motion).
 */
fun Modifier.springSheetEntrance(): Modifier = composed {
  val reducedMotion = LocalReducedMotion.current
  if (reducedMotion) return@composed this
  val progress = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    progress.animateTo(
      targetValue = 1f,
      animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
    )
  }
  this.graphicsLayer {
    val p = progress.value
    translationY = (1f - p) * 28.dp.toPx()
    alpha = (0.85f + 0.15f * p).coerceIn(0f, 1f)
  }
}

/**
 * Adds subtle 3D physical card tilt following touch position, springing smoothly back to flat on release.
 */
fun Modifier.interactiveTiltCard(
  maxTiltDeg: Float = 6.5f,
  enabled: Boolean = true,
): Modifier = composed {
  val reducedMotion = LocalReducedMotion.current
  if (!enabled || reducedMotion) return@composed this
  var cardSize by remember { mutableStateOf(IntSize.Zero) }
  val rotX = remember { Animatable(0f) }
  val rotY = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()

  this
    .onSizeChanged { cardSize = it }
    .graphicsLayer {
      rotationX = rotX.value
      rotationY = rotY.value
      cameraDistance = 12f * density
    }
    .pointerInput(enabled, maxTiltDeg) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        fun applyTilt(pos: Offset) {
          if (cardSize.width <= 0 || cardSize.height <= 0) return
          val nx = ((pos.x / cardSize.width) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
          val ny = ((pos.y / cardSize.height) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
          scope.launch {
            rotY.snapTo(nx * maxTiltDeg)
            rotX.snapTo(-ny * maxTiltDeg)
          }
        }
        applyTilt(down.position)
        do {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          val change = event.changes.firstOrNull { it.id == down.id }
          if (change != null && change.pressed) {
            applyTilt(change.position)
          } else {
            break
          }
        } while (true)
        scope.launch {
          rotX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 360f))
        }
        scope.launch {
          rotY.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 360f))
        }
      }
    }
}

/**
 * Draws a soft radial spotlight glow that follows the user's finger while pressing or sliding across a surface.
 */
fun Modifier.fingerFollowGlow(
  glowColor: Color,
  radius: Dp = 120.dp,
  alphaPeak: Float = 0.18f,
): Modifier = composed {
  val reducedMotion = LocalReducedMotion.current
  if (reducedMotion) return@composed this
  var pointerPos by remember { mutableStateOf(Offset.Unspecified) }
  val glowAlpha = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()

  this
    .drawWithContent {
      drawContent()
      if (glowAlpha.value > 0.005f && pointerPos != Offset.Unspecified) {
        val rPx = radius.toPx()
        drawRect(
          brush = Brush.radialGradient(
            colors = listOf(glowColor.copy(alpha = alphaPeak * glowAlpha.value), Color.Transparent),
            center = pointerPos,
            radius = rPx,
          ),
        )
      }
    }
    .pointerInput(glowColor) {
      awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        pointerPos = down.position
        scope.launch { glowAlpha.animateTo(1f, tween(90)) }
        do {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          val change = event.changes.firstOrNull { it.id == down.id }
          if (change != null && change.pressed) {
            pointerPos = change.position
          } else {
            break
          }
        } while (true)
        scope.launch { glowAlpha.animateTo(0f, tween(280)) }
      }
    }
}

/**
 * Adds a gentle spring rubber-band bounce at the top/bottom edges of a scrollable list.
 */
fun Modifier.overscrollBounce(
  maxOffset: Dp = 28.dp,
): Modifier = composed {
  val reducedMotion = LocalReducedMotion.current
  if (reducedMotion) return@composed this
  val density = LocalDensity.current
  val maxPx = with(density) { maxOffset.toPx() }
  val overscrollY = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()

  val connection = remember(maxPx) {
    object : NestedScrollConnection {
      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (source == NestedScrollSource.UserInput && available.y != 0f) {
          val damped = available.y * 0.28f
          val next = (overscrollY.value + damped).coerceIn(-maxPx, maxPx)
          scope.launch { overscrollY.snapTo(next) }
        }
        return Offset.Zero
      }

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (overscrollY.value != 0f) {
          overscrollY.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 340f))
        }
        return Velocity.Zero
      }
    }
  }

  this
    .nestedScroll(connection)
    .graphicsLayer { translationY = overscrollY.value }
}

/**
 * Allows users to swipe rightward from anywhere along the left edge of a secondary screen to go back,
 * avoiding tiny top-left back buttons.
 */
fun Modifier.leftEdgeSwipeBack(
  enabled: Boolean,
  edgeWidth: Dp = 44.dp,
  triggerDistance: Dp = 84.dp,
  onBack: () -> Unit,
): Modifier = composed {
  if (!enabled) return@composed this
  val density = LocalDensity.current
  val edgePx = with(density) { edgeWidth.toPx() }
  val triggerPx = with(density) { triggerDistance.toPx() }
  this.pointerInput(enabled, edgePx, triggerPx, onBack) {
    var tracking = false
    var totalDx = 0f
    detectHorizontalDragGestures(
      onDragStart = { startOffset ->
        tracking = startOffset.x <= edgePx
        totalDx = 0f
      },
      onDragCancel = {
        tracking = false
        totalDx = 0f
      },
      onDragEnd = {
        if (tracking && totalDx >= triggerPx) {
          onBack()
        }
        tracking = false
        totalDx = 0f
      },
      onHorizontalDrag = { _, dragAmount ->
        if (tracking && dragAmount > 0f) {
          totalDx += dragAmount
        } else if (tracking && dragAmount < -12f) {
          totalDx = (totalDx + dragAmount).coerceAtLeast(0f)
        }
      },
    )
  }
}

/**
 * Lets users swipe down anywhere on a fullscreen preview/viewer or overlay to dismiss it,
 * with subtle visual translation & alpha fade (disabled when reduced motion is active).
 */
fun Modifier.swipeDownToDismiss(
  enabled: Boolean = true,
  triggerDistance: Dp = 110.dp,
  onDismiss: () -> Unit,
): Modifier = composed {
  if (!enabled) return@composed this
  val reducedMotion = LocalReducedMotion.current
  val density = LocalDensity.current
  val triggerPx = with(density) { triggerDistance.toPx() }
  val offsetY = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()

  this
    .graphicsLayer {
      if (!reducedMotion && offsetY.value > 0f) {
        translationY = offsetY.value
        alpha = (1f - (offsetY.value / (triggerPx * 3.5f))).coerceIn(0.65f, 1f)
      }
    }
    .pointerInput(enabled, triggerPx, onDismiss) {
      detectVerticalDragGestures(
        onDragCancel = {
          scope.launch { offsetY.animateTo(0f, spring()) }
        },
        onDragEnd = {
          val dragged = offsetY.value
          if (dragged >= triggerPx) {
            onDismiss()
          } else {
            scope.launch { offsetY.animateTo(0f, spring()) }
          }
        },
        onVerticalDrag = { _, dragAmount ->
          val next = (offsetY.value + dragAmount).coerceAtLeast(0f)
          scope.launch { offsetY.snapTo(next) }
        },
      )
    }
}


