package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.toSize

private const val DOUBLE_TAP_SCALE = 2f

internal data class ChatImageTransform(
    val scale: Float = 1f,
    // Relative to the fitted image so a different viewport can recover the same focus.
    private val panFraction: Offset = Offset.Zero,
) {
    val isZoomed: Boolean
        get() = scale > 1f

    fun toggleZoomAt(position: Offset, viewport: Size, imageSize: Size): ChatImageTransform {
        return if (isZoomed) ChatImageTransform()
        else transformBy(DOUBLE_TAP_SCALE, Offset.Zero, position, viewport, imageSize)
    }

    fun transformBy(
        zoomChange: Float,
        pan: Offset,
        previousCentroid: Offset,
        viewport: Size,
        imageSize: Size,
    ): ChatImageTransform {
        if (viewport.isEmpty()) return this
        val newScale = (scale * zoomChange).coerceIn(1f, 4f)
        if (newScale == 1f) return ChatImageTransform()

        val origin = previousCentroid - viewport.center
        val ratio = newScale / scale
        val fitted = fittedImageSize(viewport, imageSize)
        val previousTranslation = clampTranslation(translationIn(fitted), viewport, fitted, scale)
        val proposed = (previousTranslation - origin) * ratio + origin + pan
        val bounded = clampTranslation(proposed, viewport, fitted, newScale)
        return ChatImageTransform(newScale, Offset(bounded.x / fitted.width, bounded.y / fitted.height))
    }

    fun constrainedTranslation(viewport: Size, imageSize: Size): Offset {
        val fitted = fittedImageSize(viewport, imageSize)
        return clampTranslation(translationIn(fitted), viewport, fitted, scale)
    }

    private fun translationIn(fitted: Size): Offset =
        Offset(panFraction.x * fitted.width, panFraction.y * fitted.height)

    companion object {
        val Saver = listSaver<ChatImageTransform, Float>(
            save = { listOf(it.scale, it.panFraction.x, it.panFraction.y) },
            restore = { ChatImageTransform(it[0], Offset(it[1], it[2])) },
        )
    }
}

private fun fittedImageSize(viewport: Size, imageSize: Size): Size {
    val fit = minOf(viewport.width / imageSize.width, viewport.height / imageSize.height)
    return Size(imageSize.width * fit, imageSize.height * fit)
}

private fun clampTranslation(translation: Offset, viewport: Size, fitted: Size, scale: Float): Offset {
    val limitX = ((fitted.width * scale - viewport.width) / 2).coerceAtLeast(0f)
    val limitY = ((fitted.height * scale - viewport.height) / 2).coerceAtLeast(0f)
    return Offset(
        x = if (limitX > 0f) translation.x.coerceIn(-limitX, limitX) else 0f,
        y = if (limitY > 0f) translation.y.coerceIn(-limitY, limitY) else 0f,
    )
}

@Composable
internal fun ZoomableChatImage(
    bitmap: ImageBitmap,
    label: String,
    zoom: MutableState<ChatImageTransform>,
    modifier: Modifier,
) {
    val imageSize = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
    Box(
        modifier.clipToBounds()
            .semantics(mergeDescendants = true) {
                onClick(label = "Toggle image zoom") {
                    zoom.value = if (zoom.value.isZoomed) ChatImageTransform() else ChatImageTransform(DOUBLE_TAP_SCALE)
                    true
                }
            }
            .pointerInput(zoom, imageSize) {
                detectTapGestures(
                    onDoubleTap = { zoom.value = zoom.value.toggleZoomAt(it, size.toSize(), imageSize) },
                )
            }
            .pointerInput(zoom, imageSize) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var transforming = false
                    var pendingPan = Offset.Zero
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.any { it.isConsumed }) break

                        // A pinch owns the gesture immediately. A drag on a zoomed image starts after touch slop.
                        transforming = transforming || event.changes.count { it.pressed } >= 2
                        var pan = event.calculatePan()
                        if (!transforming && zoom.value.isZoomed) {
                            pendingPan += pan
                            val distance = pendingPan.getDistance()
                            val touchSlop = viewConfiguration.touchSlop
                            if (distance > touchSlop) {
                                transforming = true
                                pan = pendingPan * (1f - touchSlop / distance)
                            }
                        }
                        if (transforming) {
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val zoomChange = event.calculateZoom()
                            if (centroid != Offset.Unspecified && (zoomChange != 1f || pan != Offset.Zero)) {
                                zoom.value = zoom.value.transformBy(zoomChange, pan, centroid, size.toSize(), imageSize)
                            }
                            // Also consume pointer transitions so a pinch can't register as a tap.
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = label,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val transform = zoom.value
                val offset = transform.constrainedTranslation(size, imageSize)
                scaleX = transform.scale
                scaleY = transform.scale
                translationX = offset.x
                translationY = offset.y
            },
        )
    }
}
