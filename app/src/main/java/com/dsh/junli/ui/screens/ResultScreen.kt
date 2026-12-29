package com.dsh.junli.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dsh.junli.data.QuizMode
import com.dsh.junli.ui.QuizViewModel
import com.dsh.junli.ui.title
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.ios.LocalIosPalette
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import kotlin.math.roundToInt

@Composable
fun ResultScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val palette = LocalIosPalette.current
    BackHandler { viewModel.backToModeSaves() }

    val total = viewModel.resultTotal
    val correct = viewModel.correctCount
    val accuracy = if (total == 0) 0f else correct.toFloat() / total
    val percent = (accuracy * 100).roundToInt()
    val accent = when {
        percent >= 80 -> palette.green
        percent >= 60 -> palette.orange
        else -> palette.red
    }
    val message = when {
        viewModel.mode == QuizMode.WRONG && viewModel.wrongCount == 0 -> "错题已清空"
        percent >= 90 -> "很稳"
        percent >= 75 -> "不错"
        percent >= 60 -> "已上手"
        else -> "把错题吃透"
    }
    val detail = if (total == 0) {
        "没有题目"
    } else {
        "答对 $correct · 答错或未答 ${total - correct}"
    }
    val canRetry = viewModel.mode != QuizMode.WRONG || viewModel.wrongCount > 0
    val scrollState = rememberScrollState()

    MochiCompactTitleScaffold(
        title = if (viewModel.mode == QuizMode.EXAM) "考试结束" else "练习完成",
        subtitle = if (viewModel.autoSubmitted) "时间到，已自动收卷" else (viewModel.mode?.title() ?: "练习"),
        scrollState = scrollState,
        modifier = Modifier.mochiVelocityBlur(scrollState)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MochiProgressRing(
                progress = accuracy,
                size = 212.dp,
                strokeWidth = 12.dp,
                color = accent
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$correct",
                        style = styles.displayLarge,
                        color = colors.onSurface
                    )
                    Text(
                        text = "答对 / $total",
                        style = styles.footnote,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }

        Text(
            text = message,
            style = styles.titleLarge.copy(textAlign = TextAlign.Center),
            color = colors.onSurface,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = detail,
            style = styles.subhead.copy(textAlign = TextAlign.Center),
            color = colors.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        MochiListSection {
            MochiListRow(title = "正确率", value = "$percent%")
            MochiListRow(title = "答对", value = "$correct 题")
            MochiListRow(title = "错题本", value = "${viewModel.wrongCount} 题")
        }

        if (viewModel.canReviewResult) {
            MochiButton(
                onClick = { viewModel.openReview() },
                style = MochiButtonStyle.Glass,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (viewModel.mode == QuizMode.EXAM) "查看题目与答案" else "回顾本组题目")
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MochiButton(
                onClick = { viewModel.retry() },
                enabled = canRetry,
                style = MochiButtonStyle.ProminentGlass,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (!canRetry) "错题已清空" else if (viewModel.mode == QuizMode.EXAM) "再考一次" else "再来一轮"
                )
            }
            MochiButton(
                onClick = { viewModel.backToModeSaves() },
                style = MochiButtonStyle.Glass,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("返回存档列表")
            }
        }

    }
}
