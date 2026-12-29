package com.dsh.junli.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.dsh.junli.data.Question
import com.dsh.junli.data.QuizMode
import com.dsh.junli.data.QuizSave
import com.dsh.junli.ui.QuizViewModel
import com.dsh.junli.ui.components.Icon
import com.dsh.junli.ui.title
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.ios.LocalIosPalette
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/** 已完成答题的只读回顾：展示每题、作答与正确答案，不提供选择/提交/修改入口。 */
@Composable
fun ReviewScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val palette = LocalIosPalette.current
    val save = viewModel.reviewSave
    val questions = viewModel.reviewQuestions
    val question = viewModel.reviewQuestion

    BackHandler { viewModel.closeReview() }

    if (save == null || question == null || questions.isEmpty()) {
        Text(
            text = "题目加载失败",
            style = styles.body,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(24.dp)
        )
        return
    }

    val isExam = save.mode == QuizMode.EXAM
    val total = questions.size
    val index = viewModel.reviewIndex.coerceIn(0, total - 1)
    val selected = viewModel.reviewSelected
    val counted = selected.isNotEmpty() && (isExam || question.id in save.submittedIds)
    val correct = counted && selected == question.answers
    val progress = total.takeIf { it > 0 }?.let { (index + 1).toFloat() / it } ?: 0f
    val scrollState = rememberScrollState()
    val sheetState = rememberMochiSheetState(
        detents = listOf(MochiSheetDetent.Large),
        initial = MochiSheetDetent.Large
    )

    WideQuestionLayout(
        panelShown = viewModel.dockPanelShown,
        panel = {
            QuestionPanelDockSurface {
                ReviewPanelContent(
                    questions = questions,
                    save = save,
                    currentIndex = index,
                    visible = viewModel.dockPanelShown,
                    followCurrent = true,
                    closeOnJump = false,
                    onJump = { viewModel.reviewJumpTo(it) },
                    onDismiss = { viewModel.updateDockPanelShown(false) }
                )
            }
        }
    ) { wide ->
        LaunchedEffect(wide) { if (wide) sheetState.hide() }
        Box(modifier = Modifier.fillMaxSize()) {
        MochiCompactTitleScaffold(
            title = if (isExam) "考试回顾" else "题目回顾",
            subtitle = "第 ${index + 1} 题 / 共 $total 题 · 只读",
            scrollState = scrollState,
            modifier = Modifier.mochiVelocityBlur(scrollState),
            navigationIcon = { MochiBackButton(onClick = { viewModel.closeReview() }) },
            actions = {
                MochiBarButton(
                    text = "题目",
                    onClick = {
                        if (wide) viewModel.updateDockPanelShown(!viewModel.dockPanelShown)
                        else sheetState.show()
                    }
                )
            }
        ) {
            MochiProgressBar(
                progress = progress,
                modifier = Modifier.fillMaxWidth(),
                height = 6.dp
            )

            Text(
                text = "交卷后的只读回顾，不能修改答案。",
                style = styles.footnote,
                color = colors.onSurfaceVariant
            )

            Text(
                text = question.stem,
                style = styles.titleMedium,
                color = colors.onSurface
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                question.options.forEachIndexed { optionIndex, optionText ->
                    val isCorrect = optionIndex in question.answers
                    val isChosen = counted && optionIndex in selected
                    val wrong = isChosen && !isCorrect
                    val container = when {
                        isCorrect -> palette.green.copy(alpha = 0.16f)
                        wrong -> colors.error.copy(alpha = 0.14f)
                        else -> colors.surfaceContainerLow
                    }
                    val labelBackground = when {
                        isCorrect -> palette.green
                        wrong -> colors.error
                        else -> colors.surfaceContainerHighest
                    }
                    val labelColor = when {
                        isCorrect || wrong -> Color.White
                        else -> colors.onSurfaceVariant
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MochiTheme.shapes.large)
                            .background(container)
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(labelBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ('A' + optionIndex).toString(),
                                style = styles.footnote,
                                color = labelColor
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = optionText,
                            style = styles.body,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (isCorrect) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "正确答案",
                                tint = palette.green,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(22.dp)
                            )
                        } else if (wrong) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "你的错误选择",
                                tint = colors.error,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(22.dp)
                            )
                        }
                    }
                }
            }

            MochiListSection {
                Column(modifier = Modifier.padding(16.dp)) {
                    val accent = when {
                        !counted -> colors.onSurfaceVariant
                        correct -> palette.green
                        else -> colors.error
                    }
                    Text(
                        text = when {
                            !counted -> "未作答"
                            correct -> "回答正确"
                            else -> "回答错误"
                        },
                        style = styles.titleMedium,
                        color = accent
                    )
                    Text(
                        text = "正确答案：${answerText(question.answers)}",
                        style = styles.body,
                        color = colors.onSurface,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Text(
                        text = if (counted) "你的答案：${answerText(selected)}" else "你的答案：未作答",
                        style = styles.body,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(76.dp))
        }

        MochiSurface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            shape = MochiTheme.shapes.extraLarge,
            color = colors.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MochiButton(
                    onClick = { viewModel.reviewPrevious() },
                    enabled = index > 0,
                    style = MochiButtonStyle.Glass,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("上一题")
                }
                MochiButton(
                    onClick = { viewModel.reviewNext() },
                    enabled = index < total - 1,
                    style = MochiButtonStyle.ProminentGlass,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("下一题")
                }
            }
        }
    }
    }

    MochiSheet(
        state = sheetState,
        onDismiss = { }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 24.dp)
        ) {
            ReviewPanelContent(
                questions = questions,
                save = save,
                currentIndex = index,
                visible = sheetState.isVisible,
                followCurrent = false,
                closeOnJump = true,
                onJump = { viewModel.reviewJumpTo(it) },
                onDismiss = { sheetState.hide() }
            )
        }
    }
}

private fun answerText(indices: Set<Int>): String =
    indices.sorted().joinToString("、") { ('A' + it).toString() }

@Composable
private fun ColumnScope.ReviewPanelContent(
    questions: List<Question>,
    save: QuizSave,
    currentIndex: Int,
    visible: Boolean,
    followCurrent: Boolean,
    closeOnJump: Boolean,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val palette = LocalIosPalette.current
    val isExam = save.mode == QuizMode.EXAM
    val gridState: LazyGridState = rememberLazyGridState()

    LaunchedEffect(visible, currentIndex) {
        if (!visible || questions.isEmpty()) return@LaunchedEffect
        val target = currentIndex.coerceIn(0, questions.lastIndex)
        val info = gridState.layoutInfo.visibleItemsInfo
        when {
            info.isEmpty() || info.none { it.index == target } ->
                if (followCurrent && info.isNotEmpty()) gridState.animateScrollToItem(target)
                else gridState.scrollToItem(target)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "题目面板",
            style = styles.titleLarge,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        MochiButton(
            onClick = onDismiss,
            style = MochiButtonStyle.Glass,
            minHeight = 36.dp,
            contentPadding = PaddingValues(horizontal = 14.dp)
        ) {
            Text("关闭")
        }
    }

    Text(
        text = "绿对 · 红错 · 灰未答 · 金圈当前（只读回顾）",
        style = styles.footnote,
        color = colors.onSurfaceVariant
    )

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(5),
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentPadding = PaddingValues(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(questions, key = { _, question -> question.id }) { idx, question ->
            val chosen = save.answers[question.id].orEmpty()
            val counted = chosen.isNotEmpty() && (isExam || question.id in save.submittedIds)
            val correct = counted && chosen == question.answers
            val isCurrent = idx == currentIndex
            val background = when {
                correct -> palette.green
                counted -> colors.error
                else -> colors.surfaceContainerHighest
            }
            val foreground = if (correct || counted) Color.White else colors.onSurfaceVariant
            Box(
                modifier = Modifier
                    .height(58.dp)
                    .clip(MochiTheme.shapes.medium)
                    .background(background)
                    .then(
                        if (isCurrent) {
                            Modifier.border(2.dp, colors.secondary, MochiTheme.shapes.medium)
                        } else {
                            Modifier
                        }
                    )
                    .clickable {
                        onJump(idx)
                        if (closeOnJump) onDismiss()
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${idx + 1}",
                        style = styles.footnote,
                        color = foreground
                    )
                    Text(
                        text = when {
                            !counted -> "未答"
                            correct -> "对"
                            else -> "错"
                        },
                        style = styles.footnote,
                        color = foreground.copy(alpha = 0.82f)
                    )
                }
            }
        }
    }
}
