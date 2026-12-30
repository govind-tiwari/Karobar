package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.ui.AppLocalization
import com.example.ui.components.SupportCategory
import com.example.ui.components.SupportLaunchResult
import com.example.ui.screens.ContactSupportScreen
import com.example.ui.theme.LekhaBillTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opt-in Robolectric native-graphics screenshot capture test for visual QA of ContactSupportScreen.
 *
 * Run with:
 *   CAPTURE_SUPPORT_SCREENSHOTS=true ./gradlew :app:testDebugUnitTest --tests com.example.ContactSupportScreenshotCaptureTest
 * (or pass -DcaptureSupportScreenshots=true).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class ContactSupportScreenshotCaptureTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  private val outputDir = File("build/reports/support-screenshots")

  @Before
  fun requireOptIn() {
    val enabled =
      System.getProperty("captureSupportScreenshots") == "true" ||
        System.getenv("CAPTURE_SUPPORT_SCREENSHOTS") == "true"
    assumeTrue("Skipping screenshot capture unless captureSupportScreenshots=true", enabled)
    outputDir.mkdirs()
  }

  private fun saveScreenshot(fileName: String) {
    composeTestRule.waitForIdle()
    val bitmap: Bitmap =
      runCatching {
        composeTestRule.onRoot().captureToImage().asAndroidBitmap()
      }.getOrElse {
        lateinit var rendered: Bitmap
        composeTestRule.runOnUiThread {
          val contentView = composeTestRule.activity.findViewById<View>(android.R.id.content)
          val width = contentView.width.coerceAtLeast(1)
          val height = contentView.height.coerceAtLeast(1)
          rendered = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
            contentView.draw(Canvas(bmp))
          }
        }
        rendered
      }
    val outFile = File(outputDir, fileName)
    FileOutputStream(outFile).use { stream ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
    }
    println("Saved screenshot: ${outFile.absolutePath} (${bitmap.width}x${bitmap.height})")
  }

  private fun renderScreen(
    lang: String = "en",
    darkTheme: Boolean = false,
    initialCategory: SupportCategory? = null,
    onWhatsAppLaunch: ((String) -> SupportLaunchResult)? = null,
    afterRender: (() -> Unit)? = null,
    fileName: String,
  ) {
    val strings = AppLocalization.forLang(lang)
    composeTestRule.setContent {
      LekhaBillTheme(darkTheme = darkTheme, reducedMotionOverride = true) {
        Surface(
          color = MaterialTheme.colorScheme.background,
          modifier = Modifier.fillMaxSize(),
        ) {
          ContactSupportScreen(
            strings = strings,
            onBack = {},
            initialCategory = initialCategory,
            onWhatsAppLaunch = onWhatsAppLaunch,
          )
        }
      }
    }
    afterRender?.invoke()
    saveScreenshot(fileName)
  }

  @Test
  fun capture_lang_en() {
    renderScreen(lang = "en", fileName = "lang_en.png")
  }

  @Test
  fun capture_lang_hi() {
    renderScreen(lang = "hi", fileName = "lang_hi.png")
  }

  @Test
  fun capture_lang_gu() {
    renderScreen(lang = "gu", fileName = "lang_gu.png")
  }

  @Test
  fun capture_lang_hig() {
    renderScreen(lang = "hig", fileName = "lang_hig.png")
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h1400dp-xhdpi")
  fun capture_flow_customisation() {
    renderScreen(
      initialCategory = SupportCategory.FEATURE_CUSTOMISATION,
      afterRender = {
        runCatching { composeTestRule.onNodeWithTag("support_submit_whatsapp").performScrollTo() }
      },
      fileName = "flow_customisation.png",
    )
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h1400dp-xhdpi")
  fun capture_flow_suggestion() {
    renderScreen(
      initialCategory = SupportCategory.NEW_FEATURE_SUGGESTION,
      afterRender = {
        runCatching { composeTestRule.onNodeWithTag("support_submit_whatsapp").performScrollTo() }
      },
      fileName = "flow_suggestion.png",
    )
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h1400dp-xhdpi")
  fun capture_flow_technical_issue() {
    renderScreen(
      initialCategory = SupportCategory.TECHNICAL_ISSUE,
      afterRender = {
        runCatching { composeTestRule.onNodeWithTag("support_submit_whatsapp").performScrollTo() }
      },
      fileName = "flow_technical_issue.png",
    )
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h1400dp-xhdpi")
  fun capture_flow_general_query() {
    renderScreen(
      initialCategory = SupportCategory.GENERAL_QUERY,
      afterRender = {
        runCatching { composeTestRule.onNodeWithTag("support_submit_whatsapp").performScrollTo() }
      },
      fileName = "flow_general_query.png",
    )
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h1400dp-xhdpi")
  fun capture_flow_other_assistance() {
    renderScreen(
      initialCategory = SupportCategory.OTHER_ASSISTANCE,
      afterRender = {
        runCatching { composeTestRule.onNodeWithTag("support_submit_whatsapp").performScrollTo() }
      },
      fileName = "flow_other_assistance.png",
    )
  }

  @Test
  fun capture_flow_unavailable_fallback() {
    renderScreen(
      onWhatsAppLaunch = { SupportLaunchResult.Unavailable },
      afterRender = {
        composeTestRule.onNodeWithTag("support_channel_whatsapp").performClick()
        composeTestRule.waitForIdle()
      },
      fileName = "flow_unavailable_fallback.png",
    )
  }

  @Test
  @Config(sdk = [36], qualifiers = "w840dp-h1000dp-xhdpi")
  fun capture_layout_tablet_dark() {
    renderScreen(
      darkTheme = true,
      initialCategory = SupportCategory.FEATURE_CUSTOMISATION,
      fileName = "layout_tablet_dark.png",
    )
  }
}
