package com.dsh.junli.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dsh.junli.data.KnowledgeSave
import com.dsh.junli.ui.QuizViewModel
import com.dsh.junli.ui.components.Icon
import com.dsh.junli.ui.components.RenameSaveDialog
import com.dsh.junli.ui.displayName
import com.dsh.junli.ui.formatDuration
import com.dsh.junli.ui.formatSaveTime
import com.dsh.junli.ui.saveProgressBar
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiBarIconButton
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
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun KnowledgeListScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val saves = viewModel.knowledgeSaves
    var renaming by remember { mutableStateOf<KnowledgeSave?>(null) }
    val scrollState = rememberScrollState()

    MochiLargeTitleScaffold(
        title = "知识点速记",
        scrollState = scrollState,
        modifier = Modifier.mochiVelocityBlur(scrollState),
        navigationIcon = {
            MochiBarIconButton(onClick = { viewModel.openSearch() }) {
                Icon(Icons.Filled.Search, contentDescription = "搜索", tint = colors.onSurface)
            }
        },
        actions = {
            MochiBarIconButton(onClick = { viewModel.openDrawer() }) {
                Icon(Icons.Filled.Menu, contentDescription = "菜单", tint = colors.onSurface)
            }
        }
    ) {
        MochiButton(
            onClick = { viewModel.startNewKnowledgeSave() },
            style = MochiButtonStyle.ProminentGlass,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("新速记")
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
                                onClick = { viewModel.deleteKnowledgeSave(save.id) }
                            ),
                            MochiSwipeAction(
                                label = if (save.pinned) "取消置顶" else "置顶",
                                color = colors.primary,
                                onClick = { viewModel.togglePinKnowledgeSave(save.id) }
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
                                    1 -> viewModel.togglePinKnowledgeSave(save.id)
                                    else -> viewModel.deleteKnowledgeSave(save.id)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            KnowledgeSaveRow(
                                viewModel = viewModel,
                                save = save,
                                onClick = { viewModel.openKnowledgeSave(save.id) },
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
            onConfirm = { name -> viewModel.renameKnowledgeSave(target.id, name) }
        )
    }
}

@Composable
private fun KnowledgeSaveRow(
    viewModel: QuizViewModel,
    save: KnowledgeSave,
    onClick: () -> Unit,
    onRename: () -> Unit
) {
    val colors = MochiTheme.colorScheme
    val mastered = viewModel.knowledgeSaveMasteredCount(save)
    val total = viewModel.totalKnowledge
    val completed = mastered >= total && total > 0
    val meta = buildList {
        if (viewModel.saveCardShowTime) add("用时 ${formatDuration(save.timeSpentMillis)}")
        if (viewModel.saveCardShowStatus) add(if (completed) "已完成" else "进行中")
    }.joinToString(" · ")
    val progress = if (total > 0) mastered.toFloat() / total else 0f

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
