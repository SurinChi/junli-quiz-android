package com.dsh.junli.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dsh.junli.data.QuizMode
import com.dsh.junli.data.QuizSave
import com.dsh.junli.ui.QuizViewModel
import com.dsh.junli.ui.components.Icon
import com.dsh.junli.ui.components.RenameSaveDialog
import com.dsh.junli.ui.displayName
import com.dsh.junli.ui.formatDuration
import com.dsh.junli.ui.formatSaveTime
import com.dsh.junli.ui.saveProgressBar
import com.dsh.junli.ui.subtitle
import com.dsh.junli.ui.title
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun ModeSavesScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val mode = viewModel.selectedMode
    BackHandler { viewModel.backToPractice() }

    if (mode == null) {
        MochiEmptyState(title = "没有选择练习模式")
        return
    }

    val saves = viewModel.quizSaves.filter { it.mode == mode }
    val wrongBlocked = mode == QuizMode.WRONG && viewModel.wrongCount == 0
    var renaming by remember { mutableStateOf<QuizSave?>(null) }
    val scrollState = rememberScrollState()
    MochiCompactTitleScaffold(
        title = mode.title(),
        subtitle = mode.subtitle(),
        scrollState = scrollState,
        modifier = Modifier.mochiVelocityBlur(scrollState),
        navigationIcon = { MochiBackButton(onClick = { viewModel.backToPractice() }) }
    ) {
        MochiButton(
            onClick = { viewModel.startNewQuizSave(mode) },
            enabled = !wrongBlocked,
            style = MochiButtonStyle.ProminentGlass,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    wrongBlocked -> "暂无历史错题"
                    mode == QuizMode.EXAM -> "新考试"
                    else -> "新练习"
                }
            )
        }

        if (saves.isEmpty()) {
            MochiEmptyState(title = "还没有存档")
        } else {
            MochiListSection(header = "存档") {
                saves.forEach { save ->
                    MochiSwipeRow(
                        actions = listOf(
                            MochiSwipeAction(
                                label = "删除",
                                color = colors.error,
                                onClick = { viewModel.deleteQuizSave(save.id) }
                            ),
                            MochiSwipeAction(
                                label = if (save.pinned) "取消置顶" else "置顶",
                                color = colors.primary,
                                onClick = { viewModel.togglePinQuizSave(save.id) }
                            )
                        ),
                        fullSwipe = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MochiContextMenu(
                            items = listOf(
                                MochiItem(label = "重命名"),
                                MochiItem(label = if (save.pinned) "取消置顶" else "置顶"),
                                MochiItem(label = "删除", destructive = true)
                            ),
                            onItemClick = { index ->
                                when (index) {
                                    0 -> renaming = save
                                    1 -> viewModel.togglePinQuizSave(save.id)
                                    else -> viewModel.deleteQuizSave(save.id)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            QuizSaveRow(
                                viewModel = viewModel,
                                save = save,
                                onClick = { viewModel.openQuizSave(save.id) },
                                onRename = { renaming = save }
                            )
                        }
                    }
                }
            }
        }
    }
    renaming?.let { target ->
        RenameSaveDialog(
            initialName = target.name,
            onDismiss = { renaming = null },
            onConfirm = { name -> viewModel.renameQuizSave(target.id, name) }
        )
    }
}

@Composable
private fun QuizSaveRow(
    viewModel: QuizViewModel,
    save: QuizSave,
    onClick: () -> Unit,
    onRename: () -> Unit
) {
    val colors = MochiTheme.colorScheme
    val total = viewModel.quizSaveTotal(save)
    val answered = viewModel.quizSaveAnsweredCount(save)
    val correct = viewModel.quizSaveCorrectCount(save)
    val accuracy = if (answered > 0 && (save.mode != QuizMode.EXAM || save.completed)) {
        correct * 100 / answered
    } else {
        null
    }
    val expired = save.mode == QuizMode.EXAM && !save.completed &&
        (save.deadlineEpochMs ?: Long.MAX_VALUE) <= System.currentTimeMillis()
    val status = when {
        save.completed -> "已完成"
        expired -> "已超时"
        else -> "进行中"
    }
    val metaItems = buildList {
        if (viewModel.saveCardShowAccuracy && accuracy != null) add("正确率 $accuracy%" to "$accuracy%")
        if (viewModel.saveCardShowTime) add("用时 ${formatDuration(save.timeSpentMillis)}" to formatDuration(save.timeSpentMillis))
        if (viewModel.saveCardShowStatus) add(status to status)
    }
    // 只开一项时带上文字标签；同时开启多项时用紧凑格式，避免标题和数值都被截断。
    val meta = if (metaItems.size == 1) metaItems[0].first else metaItems.joinToString(" · ") { it.second }
    val progress = if (total > 0) answered.toFloat() / total else 0f

    MochiListRow(
        title = save.displayName(),
        value = meta.ifEmpty { null },
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (save.pinned) {
                    Text(
                        text = "置顶",
                        style = MochiTheme.textStyles.footnote,
                        color = colors.primary
                    )
                }
                MochiIconButton(
                    onClick = onRename,
                    style = MochiButtonStyle.Text,
                    size = 34.dp
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "重命名存档",
                        tint = colors.primary
                    )
                }
            }
        },
        chevron = true,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (viewModel.saveCardShowProgress) {
                    Modifier.saveProgressBar(
                        progress = progress,
                        color = colors.primary,
                        track = colors.primary.copy(alpha = 0.16f)
                    )
                } else {
                    Modifier
                }
            )
    )
}
