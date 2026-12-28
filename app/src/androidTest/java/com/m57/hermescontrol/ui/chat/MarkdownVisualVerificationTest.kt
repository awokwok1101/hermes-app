package com.m57.hermescontrol.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.m57.hermescontrol.theme.CodeBlockBg
import com.m57.hermescontrol.theme.CodeTerminalBg
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactKind
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactModel
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactPreviewDialog
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactTab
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
        // starts after the 6dp dot plus 12dp gap (about 5% of the 360dp width).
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
            "item text must start after the marker column (left=${itemLeft.value}dp of 360dp)",
            itemLeft.value >= 360f * 0.04f,
        )
        // The first bullet dot must sit on the first text line's optical
        // centre (measured baseline), not on a fixed top padding: compare
        // ink centroids in the first bullet's band (bold lead-in included).
        // Band is anchored on the first dot row in the capture itself.
        val pxPerDp = pixels.width / 360f
        var firstDotTop = -1
        var scanY = belowHeading
        while (scanY < pixels.height && firstDotTop < 0) {
            var scanX = 0
            while (scanX < stripRight) {
                if (pixels[scanX, scanY].toArgb() == surfaceArgb) firstDotTop = scanY
                scanX++
            }
            scanY++
        }
        assertTrue("first bullet dot must render below the heading", firstDotTop >= 0)
        val bandTop = (firstDotTop - 8f * pxPerDp).toInt().coerceAtLeast(0)
        val bandBottom = (firstDotTop + 13f * pxPerDp).toInt().coerceAtMost(pixels.height)
        val itemLeftPx = (itemLeft.value * pxPerDp).toInt()
        var dotSumY = 0L
        var dotCount = 0
        var textSumY = 0L
        var textCount = 0
        for (y in bandTop until bandBottom) {
            for (x in 0 until pixels.width) {
                if (pixels[x, y].toArgb() != surfaceArgb) continue
                if (x < stripRight) {
                    dotSumY += y
                    dotCount++
                } else if (x >= itemLeftPx) {
                    textSumY += y
                    textCount++
                }
            }
        }
        assertTrue(
            "bullet and first-line text ink must render (dots=$dotCount, text=$textCount)",
            dotCount > 20 && textCount > 100,
        )
        val dotCenterDp = dotSumY.toFloat() / dotCount / pxPerDp
        val textCenterDp = textSumY.toFloat() / textCount / pxPerDp
        assertTrue(
            "bullet dot must centre on the first text line (dot=${dotCenterDp}dp, text=${textCenterDp}dp)",
            kotlin.math.abs(dotCenterDp - textCenterDp) <= 2f,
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

    @Test
    fun previewableCardLocksHeightAcrossModesAndOpensFullscreenFromBody() {
        val longHtml =
            """
            ```html
            <!DOCTYPE html>
            <html>
            <head>
            <meta charset="utf-8">
            <title>Sample</title>
            <style>
            body { margin: 0; font-family: sans-serif; }
            .card { padding: 16px; }
            </style>
            </head>
            <body>
            <div class="card">
            <h1>Heading</h1>
            <p>First paragraph of the sample preview document.</p>
            <p>Second paragraph of the sample preview document.</p>
            <ul>
            <li>One</li>
            <li>Two</li>
            </ul>
            </div>
            </body>
            </html>
            ```
            """.trimIndent()
        var openedArtifact: ArtifactModel? = null
        var openedTab: ArtifactTab? = null
        composeTestRule.setContent {
            HermesControlTheme(themePreference = ThemePreference.DARK) {
                Box(
                    modifier =
                        Modifier
                            .width(360.dp)
                            .background(MaterialTheme.colorScheme.background)
                            .testTag("markdown_preview_sample"),
                ) {
                    MarkdownText(
                        text = longHtml,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        onArtifactClick = { artifact, tab ->
                            openedArtifact = artifact
                            openedTab = tab
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        val previewBounds = composeTestRule.onNodeWithTag("code_block").getUnclippedBoundsInRoot()
        val previewHeight = previewBounds.bottom - previewBounds.top
        // Previewable cards keep Copy in the fullscreen toolbar only.
        composeTestRule.onAllNodesWithContentDescription("Copy").assertCountEquals(0)

        // Tap the Code segment of the pill (left half of the tagged pill row).
        composeTestRule.onNodeWithTag("artifact_preview_html").performTouchInput {
            click(Offset(20.dp.toPx(), center.y))
        }
        composeTestRule.waitForIdle()
        val codeBounds = composeTestRule.onNodeWithTag("code_block").getUnclippedBoundsInRoot()
        val codeHeight = codeBounds.bottom - codeBounds.top
        assertTrue(
            "Code and Preview modes must share one card height (preview=$previewHeight, code=$codeHeight)",
            kotlin.math.abs(codeHeight.value - previewHeight.value) <= 1f,
        )

        // Tapping the middle of the Code body opens fullscreen on the Code tab.
        composeTestRule.onNodeWithTag("code_block").performTouchInput { click(center) }
        composeTestRule.waitForIdle()
        assertTrue("tapping the card body must open the fullscreen preview", openedArtifact != null)
        assertEquals(
            "opening from the inline Code tab must request the fullscreen Code tab",
            ArtifactTab.SOURCE,
            openedTab,
        )

        // Switching back to Preview and tapping its middle opens it on Preview.
        openedArtifact = null
        openedTab = null
        composeTestRule.onNodeWithTag("artifact_preview_html").performTouchInput {
            click(Offset(20.dp.toPx() + 34.dp.toPx(), center.y))
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("code_block").performTouchInput { click(center) }
        composeTestRule.waitForIdle()
        assertTrue("tapping the preview panel must open the fullscreen preview", openedArtifact != null)
        assertEquals(
            "opening from the inline Preview tab must request the fullscreen Preview tab",
            ArtifactTab.PREVIEW,
            openedTab,
        )
    }

    @Test
    fun fullscreenOpensOnRequestedTab() {
        val artifact =
            ArtifactModel(
                source =
                    "<!DOCTYPE html><html><body><p>" +
                        "a-very-long-unbroken-source-line-".repeat(20) +
                        "</p></body></html>",
                kind = ArtifactKind.HTML,
                fileName = "sample.html",
                title = "Sample",
            )
        var backgroundArgb = 0
        composeTestRule.setContent {
            HermesControlTheme(themePreference = ThemePreference.DARK) {
                backgroundArgb = MaterialTheme.colorScheme.background.toArgb()
                ArtifactPreviewDialog(
                    artifact = artifact,
                    initialTab = ArtifactTab.SOURCE,
                    onDismissRequest = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Code").assertIsSelected()
        composeTestRule.onNodeWithTag("artifact_source_view").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("artifact_webview").assertCountEquals(0)

        // Soft wrap: the 680-character unbroken line must wrap across many lines
        // instead of staying a single clipped/horizontally-scrolled line.
        val textLayouts = mutableListOf<TextLayoutResult>()
        val sourceNode = composeTestRule.onNodeWithTag("artifact_source_view").fetchSemanticsNode()
        sourceNode.config[SemanticsActions.GetTextLayoutResult].action?.invoke(textLayouts)
        assertTrue(
            "long code lines must soft-wrap (lineCount=${textLayouts.firstOrNull()?.lineCount})",
            (textLayouts.firstOrNull()?.lineCount ?: 0) > 5,
        )

        // Transparent source: no opaque CodeTerminalBg card, and the dialog
        // background fills the code area.
        val pixels = composeTestRule.onNode(isDialog()).captureToImage().toPixelMap()
        val oldCardArgb = CodeTerminalBg.toArgb()
        var oldCardPixels = 0
        var backgroundPixels = 0
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                val argb = pixels[x, y].toArgb()
                if (argb == oldCardArgb) oldCardPixels++
                if (argb == backgroundArgb) backgroundPixels++
            }
        }
        assertEquals("fullscreen code must not draw the old opaque card surface", 0, oldCardPixels)
        assertTrue(
            "fullscreen code must sit on the page background (found $backgroundPixels background pixels)",
            backgroundPixels > pixels.width * pixels.height / 4,
        )
    }
}
