package io.github.professorengineergit.tentako.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.professorengineergit.tentako.R
import kotlinx.coroutines.launch
import kotlin.math.abs

// pinch or double tap to zoom, drag down to close
object ImageViewer {
    var src by mutableStateOf<String?>(null)
        private set
    var alt by mutableStateOf("")
        private set

    fun show(url: String, description: String = "") { src = url; alt = description }
    fun dismiss() { src = null }
}

@Composable
fun ImageViewerOverlay() {
    val src = ImageViewer.src ?: return
    Dialog(onDismissRequest = ImageViewer::dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val scope = rememberCoroutineScope()
        val haptics = LocalHapticFeedback.current
        val zoom = remember { Animatable(1f) }
        val pan = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
        val drop = remember { Animatable(0f) }
        val fade = (1f - abs(drop.value) / 900f).coerceIn(0f, 1f)
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.94f * fade))
                .pointerInput(src) {
                    detectTapGestures(
                        onDoubleTap = { at ->
                            scope.launch {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                if (zoom.value > 1.05f) {
                                    launch { zoom.animateTo(1f, spring(0.8f, 400f)) }
                                    pan.animateTo(Offset.Zero, spring(0.8f, 400f))
                                } else {
                                    val target = 2.5f
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    launch { zoom.animateTo(target, spring(0.8f, 400f)) }
                                    pan.animateTo((center - at) * (target - 1f), spring(0.8f, 400f))
                                }
                            }
                        },
                        onTap = { if (zoom.value <= 1.05f) ImageViewer.dismiss() },
                    )
                }
                .pointerInput(src) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var dragging = false
                        do {
                            val event = awaitPointerEvent()
                            val fingers = event.changes.count { it.pressed }
                            val z = event.calculateZoom()
                            val p = event.calculatePan()
                            if (fingers >= 2 || zoom.value > 1.05f) {
                                scope.launch {
                                    val next = (zoom.value * z).coerceIn(1f, 6f)
                                    zoom.snapTo(next)
                                    val limit = Offset(size.width * (next - 1f) / 2f, size.height * (next - 1f) / 2f)
                                    val moved = pan.value + p
                                    pan.snapTo(Offset(moved.x.coerceIn(-limit.x, limit.x), moved.y.coerceIn(-limit.y, limit.y)))
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (fingers == 1 && (dragging || abs(p.y) > abs(p.x))) {
                                dragging = true
                                scope.launch { drop.snapTo(drop.value + p.y) }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        if (dragging) scope.launch {
                            if (abs(drop.value) > 220f) {
                                haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                ImageViewer.dismiss()
                            } else drop.animateTo(0f, spring(0.7f, 500f))
                        }
                        if (zoom.value < 1.05f) scope.launch { zoom.animateTo(1f); pan.animateTo(Offset.Zero) }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val painter = coil3.compose.rememberAsyncImagePainter(src)
            androidx.compose.foundation.Image(
                painter, ImageViewer.alt.ifEmpty { null }, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(8.dp).graphicsLayer {
                    scaleX = zoom.value; scaleY = zoom.value
                    translationX = pan.value.x; translationY = pan.value.y + drop.value
                    val shrink = 1f - (abs(drop.value) / 3000f).coerceAtMost(0.15f)
                    scaleX *= shrink; scaleY *= shrink
                },
            )
            IconButton(onClick = ImageViewer::dismiss, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp).graphicsLayer { alpha = fade }) {
                Icon(Icons.Filled.Close, stringResource(R.string.image_close), tint = Color.White)
            }
        }
    }
}
