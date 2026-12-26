package com.morainet.mcos.android.demo.chat

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

internal class ChatDisclosure(
    val visibility: MutableTransitionState<Boolean>,
    val header: Modifier,
    val toggle: () -> Unit,
) {
    val expanded: Boolean get() = visibility.targetState
}

/** In a bottom-anchored chat the header can move above the viewport as its content expands. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun rememberChatDisclosure(id: Long): ChatDisclosure {
    var open by rememberSaveable(id) { mutableStateOf(false) }
    val requester = remember(id) { BringIntoViewRequester() }
    val visibility = remember(id) { MutableTransitionState(open) }
    var reveal by remember(id) { mutableStateOf(false) }
    LaunchedEffect(visibility.currentState, visibility.isIdle, reveal) {
        if (reveal && visibility.isIdle && visibility.currentState) {
            requester.bringIntoView()
            reveal = false
        }
    }
    return ChatDisclosure(visibility, Modifier.bringIntoViewRequester(requester)) {
        open = !open
        reveal = open
        visibility.targetState = open
    }
}
