package com.example

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.BlurredIconCrossfade
import com.example.ui.components.ExpandingSearchControl
import com.example.ui.components.FocusStageScrim
import com.example.ui.components.HoldToConfirmButton
import com.example.ui.components.KarobarSquashSwitch
import com.example.ui.components.LiquidFillHeartButton
import com.example.ui.components.MorphButtonState
import com.example.ui.components.MorphProgressButton
import com.example.ui.components.OriginAwareDropdownMenu
import com.example.ui.components.SharedExpandCard
import com.example.ui.components.SkeletonHandoffContainer
import com.example.ui.theme.KarobarMotion
import com.example.ui.theme.KarobarSprings
import com.example.ui.theme.LekhaBillTheme
import com.example.ui.theme.MotionTier
import com.example.ui.theme.ProvideReducedMotion
import com.example.ui.theme.magneticLean
import com.example.ui.theme.maskReveal
import com.example.ui.theme.pulseSuccess
import com.example.ui.theme.shakeOnError
import com.example.ui.theme.springContentTransform
import com.example.ui.theme.squashAndStretchTap
import com.example.ui.theme.staggeredEntrance
import com.example.ui.theme.velocityTilt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnimationRulesTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun dohertyThreshold_allMotionTierDurationsAndMotionConstantsUnder400ms() {
    val highFreq = KarobarSprings.durationForTier(MotionTier.HIGH_FREQ)
    val standard = KarobarSprings.durationForTier(MotionTier.STANDARD)
    val moment = KarobarSprings.durationForTier(MotionTier.MOMENT)

    assertTrue("HIGH_FREQ duration must be > 0 and < 400ms", highFreq in 1 until 400)
    assertTrue("STANDARD duration must be > 0 and < 400ms", standard in 1 until 400)
    assertTrue("MOMENT duration must be > 0 and < 400ms", moment in 1 until 400)
    assertTrue("Tier durations must be monotonically ordered", highFreq < standard && standard < moment)

    assertTrue(KarobarMotion.DURATION_FAST in 1 until 400)
    assertTrue(KarobarMotion.DURATION_STANDARD in 1 until 400)
    assertTrue(KarobarMotion.DURATION_EMPHASIZED in 1 until 400)
  }

  @Test
  fun karobarSprings_areNonNullAndDistinct() {
    val snappy = KarobarSprings.Snappy
    val tactile = KarobarSprings.Tactile
    val gentle = KarobarSprings.Gentle
    val pop = KarobarSprings.Pop

    assertNotNull(snappy)
    assertNotNull(tactile)
    assertNotNull(gentle)
    assertNotNull(pop)

    assertNotEquals(snappy, tactile)
    assertNotEquals(tactile, gentle)
    assertNotEquals(gentle, pop)
    assertNotEquals(snappy, pop)

    assertEquals(snappy, KarobarSprings.forTier(MotionTier.HIGH_FREQ))
    assertEquals(tactile, KarobarSprings.forTier(MotionTier.STANDARD))
    assertEquals(pop, KarobarSprings.forTier(MotionTier.MOMENT))
  }

  @Test
  fun karobarSquashSwitch_togglesStateAndKeepsMinTouchTarget() {
    var checked by mutableStateOf(false)
    composeTestRule.setContent {
      LekhaBillTheme {
        KarobarSquashSwitch(
          checked = checked,
          onCheckedChange = { checked = it },
          modifier = Modifier.testTag("squash_switch"),
        )
      }
    }

    val node = composeTestRule.onNodeWithTag("squash_switch")
    val bounds = node.getUnclippedBoundsInRoot()
    assertTrue("Switch height must be >= 48dp", (bounds.bottom - bounds.top) >= 48.dp)
    assertTrue("Switch width must be >= 48dp", (bounds.right - bounds.left) >= 48.dp)
    composeTestRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).assertIsDisplayed()

    node.performClick()
    composeTestRule.waitForIdle()
    assertTrue(checked)

    node.performClick()
    composeTestRule.waitForIdle()
    assertFalse(checked)
  }

  @Test
  fun holdToConfirmButton_earlyReleaseDoesNotConfirm_fullHoldConfirms() {
    var confirmCount = 0
    val holdMs = 500L
    composeTestRule.mainClock.autoAdvance = false

    composeTestRule.setContent {
      LekhaBillTheme {
        HoldToConfirmButton(
          label = "Hold to Delete",
          holdDurationMs = holdMs,
          onConfirm = { confirmCount += 1 },
          modifier = Modifier.testTag("hold_btn"),
        )
      }
    }

    val btn = composeTestRule.onNodeWithTag("hold_btn")
    btn.assertIsDisplayed()

    // Early release must NOT trigger confirmation
    btn.performTouchInput { down(center) }
    composeTestRule.mainClock.advanceTimeBy(150L)
    btn.performTouchInput { up() }
    composeTestRule.mainClock.advanceTimeBy(400L)
    assertEquals(0, confirmCount)

    // Full press-and-hold MUST trigger confirmation
    btn.performTouchInput { down(center) }
    composeTestRule.mainClock.advanceTimeBy(holdMs + 150L)
    btn.performTouchInput { up() }
    composeTestRule.mainClock.advanceTimeBy(300L)
    assertEquals(1, confirmCount)
  }

  @Test
  fun morphProgressButton_rendersAllThreeStates() {
    var state by mutableStateOf(MorphButtonState.IDLE)
    var clicks = 0

    composeTestRule.setContent {
      LekhaBillTheme {
        MorphProgressButton(
          label = "Save Bill",
          loadingLabel = "Saving…",
          successLabel = "Saved!",
          state = state,
          onClick = { clicks += 1 },
        )
      }
    }

    composeTestRule.onNodeWithText("Save Bill").assertIsDisplayed().performClick()
    assertEquals(1, clicks)

    state = MorphButtonState.LOADING
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Saving…").assertIsDisplayed().performClick()
    assertEquals("Clicks during LOADING must be ignored", 1, clicks)

    state = MorphButtonState.SUCCESS
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Saved!").assertIsDisplayed()
  }

  @Test
  fun blurredIconCrossfade_swapsTargetCleanly() {
    var toggled by mutableStateOf(false)
    var reduced by mutableStateOf(false)

    composeTestRule.setContent {
      LekhaBillTheme {
        ProvideReducedMotion(reducedMotion = reduced) {
          BlurredIconCrossfade(targetState = toggled) { active ->
            Text(if (active) "IconB" else "IconA")
          }
        }
      }
    }

    composeTestRule.onNodeWithText("IconA").assertIsDisplayed()
    toggled = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("IconB").assertIsDisplayed()

    reduced = true
    toggled = false
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("IconA").assertIsDisplayed()
  }

  @Test
  fun expandingSearchControl_expandsUpdatesQueryAndCollapses() {
    var query by mutableStateOf("")
    var expanded by mutableStateOf(false)

    composeTestRule.setContent {
      LekhaBillTheme {
        ExpandingSearchControl(
          query = query,
          onQueryChange = { query = it },
          expanded = expanded,
          onExpandedChange = { expanded = it },
          placeholder = "Search parties",
          modifier = Modifier.testTag("expanding_search"),
        )
      }
    }

    // Starts collapsed — clicking search icon expands
    assertTrue(composeTestRule.onAllNodesWithText("Search parties").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithContentDescription("Search parties").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertTrue(expanded)
    composeTestRule.onNodeWithText("Search parties").assertIsDisplayed()

    // Typing updates query
    composeTestRule.onNode(hasSetTextAction()).performTextInput("Kaveri")
    composeTestRule.waitForIdle()
    assertEquals("Kaveri", query)

    // Clicking the search icon toggles collapsed cleanly
    composeTestRule.onNodeWithContentDescription("Search parties").performClick()
    composeTestRule.waitForIdle()
    assertFalse(expanded)
  }

  @Test
  fun skeletonHandoffContainer_transitionsFromSkeletonToContent() {
    var isLoading by mutableStateOf(true)

    composeTestRule.setContent {
      LekhaBillTheme {
        SkeletonHandoffContainer(
          isLoading = isLoading,
          skeletonContent = { Text("Loading skeleton") },
        ) {
          Text("Loaded content")
        }
      }
    }

    composeTestRule.onNodeWithText("Loading skeleton").assertIsDisplayed()
    isLoading = false
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Loaded content").assertIsDisplayed()
  }

  @Test
  fun liquidFillHeartButton_togglesFilledState() {
    var filled by mutableStateOf(false)

    composeTestRule.setContent {
      LekhaBillTheme {
        LiquidFillHeartButton(
          filled = filled,
          onToggle = { filled = !filled },
          modifier = Modifier.testTag("liquid_heart"),
        )
      }
    }

    val btn = composeTestRule.onNodeWithTag("liquid_heart").assertIsDisplayed()
    btn.performClick()
    composeTestRule.waitForIdle()
    assertTrue(filled)

    btn.performClick()
    composeTestRule.waitForIdle()
    assertFalse(filled)
  }

  @Test
  fun sharedExpandCard_expandsContentInPlace() {
    var expanded by mutableStateOf(false)

    composeTestRule.setContent {
      LekhaBillTheme {
        SharedExpandCard(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Toggle Card",
            modifier = Modifier
              .fillMaxWidth()
              .clickable { expanded = !expanded }
              .padding(16.dp),
          )
          if (expanded) {
            Text(
              text = "Expanded details",
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      }
    }

    assertTrue(composeTestRule.onAllNodesWithText("Expanded details").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithText("Toggle Card").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Expanded details").assertIsDisplayed()
  }

  @Test
  fun motionModifiers_renderCleanlyUnderNormalAndReducedMotion() {
    var reduced by mutableStateOf(false)
    var shakeTrigger by mutableIntStateOf(0)
    var pulseTrigger by mutableIntStateOf(0)
    var pressed by mutableStateOf(false)
    var maskVisible by mutableStateOf(true)
    var scrimActive by mutableStateOf(false)
    var menuExpanded by mutableStateOf(false)

    assertNotNull(springContentTransform<Int>())

    composeTestRule.setContent {
      LekhaBillTheme {
        ProvideReducedMotion(reducedMotion = reduced) {
          Column {
            Box(
              modifier = Modifier
                .size(120.dp, 60.dp)
                .shakeOnError(shakeTrigger)
                .squashAndStretchTap(pressed)
                .staggeredEntrance(index = 2, tier = MotionTier.STANDARD)
                .maskReveal(visible = maskVisible)
                .pulseSuccess(pulseTrigger)
                .velocityTilt()
                .magneticLean(),
            ) {
              Text("Motion Target")
            }
            FocusStageScrim(
              active = scrimActive,
              onDismiss = { scrimActive = false },
              modifier = Modifier.size(48.dp),
            )
            OriginAwareDropdownMenu(
              expanded = menuExpanded,
              onDismissRequest = { menuExpanded = false },
            ) {
              Text("Menu Option")
            }
          }
        }
      }
    }

    // Normal motion pass
    composeTestRule.onNodeWithText("Motion Target").assertIsDisplayed()
    shakeTrigger = 1
    pulseTrigger = 1
    pressed = true
    scrimActive = true
    menuExpanded = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Menu Option").assertIsDisplayed()

    // Reduced motion pass
    reduced = true
    shakeTrigger = 2
    pulseTrigger = 2
    pressed = false
    maskVisible = false
    maskVisible = true
    scrimActive = false
    menuExpanded = false
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Motion Target").assertIsDisplayed()
  }
}
