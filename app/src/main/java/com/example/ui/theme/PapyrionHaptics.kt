package com.example.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Lightweight Android platform haptic helper backed by [View.performHapticFeedback].
 */
@Immutable
class PapyrionHaptics(private val view: View) {

    /** Crisp tick for chip toggles, mode switches, and filter changes. */
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Tactile key-tap for primary actions such as Convert, Add Batch, Save, Copy, and Export. */
    fun tap() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /** Distinct long-press feedback when picking up a page card to reorder. */
    fun longPress() {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    /** Celebratory confirmation pulse on conversion complete, note save, or batch combine. */
    fun confirm() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }

    /** Distinct rejection feedback on conversion errors, rate limits, or deletions. */
    fun reject() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }
}

@Composable
fun rememberPapyrionHaptics(): PapyrionHaptics {
    val view = LocalView.current
    return remember(view) { PapyrionHaptics(view) }
}
