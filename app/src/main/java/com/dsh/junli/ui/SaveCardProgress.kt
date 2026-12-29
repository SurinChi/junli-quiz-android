package com.dsh.junli.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 在存档卡片最下边缘绘制一条细进度条。
 * 画在内容之后、父级卡片的圆角裁切之内，所以会贴着卡片底边并在两端自动收进圆角。
 */
fun Modifier.saveProgressBar(
    progress: Float,
    color: Color,
    track: Color
): Modifier = drawWithContent {
    drawContent()
    val height = 3.dp.toPx()
    val fraction = progress.coerceIn(0f, 1f)
    val top = size.height - height
    drawRect(
        color = track,
        topLeft = Offset(0f, top),
        size = Size(size.width, height)
    )
    if (fraction > 0f) {
        drawRect(
            color = color,
            topLeft = Offset(0f, top),
            size = Size(size.width * fraction, height)
        )
    }
}
