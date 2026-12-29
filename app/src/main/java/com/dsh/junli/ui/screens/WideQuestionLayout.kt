package com.dsh.junli.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/**
 * 与网页新版一致的宽屏断点：可用宽度 ≥768dp（平板竖屏、折叠屏展开、横屏手机/桌面窗口）时，
 * 答题页和回顾页的题目面板停靠在右侧；窄于 768dp 时继续使用底部 MochiSheet。
 */
val WIDE_QUESTION_MIN_WIDTH = 768.dp

@Composable
fun WideQuestionLayout(
    panelShown: Boolean,
    panel: @Composable () -> Unit,
    content: @Composable (wide: Boolean) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WIDE_QUESTION_MIN_WIDTH
        val panelWidth = if (maxWidth >= 1120.dp) 360.dp else 320.dp
        val inset by animateDpAsState(
            targetValue = if (wide && panelShown) panelWidth else 0.dp,
            animationSpec = tween(260),
            label = "questionPanelInset"
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = inset)
        ) {
            content(wide)
        }
        AnimatedVisibility(
            visible = wide && panelShown,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(260)) { width -> width } + fadeIn(tween(180)),
            exit = slideOutHorizontally(tween(220)) { width -> width } + fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .width(panelWidth)
                    .fillMaxHeight()
            ) {
                panel()
            }
        }
    }
}

/** 宽屏停靠题目面板的外壳：右侧停靠区域背景、左侧分隔线、状态栏/导航栏安全边距。 */
@Composable
fun QuestionPanelDockSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MochiTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceContainerLowest)
            .drawBehind {
                drawLine(
                    color = colors.outline.copy(alpha = 0.6f),
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
        content = content
    )
}
