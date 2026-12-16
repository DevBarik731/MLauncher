package dev.mlauncher.ui.home.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.mlauncher.data.system.BatteryStatus
import dev.mlauncher.ui.theme.LocalMLauncherPalette

/**
 * Vertical rounded capsule battery indicator with expressive minimal face.
 * Reads animation states exclusively in the draw phase to avoid per-frame recomposition.
 */
@Composable
fun BatteryCapsuleWidget(
    batteryStatus: BatteryStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMLauncherPalette.current
    val isLow = batteryStatus.levelPercent <= 20 && !batteryStatus.isCharging
    val inkColorState = rememberUpdatedState(if (isLow) palette.batteryLowInk else palette.batteryHealthyInk)
    val targetFraction = (batteryStatus.levelPercent / 100f).coerceIn(0.18f, 1f)

    val animatedFillState = animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "battery_fill",
    )
    val trackColorState = animateColorAsState(
        targetValue = if (isLow) palette.batteryLowTrack else palette.batteryHealthyTrack,
        label = "battery_track",
    )
    val fillColorState = animateColorAsState(
        targetValue = if (isLow) palette.batteryLowFill else palette.batteryHealthyFill,
        label = "battery_fill_color",
    )

    Spacer(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Battery ${batteryStatus.levelPercent} percent"
            }
            .drawWithCache {
                val cornerRadius = CornerRadius(size.width / 2f, size.width / 2f)
                val eyeOffset = size.width * 0.16f
                val eyeRadius = size.width * 0.055f
                val mouthWidth = size.width * 0.22f
                val mouthStroke = Stroke(width = size.width * 0.05f, cap = StrokeCap.Round)
                val mouthPath = Path()

                onDrawBehind {
                    drawRect(color = trackColorState.value)

                    val fillHeight = (size.height * animatedFillState.value).coerceAtLeast(size.width)
                    val fillTop = size.height - fillHeight

                    drawRoundRect(
                        color = fillColorState.value,
                        topLeft = Offset(0f, fillTop),
                        size = Size(size.width, fillHeight),
                        cornerRadius = cornerRadius,
                    )

                    val faceCenterY = (fillTop + size.width * 0.55f)
                        .coerceAtMost(size.height - size.width * 0.48f)
                    val faceCenterX = size.width / 2f

                    drawCircle(
                        color = inkColorState.value,
                        radius = eyeRadius,
                        center = Offset(faceCenterX - eyeOffset, faceCenterY - eyeRadius * 0.5f),
                    )
                    drawCircle(
                        color = inkColorState.value,
                        radius = eyeRadius,
                        center = Offset(faceCenterX + eyeOffset, faceCenterY - eyeRadius * 0.5f),
                    )

                    val mouthY = faceCenterY + size.width * 0.08f
                    val mouthCurveY = if (isLow) {
                        mouthY - size.width * 0.07f
                    } else {
                        mouthY + size.width * 0.07f
                    }
                    mouthPath.rewind()
                    mouthPath.moveTo(faceCenterX - mouthWidth / 2f, mouthY)
                    mouthPath.quadraticTo(faceCenterX, mouthCurveY, faceCenterX + mouthWidth / 2f, mouthY)
                    drawPath(
                        path = mouthPath,
                        color = inkColorState.value,
                        style = mouthStroke,
                    )
                }
            },
    )
}
