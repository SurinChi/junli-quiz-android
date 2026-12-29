package com.dsh.junli.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * 右滑返回：向右拖动超过一定距离后触发 [onBack]。
 *
 * 在 Initial 阶段（子级滚动容器之前）观察并抢占事件：一旦判断是横向右滑，立刻消费指针事件，
 * 这样纵向滚动容器就不会把这次手势识别成上下滑动。
 *
 * @param edgeOnly 为 true 时只接受从左边缘（48dp 内）开始的手势。
 * @param isExcluded 返回 true 的触点不参与返回手势（例如设置页的停留时间滑杆）。
 */
fun Modifier.swipeBackToPrevious(
    enabled: Boolean = true,
    edgeOnly: Boolean = false,
    isExcluded: (Offset) -> Boolean = { false },
    onBack: () -> Unit
): Modifier = this.then(
    Modifier.pointerInput(enabled, edgeOnly) {
        if (!enabled) return@pointerInput
        val edgeWidth = 48.dp.toPx()
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (edgeOnly && down.position.x > edgeWidth) return@awaitEachGesture
            if (isExcluded(down.position)) return@awaitEachGesture

            var decided = false
            var horizontal = false
            var totalDx = 0f
            var totalDy = 0f
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                totalDx = dx
                totalDy = dy
                if (!decided && (abs(dx) >= slop || abs(dy) >= slop)) {
                    decided = true
                    // 从左边缘出发时，即使带一点上下抖动，只要整体是向右的横向滑动就按返回处理。
                    // 全屏可滑动时更严格一些：只有横向位移大于纵向位移才判定为返回，避免抢走纵向滚动。
                    horizontal = dx > 0f && abs(dx) > abs(dy) * (if (edgeOnly) 0.5f else 1f)
                    if (!horizontal) break
                }
                if (decided && horizontal) change.consume()
            }
            if (decided && horizontal && totalDx > size.width * 0.18f && totalDx > abs(totalDy)) {
                onBack()
            }
        }
    }
)
