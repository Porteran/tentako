package io.github.professorengineergit.tentako.ui

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

// vibration primitives where the phone has them (11+), view haptics otherwise
class Feel(private val vibrator: Vibrator?, private val fallback: HapticFeedback, private val on: Boolean) {
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    @android.annotation.SuppressLint("WrongConstant")
    private fun supports(vararg ids: Int): Boolean = vibrator != null && vibrator.areAllPrimitivesSupported(*ids)

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun play(effect: VibrationEffect) {
        val v = vibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            else v.vibrate(effect)
        }
    }

    // level 0..1
    fun tick(level: Float) {
        if (!on) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supports(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, VibrationEffect.Composition.PRIMITIVE_TICK)) {
            val l = level.coerceIn(0f, 1f)
            val primitive = if (l < 0.6f) VibrationEffect.Composition.PRIMITIVE_LOW_TICK else VibrationEffect.Composition.PRIMITIVE_TICK
            play(VibrationEffect.startComposition().addPrimitive(primitive, 0.25f + 0.75f * l).compose())
        } else {
            fallback.performHapticFeedback(if (level > 0.6f) HapticFeedbackType.SegmentTick else HapticFeedbackType.SegmentFrequentTick)
        }
    }

    fun begin() {
        if (!on) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supports(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)) {
            play(VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.35f).compose())
        } else fallback.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // thud + click
    fun land() {
        if (!on) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return fallback.performHapticFeedback(HapticFeedbackType.Confirm)
        val thud = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supports(VibrationEffect.Composition.PRIMITIVE_THUD)
        if (thud || supports(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
            val c = VibrationEffect.startComposition()
            if (thud) c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f)
            else c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
            c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.5f, 90)
            c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.3f, 70)
            play(c.compose())
        } else fallback.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    // sparkle: a light pop and a few ticks running out, for the small happy moments
    fun spark() {
        if (!on) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supports(VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_LOW_TICK)) {
            play(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.5f, 60)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.32f, 55)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.18f, 50)
                    .compose(),
            )
        } else fallback.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    fun drop() {
        if (!on) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supports(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL)) {
            play(VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.6f).compose())
        } else fallback.performHapticFeedback(HapticFeedbackType.Reject)
    }
}

@Composable
fun rememberFeel(): Feel {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val on = LocalSettings.current.haptics
    return remember(context, haptics, on) { Feel(vibrator(context), haptics, on) }
}

private fun vibrator(context: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
