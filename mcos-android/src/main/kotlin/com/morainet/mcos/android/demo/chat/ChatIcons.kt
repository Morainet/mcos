package com.morainet.mcos.android.demo.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private fun chatIcon(name: String, draw: PathBuilder.() -> Unit) =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = draw,
        )
    }.build()

internal val SidebarIcon = chatIcon("Sidebar") {
    moveTo(2f, 8f)
    horizontalLineTo(22f)
    moveTo(2f, 16f)
    horizontalLineTo(15f)
}

internal val NewChatIcon = chatIcon("NewChat") {
    moveTo(12f, 4f)
    horizontalLineTo(7f)
    curveTo(4f, 4f, 3f, 5f, 3f, 8f)
    verticalLineTo(17f)
    curveTo(3f, 20f, 4f, 21f, 7f, 21f)
    horizontalLineTo(16f)
    curveTo(19f, 21f, 20f, 20f, 20f, 17f)
    verticalLineTo(12f)
    moveTo(10f, 14f)
    lineTo(10.7f, 11f)
    lineTo(19f, 2.7f)
    curveTo(20.6f, 1.1f, 23f, 3.5f, 21.4f, 5.1f)
    lineTo(13f, 13.4f)
    close()
}
