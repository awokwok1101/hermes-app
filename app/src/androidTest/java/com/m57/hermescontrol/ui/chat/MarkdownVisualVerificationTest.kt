package com.m57.hermescontrol.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.theme.CodeBlockBg
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.chat.components.ASSISTANT_MARKDOWN_SAMPLE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pixel-level guards for the ChatGPT-style assistant renderer redesign.
 *
 * The neutral-palette redesign draws list markers in the body text color (no
 * accent), so these tests fail if a colored marker regresses, if the marker
 * column collapses into the text, or if the code card fill disappears — even
 * when the underlying text still renders. Captures run on the CI emulator at
 * a fixed 360dp width with the dark theme, mirroring the reference screenshot.
 */
@RunWith(AndroidJUnit4::class)
@MediumTest
class MarkdownVisualVerificationTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun listBulletsRenderAsNeutralDots() {
        var primaryArgb = 0
        var surfaceArgb = 0
        composeTestRule.setContent {
            HermesControlTheme(themePreference = ThemePreference.DARK) {
                primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
                surfaceArgb = MaterialTheme.colorScheme.onSurface.toArgb()
                Box(
                    modifier =
                        Modifier
                            .width(360.dp)
                            .background(MaterialTheme.colorScheme.background)
                            .testTag("markdown_sample"),
                ) {
                    MarkdownText(
                        text =
                            """
                            ## Keunggulan

                            - **Mudah dipelajari** — sintaks sederhana dan mudah dipahami.
                            - **Multiplatform** — berjalan di Linux, Windows, dan macOS.
                            """.trimIndent(),
                        textColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        val pixels = composeTestRule.onNodeWithTag("markdown_sample").captureToImage().toPixelMap()
        // Left strip below the heading: only the dots live there; item text
        // starts after the 7dp dot plus 12dp gap (about 5% of the 360dp width).
        val stripRight = (pixels.width * 0.03f).toInt().coerceAtLeast(1)
        val belowHeading = (pixels.height * 0.35f).toInt()
        var dotPixels = 0
        var accentPixels = 0
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                val argb = pixels[x, y].toArgb()
                if (argb == primaryArgb) accentPixels++
                if (y >= belowHeading && x < stripRight && argb == surfaceArgb) dotPixels++
            }
        }
        assertEquals("neutral palette: no primary-accent pixels in plain list content", 0, accentPixels)
        assertTrue(
            "bullet dots must render in the body text color (found $dotPixels dot pixels)",
            dotPixels > 20,
        )
        val itemLeft =
            composeTestRule
                .onNodeWithText(
                    "Mudah dipelajari",
                    substring = true,
                ).getUnclippedBoundsInRoot()
                .left
        assertTrue(
            "item text must start after the marker column (left=$itemLeft of ${pixels.width}px)",
            itemLeft >= pixels.width * 0.04f,
        )
    }

    @Test
    fun codeBlockRendersTerminalCard() {
        composeTestRule.setContent {
            HermesControlTheme(themePreference = ThemePreference.DARK) {
                Box(
                    modifier =
                        Modifier
                            .width(360.dp)
                            .background(MaterialTheme.colorScheme.background)
                            .testTag("markdown_code_sample"),
                ) {
                    MarkdownText(
                        text =
                            """
                            ```python
                            def hello():
                                print("Hello World")

                            hello()
                            ```
                            """.trimIndent(),
                        textColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        composeTestRule.onNodeWithTag("code_block").assertIsDisplayed()
        val pixels = composeTestRule.onNodeWithTag("markdown_code_sample").captureToImage().toPixelMap()
        val cardArgb = CodeBlockBg.toArgb()
        var cardPixels = 0
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                if (pixels[x, y].toArgb() == cardArgb) cardPixels++
            }
        }
        assertTrue(
            "code card background must fill a substantial area (found $cardPixels card pixels)",
            cardPixels > 10_000,
        )
    }

    @Test
    fun referenceSampleRendersEveryBlockType() {
        composeTestRule.setContent {
            HermesControlTheme(themePreference = ThemePreference.DARK) {
                Box(
                    modifier =
                        Modifier
                            .width(360.dp)
                            .background(MaterialTheme.colorScheme.background),
                ) {
                    MarkdownText(
                        text = ASSISTANT_MARKDOWN_SAMPLE,
                        textColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        composeTestRule.onNodeWithTag("code_block").assertIsDisplayed()
        // Table rows sit below the fold in this fixed-height host; existence
        // (not mere inflation elsewhere) still proves the block rendered.
        composeTestRule.onAllNodesWithTag("markdown_table_header_0").assertCountEquals(1)
        composeTestRule.onAllNodesWithTag("markdown_table_cell_2_1").assertCountEquals(1)
    }
}
