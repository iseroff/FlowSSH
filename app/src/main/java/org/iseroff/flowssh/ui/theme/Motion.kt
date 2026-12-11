package org.iseroff.flowssh.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.iseroff.flowssh.domain.model.MotionStyle

@Immutable
data class AppMotionSpecs(
    val style: MotionStyle,
    val spatialSpring: FiniteAnimationSpec<Float>,
    val spatialDpSpring: FiniteAnimationSpec<Dp>,
    val effectsSpring: FiniteAnimationSpec<Float>,
    val effectsColorSpring: FiniteAnimationSpec<Color>,
    val pressScaleTarget: Float
) {
    companion object {
        fun forStyle(style: MotionStyle): AppMotionSpecs = when (style) {
            MotionStyle.EXPRESSIVE -> AppMotionSpecs(
                style = style,
                spatialSpring = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                spatialDpSpring = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = 0.5.dp
                ),
                effectsSpring = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                effectsColorSpring = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                pressScaleTarget = 0.965f
            )

            MotionStyle.STANDARD -> AppMotionSpecs(
                style = style,
                spatialSpring = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                spatialDpSpring = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                    visibilityThreshold = 0.5.dp
                ),
                effectsSpring = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                effectsColorSpring = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                pressScaleTarget = 0.98f
            )

            MotionStyle.REDUCED -> AppMotionSpecs(
                style = style,
                spatialSpring = snap(),
                spatialDpSpring = snap(),
                effectsSpring = tween(durationMillis = 100),
                effectsColorSpring = tween(durationMillis = 100),
                pressScaleTarget = 1f
            )
        }
    }
}

val LocalAppMotion = staticCompositionLocalOf {
    AppMotionSpecs.forStyle(MotionStyle.EXPRESSIVE)
}

val LocalHapticsEnabled = staticCompositionLocalOf { true }
