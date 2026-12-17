package io.github.professorengineergit.tentako.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.professorengineergit.tentako.data.AnimationLevel

/**
 * Motion in one place, so every screen moves alike and the animation setting is honoured
 * everywhere: [AnimationLevel.FULL] uses springy, expressive movement; [AnimationLevel.REDUCED]
 * only short fades; [AnimationLevel.OFF] nothing at all. Still GitHub-like: quick and calm,
 * no bounce on content that people read.
 */
object Motion {
    /** Movement of whole screens: lively but settles fast. */
    private val screenSpring = spring<IntOffset>(dampingRatio = 0.86f, stiffness = 420f)
    private val fadeSpring = spring<Float>(stiffness = Spring.StiffnessMediumLow)
    private val scaleSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 420f)
    private val quickFade = tween<Float>(140)
    /** Bars and panels growing or shrinking. */
    val sizeSpring = spring(dampingRatio = 0.9f, stiffness = 500f, visibilityThreshold = IntSize.VisibilityThreshold)

    /** Shared axis along X between tabs: [forward] when the new tab is further right. */
    fun tabs(level: AnimationLevel, forward: Boolean): ContentTransform = when (level) {
        AnimationLevel.OFF -> none()
        AnimationLevel.REDUCED -> fadeIn(quickFade) togetherWith fadeOut(quickFade)
        AnimationLevel.FULL -> {
            val shift = { width: Int -> (width / 10) * if (forward) 1 else -1 }
            (slideInHorizontally(screenSpring) { shift(it) } + fadeIn(fadeSpring)) togetherWith
                (slideOutHorizontally(screenSpring) { -shift(it) } + fadeOut(tween(90)))
        }
    }

    /**
     * Opening a screen on top. With a shared element (a row growing into its thread) the
     * container transform does the work, so the screens only fade.
     */
    fun push(level: AnimationLevel, shared: Boolean): ContentTransform = when (level) {
        AnimationLevel.OFF -> none()
        AnimationLevel.REDUCED -> fadeIn(quickFade) togetherWith fadeOut(quickFade)
        AnimationLevel.FULL -> if (shared) {
            fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120))
        } else {
            (slideInHorizontally(screenSpring) { it / 4 } + fadeIn(fadeSpring) + scaleIn(scaleSpring, initialScale = 0.96f)) togetherWith
                (slideOutHorizontally(screenSpring) { -it / 10 } + fadeOut(tween(120)))
        }
    }

    fun pop(level: AnimationLevel, shared: Boolean): ContentTransform = when (level) {
        AnimationLevel.OFF -> none()
        AnimationLevel.REDUCED -> fadeIn(quickFade) togetherWith fadeOut(quickFade)
        AnimationLevel.FULL -> if (shared) {
            fadeIn(tween(200)) togetherWith fadeOut(tween(160))
        } else {
            (slideInHorizontally(screenSpring) { -it / 10 } + fadeIn(fadeSpring)) togetherWith
                (slideOutHorizontally(screenSpring) { it / 4 } + fadeOut(tween(120)) + scaleOut(scaleSpring, targetScale = 0.96f))
        }
    }

    /** Swapping content in place (a pane, a layout): a soft crossfade. */
    fun swap(level: AnimationLevel): ContentTransform = when (level) {
        AnimationLevel.OFF -> none()
        AnimationLevel.REDUCED -> fadeIn(quickFade) togetherWith fadeOut(quickFade)
        AnimationLevel.FULL -> (fadeIn(tween(200, delayMillis = 40)) + scaleIn(scaleSpring, initialScale = 0.98f)) togetherWith fadeOut(tween(100))
    }

    private fun none() = EnterTransition.None togetherWith ExitTransition.None

    /** Specs for animateItem: list rows slide into their new places when others leave. */
    fun itemPlacement(level: AnimationLevel): FiniteAnimationSpec<IntOffset>? = when (level) {
        AnimationLevel.FULL -> spring(dampingRatio = 0.8f, stiffness = 500f, visibilityThreshold = IntOffset(1, 1))
        AnimationLevel.REDUCED -> tween(150)
        AnimationLevel.OFF -> null
    }

    fun itemFade(level: AnimationLevel): FiniteAnimationSpec<Float>? = when (level) {
        AnimationLevel.FULL -> spring(stiffness = Spring.StiffnessMediumLow)
        AnimationLevel.REDUCED -> tween(120)
        AnimationLevel.OFF -> null
    }

    /** Springs for small things (icons, chips) that may overshoot a little. */
    fun <T> bouncy(level: AnimationLevel): FiniteAnimationSpec<T> = when (level) {
        AnimationLevel.FULL -> spring(dampingRatio = 0.5f, stiffness = 600f)
        AnimationLevel.REDUCED -> tween(120)
        AnimationLevel.OFF -> tween(0)
    }

    /** Keys for the container transform from a row to its thread. */
    fun threadKey(repository: String, number: Int) = "thread:$repository#$number"
}

private object ContainerBounds : BoundsTransform {
    override fun createAnimationSpec(initialBounds: Rect, targetBounds: Rect): FiniteAnimationSpec<Rect> =
        spring(dampingRatio = 0.9f, stiffness = 380f, visibilityThreshold = Rect.VisibilityThreshold)
}

/** Scopes for shared elements, present only while the screens are animated as a whole. */
@OptIn(ExperimentalSharedTransitionApi::class)
class SharedScopes(val transition: SharedTransitionScope, val visibility: AnimatedVisibilityScope)

val LocalSharedScopes = compositionLocalOf<SharedScopes?> { null }

/**
 * Lets a row grow into the screen it opens (and shrink back), the container transform of
 * Material motion. Does nothing without shared scopes, for example in two panes or with
 * reduced motion.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.containerTransform(key: String?): Modifier {
    val scopes = LocalSharedScopes.current ?: return this
    if (key == null) return this
    return with(scopes.transition) {
        this@containerTransform.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = scopes.visibility,
            enter = fadeIn(tween(200, delayMillis = 60)),
            exit = fadeOut(tween(100)),
            boundsTransform = ContainerBounds,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(16.dp)),
        )
    }
}
