package com.dsh.junli.ui.screens

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dsh.junli.data.QuizMode
import com.dsh.junli.ui.QuizViewModel
import com.dsh.junli.ui.components.Icon
import com.dsh.junli.ui.subtitle
import com.dsh.junli.ui.title
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun PracticeScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val modes = listOf(QuizMode.SEQUENTIAL, QuizMode.RANDOM, QuizMode.WRONG, QuizMode.EXAM)
    val scrollState = rememberScrollState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= 700.dp
        MochiLargeTitleScaffold(
            title = "刷题",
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
            MochiListSection(header = "练习模式") {
                if (wide) {
                    // 阔屏下与旧网页版一致：四种模式排成两列，避免列表行过长。
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            ModeRow(viewModel, QuizMode.SEQUENTIAL)
                            ModeRow(viewModel, QuizMode.RANDOM)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            ModeRow(viewModel, QuizMode.WRONG)
                            ModeRow(viewModel, QuizMode.EXAM)
                        }
                    }
                } else {
                    modes.forEach { mode -> ModeRow(viewModel, mode) }
                }
            }
        }
    }
}

@Composable
private fun ModeRow(viewModel: QuizViewModel, mode: QuizMode) {
    val colors = MochiTheme.colorScheme
    val count = viewModel.quizSaves.count { it.mode == mode }
    val icon = when (mode) {
        QuizMode.SEQUENTIAL -> Icons.Filled.PlayArrow
        QuizMode.RANDOM -> Icons.Filled.Refresh
        QuizMode.WRONG -> Icons.Filled.Warning
        QuizMode.EXAM -> Icons.Filled.DateRange
    }
    MochiListRow(
        title = mode.title(),
        value = "$count",
        leading = { Icon(icon, contentDescription = null, tint = colors.primary) },
        chevron = true,
        onClick = { viewModel.openModeSaves(mode) }
    )
}
