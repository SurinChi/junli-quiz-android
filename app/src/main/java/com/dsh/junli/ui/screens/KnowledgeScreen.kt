package com.dsh.junli.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dsh.junli.ui.QuizViewModel
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun KnowledgeScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val point = viewModel.currentKnowledge
    val progress = if (viewModel.totalKnowledge == 0) {
        0f
    } else {
        viewModel.knowledgeMasteredCount.toFloat() / viewModel.totalKnowledge
    }
    val scrollState = rememberScrollState()

    BackHandler { viewModel.backToKnowledgeList() }

    MochiCompactTitleScaffold(
        title = "知识点速记",
        subtitle = "已记 ${viewModel.knowledgeMasteredCount} / ${viewModel.totalKnowledge} 条",
        navigationIcon = { MochiBackButton(onClick = { viewModel.backToKnowledgeList() }) },
        scrollState = scrollState,
        modifier = Modifier.mochiVelocityBlur(scrollState)
    ) {
        MochiProgressBar(
            progress = progress,
            modifier = Modifier.fillMaxWidth(),
            height = 8.dp
        )

        if (point == null) {
            MochiEmptyState(
                title = "全部记住了",
                message = "已记 ${viewModel.totalKnowledge} 条。",
                action = {
                    MochiButton(onClick = { viewModel.backToKnowledgeList() }) {
                        Text("返回列表")
                    }
                }
            )
        } else {
            Text(
                text = "${point.chapter} · 第 ${point.index} 条",
                style = styles.footnote,
                color = colors.primary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            MochiListSection {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = point.content,
                        style = styles.body.copy(lineHeight = 28.sp),
                        color = colors.onSurface
                    )
                }
            }

            MochiButton(
                onClick = { viewModel.markKnowledgeMastered() },
                style = MochiButtonStyle.ProminentGlass,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("已记住")
            }

            MochiButton(
                onClick = { viewModel.skipKnowledge() },
                style = MochiButtonStyle.Glass,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("跳过")
            }

        }
    }
}
