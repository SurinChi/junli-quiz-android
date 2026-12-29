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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dsh.junli.data.Question
import com.dsh.junli.data.QuestionRecord
import com.dsh.junli.data.QuizMode
import com.dsh.junli.ui.QuizViewModel
import com.dsh.junli.ui.components.Icon
import com.dsh.junli.ui.formatRemaining
import com.dsh.junli.ui.label
import com.dsh.junli.ui.title
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiConfirmationDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.ios.LocalIosPalette
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun QuizScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val palette = LocalIosPalette.current
    val question = viewModel.currentQuestion
    val mode = viewModel.mode ?: QuizMode.SEQUENTIAL
    val isExam = mode == QuizMode.EXAM
    val total = viewModel.questions.size
    val selected: Set<Int> = viewModel.currentSelected
    val submitted = viewModel.currentSubmitted
    var showSubmitDialog by remember { mutableStateOf(false) }

    BackHandler { viewModel.backToModeSaves() }

    if (question == null) {
        Text(
            text = "题目加载失败",
            style = styles.body,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(24.dp)
        )
        return
    }

    val progress = if (total == 0) 0f else (viewModel.index + 1).toFloat() / total
    val lowTime = isExam && viewModel.examRemainingMillis <= 5 * 60 * 1_000L
    val sheetState = rememberMochiSheetState(
        detents = listOf(MochiSheetDetent.Large),
        initial = MochiSheetDetent.Large
    )
    val hasAnswer = selected.isNotEmpty()
    val isLast = viewModel.index >= viewModel.questions.lastIndex
    val scrollState = rememberScrollState()

    WideQuestionLayout(
        panelShown = viewModel.dockPanelShown,
        panel = {
            QuestionPanelDockSurface {
                QuestionPanelContent(
                    questions = viewModel.questions,
                    answers = viewModel.answers,
                    submittedIds = viewModel.submittedIds,
                    currentIndex = viewModel.index,
                    mode = mode,
                    visible = viewModel.dockPanelShown,
                    followCurrent = true,
                    closeOnJump = false,
                    onJump = { viewModel.jumpTo(it) },
                    onDismiss = { viewModel.updateDockPanelShown(false) }
                )
            }
        }
    ) { wide ->
        LaunchedEffect(wide) { if (wide) sheetState.hide() }
        Box(modifier = Modifier.fillMaxSize()) {
        MochiCompactTitleScaffold(
            title = mode.title(),
            subtitle = "第 ${viewModel.index + 1} 题 / 共 $total 题",
            scrollState = scrollState,
            modifier = Modifier.mochiVelocityBlur(scrollState),
            navigationIcon = { MochiBackButton(onClick = { viewModel.backToModeSaves() }) },
            actions = {
                if (isExam) {
                    Text(
                        text = formatRemaining(viewModel.examRemainingMillis),
                        style = styles.subhead,
                        color = if (lowTime) colors.error else colors.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
                MochiBarButton(
                    text = "题目",
                    onClick = {
                        if (wide) {
                            if (!viewModel.dockPanelShown) viewModel.pauseAutoAdvance()
                            viewModel.updateDockPanelShown(!viewModel.dockPanelShown)
                        } else {
                            viewModel.pauseAutoAdvance()
                            sheetState.show()
                        }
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
                text = question.stem,
                style = styles.titleMedium,
                color = colors.onSurface
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                question.options.forEachIndexed { optionIndex, optionText ->
                    OptionCard(
                        letter = ('A' + optionIndex).toString(),
                        text = optionText,
                        selected = !submitted && optionIndex in selected,
                        correct = !isExam && submitted && optionIndex in question.answers,
                        wrong = !isExam && submitted && optionIndex in selected && optionIndex !in question.answers,
                        enabled = isExam || !submitted,
                        onClick = { viewModel.selectAnswer(optionIndex) }
                    )
                }
            }

            if (!isExam && !submitted && viewModel.instantSubmit) {
                Text(
                    text = "已开启「取消二次确认」，选中答案即提交。",
                    style = styles.footnote,
                    color = colors.onSurfaceVariant
                )
            }

            if (submitted) {
                FeedbackCard(
                    question = question,
                    selected = selected,
                    autoAdvanceRemaining = viewModel.autoAdvanceRemaining,
                    isLast = isLast
                )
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
                    onClick = { viewModel.previous() },
                    enabled = viewModel.index > 0,
                    style = MochiButtonStyle.Glass,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("上一题")
                }

                when {
                    isExam -> {
                        MochiButton(
                            onClick = { viewModel.nextQuestion() },
                            enabled = !isLast,
                            style = MochiButtonStyle.Glass,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("下一题")
                        }
                        MochiButton(
                            onClick = { showSubmitDialog = true },
                            style = MochiButtonStyle.ProminentGlass,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1.15f)
                        ) {
                            Text("交卷")
                        }
                    }
                    !submitted -> {
                        MochiButton(
                            onClick = { viewModel.nextQuestion() },
                            enabled = !isLast,
                            style = MochiButtonStyle.Glass,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("下一题")
                        }
                        if (!viewModel.instantSubmit) {
                            MochiButton(
                                onClick = { viewModel.submitAnswer() },
                                enabled = hasAnswer,
                                style = MochiButtonStyle.ProminentGlass,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier.weight(1.15f)
                            ) {
                                Text("提交")
                            }
                        }
                    }
                    else -> {
                        MochiButton(
                            onClick = {
                                if (isLast) viewModel.finishPractice()
                                else viewModel.advanceAfterAnswer()
                            },
                            style = MochiButtonStyle.ProminentGlass,
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1.9f)
                        ) {
                            Text(if (isLast) "查看结果" else "下一题")
                        }
                    }
                }
            }
        }
    }
    }

    MochiSheet(
        state = sheetState,
        onDismiss = { viewModel.pauseAutoAdvance() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 24.dp)
        ) {
            QuestionPanelContent(
                questions = viewModel.questions,
                answers = viewModel.answers,
                submittedIds = viewModel.submittedIds,
                currentIndex = viewModel.index,
                mode = mode,
                visible = sheetState.isVisible,
                followCurrent = false,
                closeOnJump = true,
                onJump = { viewModel.jumpTo(it) },
                onDismiss = { sheetState.hide() }
            )
        }
    }

    if (showSubmitDialog) {
        val unanswered = total - viewModel.answers.size
        MochiConfirmationDialog(
            visible = true,
            onDismissRequest = { showSubmitDialog = false },
            title = "确定交卷？",
            message = if (unanswered > 0) {
                "还有 $unanswered 题未作答，交卷后将无法修改答案。"
            } else {
                "所有题目都已作答，交卷后将无法修改答案。"
            },
            actions = persistentListOf(
                MochiDialogAction(
                    label = "交卷",
                    role = MochiDialogActionRole.Destructive,
                    onClick = { viewModel.submitExam() }
                ),
                MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel)
            )
        )
    }
}

@Composable
private fun OptionCard(
    letter: String,
    text: String,
    selected: Boolean,
    correct: Boolean,
    wrong: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val palette = LocalIosPalette.current
    val glow = rememberMochiGlowState()
    val accent = when {
        correct -> palette.green
        wrong -> colors.error
        selected -> colors.primary
        else -> Color.Unspecified
    }
    val container = when {
        correct -> palette.green.copy(alpha = 0.16f)
        wrong -> colors.error.copy(alpha = 0.14f)
        selected -> colors.primary.copy(alpha = 0.14f)
        else -> colors.surfaceContainerLow
    }
    val labelBackground = when {
        correct -> palette.green
        wrong -> colors.error
        selected -> colors.primary
        else -> colors.surfaceContainerHighest
    }
    val labelColor = when {
        correct || wrong || selected -> Color.White
        else -> colors.onSurfaceVariant
    }

    MochiSurface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .mochiPressGlow(glow, MochiTheme.shapes.large),
        shape = MochiTheme.shapes.large,
        color = if (enabled) container else container.copy(alpha = 0.6f),
        contentColor = colors.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                    text = letter,
                    style = styles.footnote,
                    color = labelColor
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                style = styles.body,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (correct) {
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
                    contentDescription = "回答错误",
                    tint = colors.error,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun FeedbackCard(
    question: Question,
    selected: Set<Int>,
    autoAdvanceRemaining: Int,
    isLast: Boolean
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val palette = LocalIosPalette.current
    val correct = selected == question.answers
    val accent = if (correct) palette.green else colors.error
    val correctAnswerText = question.answers.sorted().joinToString("、") { ('A' + it).toString() }

    MochiListSection {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (correct) "✓" else "×",
                        style = styles.footnote,
                        color = Color.White
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (correct) "回答正确" else "回答错误",
                    style = styles.titleMedium,
                    color = accent
                )
            }

            if (!correct) {
                Text(
                    text = "正确答案：$correctAnswerText",
                    style = styles.body,
                    color = colors.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            if (autoAdvanceRemaining > 0) {
                Text(
                    text = if (isLast) {
                        "$autoAdvanceRemaining 秒后自动查看结果"
                    } else {
                        "$autoAdvanceRemaining 秒后自动下一题"
                    },
                    style = styles.footnote,
                    color = accent,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.QuestionPanelContent(
    questions: List<Question>,
    answers: Map<Int, Set<Int>>,
    submittedIds: Set<Int>,
    currentIndex: Int,
    mode: QuizMode,
    visible: Boolean,
    followCurrent: Boolean,
    closeOnJump: Boolean,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val isExam = mode == QuizMode.EXAM
    val gridState: LazyGridState = rememberLazyGridState()

    // 每次打开面板都定位到当前题；跳到别题后再打开也会重新定位。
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
        text = if (isExam) {
            "灰未答 · 蓝底已选 · 金圈当前"
        } else {
            "绿对 · 红错 · 灰未做 · 金圈当前"
        },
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
            val chosen = answers[question.id].orEmpty()
            val selected = chosen.isNotEmpty()
            val submitted = question.id in submittedIds
            val correct = submitted && chosen == question.answers
            val current = idx == currentIndex
            val glow = rememberMochiGlowState()
            val background = when {
                isExam -> if (selected) colors.primary.copy(alpha = 0.16f) else colors.surfaceContainerHighest
                submitted -> if (correct) LocalIosPalette.current.green else colors.error
                else -> colors.surfaceContainerHighest
            }
            val foreground = when {
                isExam -> if (selected) colors.primary else colors.onSurfaceVariant
                submitted -> Color.White
                else -> colors.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .height(58.dp)
                    .mochiPressGlow(glow, MochiTheme.shapes.medium)
                    .clip(MochiTheme.shapes.medium)
                    .background(background)
                    .then(
                        if (current) {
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
                            isExam -> if (selected) "已选" else "未答"
                            submitted -> if (correct) "对" else "错"
                            else -> "未做"
                        },
                        style = styles.footnote,
                        color = foreground.copy(alpha = 0.82f)
                    )
                }
            }
        }
    }
}
