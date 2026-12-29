package com.morainet.mcos.android.demo.chat

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.ui.McosToolbar
import com.morainet.mcos.android.demo.ui.McosToolbarButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ChatImagePreview(
    imageId: String,
    imageStore: ChatImageStore,
    modifier: Modifier,
    label: String,
    onOpen: () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(McosRadius.md),
        color = Color.Transparent,
    ) {
        ChatImage(
            imageId = imageId,
            imageStore = imageStore,
            label = label,
            sampleSize = 2,
            modifier = Modifier.fillMaxSize()
                .clickable(role = Role.Button, onClickLabel = "Open image preview", onClick = onOpen),
        )
    }
}

@Composable
internal fun ChatImageGallery(
    imageIds: List<String>,
    startIndex: Int,
    imageStore: ChatImageStore,
    onClose: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = startIndex) { imageIds.size }
    val currentPage = pager.currentPage
    val zoom = key(imageIds[currentPage]) {
        rememberSaveable(stateSaver = ChatImageTransform.Saver) { mutableStateOf(ChatImageTransform()) }
    }
    // Pager cells can outlive the active page. Give them the latest transform when they become active.
    val activeZoom by rememberUpdatedState(zoom)
    val canSwipe by remember(zoom) { derivedStateOf { !zoom.value.isZoomed } }
    val scope = rememberCoroutineScope()
    val toolbarColors = IconButtonDefaults.iconButtonColors(
        contentColor = Color.White,
        disabledContentColor = Color.White.copy(alpha = 0.38f),
    )
    Surface(
        modifier = Modifier.fillMaxSize().semantics { paneTitle = "Image preview" },
        color = Color(0xFF101216),
        contentColor = Color.White,
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = McosSpace.md),
        ) {
            McosToolbar(
                actions = {
                    McosToolbarButton(Icons.Default.Close, "Close image preview", onClose, colors = toolbarColors)
                },
            )
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                pageSpacing = McosSpace.md,
                userScrollEnabled = canSwipe,
                key = { imageIds[it] },
            ) { index ->
                ChatImage(
                    imageId = imageIds[index],
                    imageStore = imageStore,
                    label = "Image ${index + 1}",
                    sampleSize = 1,
                    modifier = Modifier.fillMaxSize().padding(horizontal = McosSpace.md),
                    zoom = if (index == pager.currentPage) activeZoom else null,
                )
            }
            if (imageIds.size > 1) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                        enabled = pager.currentPage > 0 && !pager.isScrollInProgress,
                        colors = toolbarColors,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous image")
                    }
                    Text(
                        "${pager.currentPage + 1} / ${imageIds.size}",
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                    )
                    IconButton(
                        onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                        enabled = pager.currentPage < imageIds.lastIndex && !pager.isScrollInProgress,
                        colors = toolbarColors,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next image")
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatImage(
    imageId: String,
    imageStore: ChatImageStore,
    label: String,
    sampleSize: Int,
    modifier: Modifier,
    zoom: MutableState<ChatImageTransform>? = null,
) {
    var bitmap by remember(imageId, imageStore, sampleSize) { mutableStateOf<Bitmap?>(null) }
    var loaded by remember(imageId, imageStore, sampleSize) { mutableStateOf(false) }
    LaunchedEffect(imageId, imageStore, sampleSize) {
        bitmap = withContext(Dispatchers.IO) {
            imageStore.read(imageId)?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                })
            }
        }
        loaded = true
    }
    val image = bitmap
    if (image == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                if (loaded) "Image unavailable" else "Loading image…",
                modifier = Modifier.padding(McosSpace.xs),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
            )
        }
    } else if (zoom != null) {
        ZoomableChatImage(image.asImageBitmap(), label, zoom, modifier)
    } else {
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = label,
            modifier = modifier,
            contentScale = ContentScale.Fit,
        )
    }
}
