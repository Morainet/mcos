package com.morainet.mcos.android.demo.chat

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign

internal const val DrawerWidthFraction = 0.88f
internal val DrawerMaxWidth = 380.dp

/** A deliberate flick can reverse the destination even after crossing the distance threshold. */
internal fun drawerDestination(startProgress: Float, progress: Float, velocityDp: Float): Boolean = when {
    velocityDp >= 600f -> true
    velocityDp <= -600f -> false
    // Interpolate the two endpoint thresholds when interrupting a running spring.
    startProgress > 0.5f -> progress > 0.64f - (1f - startProgress) * 0.28f
    else -> progress >= 0.36f + startProgress * 0.28f
}

/** Short swipes can arrive as two batched motion events on slower devices. */
internal fun drawerVelocity(tracked: Float, travel: Float, elapsedMs: Long, reversed: Boolean): Float {
    if (reversed || elapsedMs !in 1L..210L) return tracked
    // A sparse velocity fit can point backwards even on a monotonic flick.
    val average = travel * 1000f / elapsedMs
    return if (tracked * travel < 0f || abs(average) > abs(tracked)) average else tracked
}

/** Some devices deliver most of a flick in UP, after the final drag sample. */
internal fun drawerReleaseProgress(
    progress: Float,
    pendingPx: Float,
    width: Float,
    elapsedMs: Long,
): Float {
    val end = (progress + pendingPx / width).coerceIn(0f, 1f)
    // Project only the unreported part of a quick swipe, never a slow drag or hold.
    if (elapsedMs !in 1L..320L) return end
    return (end + pendingPx / width * minOf(1f, 100f / elapsedMs)).coerceIn(0f, 1f)
}

internal class DrawerMotion {
    var progress by mutableFloatStateOf(0f)
    val visible by derivedStateOf { progress > 0f }
    var dragging by mutableStateOf(false)
    var release by mutableIntStateOf(0)
    var velocity = 0f
}

@Composable
internal fun rememberDrawerMotion(open: Boolean, enabled: Boolean): DrawerMotion {
    val motion = remember(enabled) { DrawerMotion() }
    LaunchedEffect(motion, open, motion.dragging, motion.release) {
        if (!enabled || motion.dragging) return@LaunchedEffect
        val target = if (open) 1f else 0f
        val velocity = motion.velocity
        motion.velocity = 0f
        if (motion.progress == target) return@LaunchedEffect
        animate(
            initialValue = motion.progress,
            targetValue = target,
            initialVelocity = velocity.coerceIn(-5f, 5f),
            animationSpec = spring(dampingRatio = 1f, stiffness = 530f, visibilityThreshold = 0.001f),
        ) { value, _ ->
            if (!motion.dragging) motion.progress = value.coerceIn(0f, 1f)
        }
    }
    return motion
}

/** Observe the existing hit path. No transparent edge view intercepts taps or text selection. */
@Composable
internal fun Modifier.drawerGestures(
    motion: DrawerMotion,
    open: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
): Modifier {
    if (!enabled) return this
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val focus = LocalFocusManager.current
    val currentOpen by rememberUpdatedState(open)
    val change by rememberUpdatedState(onChange)
    return pointerInput(motion, rtl) {
        val direction = if (rtl) -1f else 1f
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val wasOpen = currentOpen
            val edge = if (rtl) size.width - down.position.x else down.position.x
            if (!wasOpen && !motion.visible && edge > 56.dp.toPx()) return@awaitEachGesture
            val width = minOf(size.width * DrawerWidthFraction, DrawerMaxWidth.toPx()).coerceAtLeast(1f)
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            val slop = viewConfiguration.touchSlop
            while (true) {
                val event = awaitPointerEvent()
                val pointer = event.changes.singleOrNull() ?: return@awaitEachGesture
                if (pointer.isConsumed || pointer.id != down.id) return@awaitEachGesture
                tracker.addPointerInputChange(pointer)
                val delta = pointer.position - down.position
                if (delta.getDistance() < slop) {
                    if (!pointer.pressed) return@awaitEachGesture
                    continue
                }
                val dx = direction * delta.x
                if (abs(dx) <= abs(delta.y) * 1.25f || (!motion.visible && dx <= 0f)) return@awaitEachGesture
                pointer.consume()
                val startProgress = motion.progress
                motion.dragging = true
                if (!wasOpen) focus.clearFocus()
                motion.progress = (motion.progress + (dx - sign(dx) * slop) / width).coerceIn(0f, 1f)
                try {
                    // A batched flick may cross slop only on UP. Never wait for a second gesture.
                    var lastTravel = dx
                    var peak = abs(dx)
                    val finished = !pointer.pressed || horizontalDrag(pointer.id) {
                        lastTravel = direction * (it.position.x - down.position.x)
                        peak = maxOf(peak, abs(lastTravel))
                        tracker.addPointerInputChange(it)
                        motion.progress = (motion.progress + direction * it.positionChange().x / width).coerceIn(0f, 1f)
                        it.consume()
                    }
                    if (finished && wasOpen == currentOpen) {
                        val up = currentEvent.changes.singleOrNull() ?: return@awaitEachGesture
                        if (up.id != down.id) return@awaitEachGesture
                        if (pointer.pressed) tracker.addPointerInputChange(up)
                        val travel = (up.position.x - down.position.x) * direction
                        val tracked = tracker.calculateVelocity().x * direction
                        val reversed = abs(travel) + slop < peak || travel * dx < 0f
                        val elapsed = up.uptimeMillis - down.uptimeMillis
                        val pending = travel - lastTravel
                        val projected = drawerReleaseProgress(motion.progress, pending, width, elapsed)
                        motion.progress = (motion.progress + pending / width).coerceIn(0f, 1f)
                        val velocity = drawerVelocity(
                            tracked = tracked / density,
                            reversed = reversed,
                            travel = travel / density,
                            elapsedMs = elapsed,
                        ) * density
                        motion.velocity = velocity / width
                        val target = drawerDestination(startProgress, projected, velocity / density)
                        if (target != wasOpen) change(target)
                    }
                } finally {
                    motion.dragging = false
                    motion.release++
                }
                break
            }
        }
    }
}
