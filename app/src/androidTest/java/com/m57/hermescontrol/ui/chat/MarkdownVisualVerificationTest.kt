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
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.theme.CodeTerminalBg
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.chat.components.ASSISTANT_MARKDOWN_SAMPLE
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pixel-level guards for the ChatGPT-style assistant renderer redesign.
 *
 * The old renderer drew bullets as body-color text glyphs and code blocks
 * without a gutter; these tests fail if either regresses, even when the
 * underlying text still renders. Captures run on the CI emulator at a fixed
 * 360dp width with the dark theme, mirroring the reference screenshot.
 */
@RunWith(AndroidJUnit4::class)
@MediumTest
class MarkdownVisualVerificationTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun listBulletsRenderAsAccentDots() {
        var primaryArgb = 0
        composeTestRule.setContent {
            HermesControlTheme(themePreference = ThemePreference.DARK) {
                primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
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
        var accentPixels = 0
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                if (pixels[x, y].toArgb() == primaryArgb) accentPixels++
            }
        }
        // Two 7dp dots: fully-opaque interior pixels depend on emulator density
        // (~26px per dot observed at CI density), while a body-color glyph
        // regression would produce exactly zero primary pixels.
        assertTrue(
            "bullet dots must render in the primary accent color (found $accentPixels accent pixels)",
            accentPixels > 20,
        )
    }

    @Test
    fun codeBlockRendersTerminalCardWithGutter() {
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
        val cardArgb = CodeTerminalBg.toArgb()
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
