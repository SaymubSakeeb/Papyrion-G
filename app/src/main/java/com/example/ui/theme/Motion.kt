package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Consumes unconsumed vertical scroll deltas and fling velocity bubbling up from a scrollable
 * sheet body so fast scrolling or hitting the top does not accidentally dismiss a ModalBottomSheet.
 * Intentional swipes on the drag handle or pinned sheet header still dismiss normally.
 */
@Composable
fun rememberConsumeSheetVerticalScrollConnection(): NestedScrollConnection = remember {
    object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset = Offset(x = 0f, y = available.y)

        override suspend fun onPostFling(
            consumed: Velocity,
            available: Velocity
        ): Velocity = Velocity(x = 0f, y = available.y)
    }
}

/**
 * Bouncy scale feedback on press that passively observes pointer events on [PointerEventPass.Initial]
 * so it composes cleanly on Buttons, FilterChips, and clickable Surfaces without intercepting clicks
 * or fighting parent scroll gestures.
 */
fun Modifier.pressScale(
    pressedScale: Float = 0.96f,
    enabled: Boolean = true
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    if (!enabled || reducedMotion) return@composed this

    var isPressed by remember { mutableStateOf(false) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press_scale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(touchSlop) {
            awaitEachGesture {
                val firstEvent = awaitPointerEvent(PointerEventPass.Initial)
                val down = firstEvent.changes.firstOrNull { it.changedToDownIgnoreConsumed() }
                    ?: return@awaitEachGesture
                isPressed = true
                val downPosition = down.position
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val anyPressed = event.changes.any { it.pressed }
                        val draggedPastSlop = event.changes.any {
                            it.id == down.id && (it.position - downPosition).getDistance() > touchSlop
                        }
                        if (!anyPressed || draggedPastSlop) {
                            break
                        }
                    }
                } finally {
                    isPressed = false
                }
            }
        }
}

fun <T> papyrionExpressiveSpring(reducedMotion: Boolean): FiniteAnimationSpec<T> =
    if (reducedMotion) {
        snap()
    } else {
        spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

fun <T> papyrionCalmSpring(reducedMotion: Boolean): FiniteAnimationSpec<T> =
    if (reducedMotion) {
        snap()
    } else {
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
    }

/**
 * Ensures ModalBottomSheet clears any top display cutout / camera punch-hole and sits slightly
 * lower so the drag handle pill never hides behind the status bar or camera cutout.
 */
@Composable
fun Modifier.papyrionSheetClearance(): Modifier =
    this
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
        .padding(top = 12.dp)
