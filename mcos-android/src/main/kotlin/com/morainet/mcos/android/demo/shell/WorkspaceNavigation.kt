package com.morainet.mcos.android.demo.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

internal enum class ShellPage {
    AGENT, MENU, HISTORY, SEARCH, HOME_SEARCH, SETTINGS, MODEL_SETUP, TOOLS, SKILLS, MCP;

    val isSearch: Boolean get() = this == SEARCH || this == HOME_SEARCH
    val content: ShellPage get() = if (this == MENU) AGENT else this

    fun parent(): ShellPage = when (this) {
        SKILLS, MCP -> TOOLS
        HISTORY, SEARCH, SETTINGS, TOOLS -> MENU
        MENU, MODEL_SETUP, HOME_SEARCH, AGENT -> AGENT
    }
}

@Composable
internal fun Transition<ShellPage>.WorkspacePages(
    modifier: Modifier,
    content: @Composable AnimatedContentScope.(ShellPage) -> Unit,
) {
    AnimatedContent(
        modifier = modifier,
        transitionSpec = {
            val motion = when {
                targetState.isSearch ->
                    (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 28 })
                        .togetherWith(fadeOut(tween(120)))
                initialState.isSearch ->
                    fadeIn(tween(150))
                        .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 28 })
                        .apply { targetContentZIndex = -1f }
                targetState == initialState.parent().content || targetState == ShellPage.AGENT ->
                    (slideInHorizontally(tween(210)) { -it / 6 } + fadeIn(tween(180)))
                        .togetherWith(slideOutHorizontally(tween(210)) { it })
                        .apply { targetContentZIndex = -1f }
                else -> slideInHorizontally(tween(230)) { it }
                    .togetherWith(slideOutHorizontally(tween(230)) { -it / 6 } + fadeOut(tween(200)))
            }
            motion.using(null)
        },
        content = content,
    )
}
