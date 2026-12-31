package com.m57.hermescontrol.ui.chat.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R

/**
 * Theme-integrated animated **Orb** indicator shown while waiting for AI output,
 * live timeline activity, or loading pages. Uses soft layered radial gradients
 * derived directly from the active [MaterialTheme.colorScheme] so it blends
 * seamlessly across dark and light presets.
 */
@Composable
fun EnergyCoreIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    coreColor: Color = MaterialTheme.colorScheme.onSurface,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val transition = rememberInfiniteTransition(label = "energy_orb")
    val pulse by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "orb_pulse",
    )
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "orb_drift",
    )
    val breath by transition.animateFloat(
        initialValue = 0.58f,
        targetValue = 1.0f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 1650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "orb_breath",
    )

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension / 2f

        // Soft ambient outer bloom
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            accentColor.copy(alpha = 0.34f * breath),
                            coreColor.copy(alpha = 0.14f * breath),
                            Color.Transparent,
                        ),
                    center = center,
                    radius = radius,
                ),
            radius = radius,
            center = center,
        )

        // Drifting dual-highlight luminous sphere inside the orb
        rotate(degrees = drift, pivot = center) {
            val offsetA = Offset(center.x - radius * 0.16f, center.y - radius * 0.16f)
            val offsetB = Offset(center.x + radius * 0.18f, center.y + radius * 0.14f)
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors =
                            listOf(
                                coreColor.copy(alpha = 0.88f * pulse),
                                accentColor.copy(alpha = 0.55f * pulse),
                                accentColor.copy(alpha = 0.08f),
                            ),
                        center = offsetA,
                        radius = radius * 0.72f * pulse,
                    ),
                radius = radius * 0.64f * pulse,
                center = center,
            )
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors =
                            listOf(
                                accentColor.copy(alpha = 0.62f * breath),
                                Color.Transparent,
                            ),
                        center = offsetB,
                        radius = radius * 0.52f,
                    ),
                radius = radius * 0.48f,
                center = offsetB,
            )
        }

        // Crisp subtle inner pearl specular highlight
        drawCircle(
            color = coreColor.copy(alpha = 0.65f * pulse),
            radius = radius * 0.16f * pulse,
            center = Offset(center.x - radius * 0.10f, center.y - radius * 0.10f),
        )
    }
}

/**
 * Waiting indicator using the theme-matched animated Orb.
 */
@Composable
fun TypingIndicator(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.chat_agent_status_typing)
    Row(
        modifier =
            modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { contentDescription = description }
                .testTag("typing_indicator"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EnergyCoreIndicator(size = 20.dp)
    }
}
