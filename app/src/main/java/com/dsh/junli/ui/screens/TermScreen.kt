package com.dsh.junli.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
fun TermScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val term = viewModel.currentTerm
    val total = viewModel.totalTerms
    val seen = viewModel.termSeenIds.size
    val progress = if (total == 0) 0f else seen.toFloat() / total
    val complete = viewModel.termRoundComplete
    var revealed by remember(viewModel.termCurrentId) { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    BackHandler { viewModel.backToTermList() }

    MochiCompactTitleScaffold(
        title = "名词解释",
        subtitle = if (complete) {
            "第 ${viewModel.termRounds + 1} 轮 · 本轮已完成"
        } else {
            "第 ${viewModel.termRounds + 1} 轮 · 本轮已看 $seen / $total"
        },
        navigationIcon = { MochiBackButton(onClick = { viewModel.backToTermList() }) },
        scrollState = scrollState,
        modifier = Modifier.mochiVelocityBlur(scrollState)
    ) {
        MochiProgressBar(
            progress = progress,
            modifier = Modifier.fillMaxWidth(),
            height = 8.dp
        )

        if (term == null) {
            MochiEmptyState(title = if (total == 0) "暂无名词解释" else "正在准备下一轮…")
        } else {
            MochiListSection {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "名词",
                        style = styles.footnote,
                        color = colors.primary
                    )
                    Text(
                        text = term.term,
                        style = styles.titleLarge,
                        color = colors.onSurface,
                        modifier = Modifier.padding(top = 8.dp)
                    )

                    if (!revealed) {
                        MochiButton(
                            onClick = { revealed = true },
                            style = MochiButtonStyle.ProminentGlass,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp)
                        ) {
                            Text("显示解释")
                        }
                    } else {
                        Text(
                            text = "解释",
                            style = styles.footnote,
                            color = colors.primary,
                            modifier = Modifier.padding(top = 20.dp)
                        )
                        Text(
                            text = term.definition,
                            style = styles.body.copy(lineHeight = 28.sp),
                            color = colors.onSurface,
                            modifier = Modifier.padding(top = 8.dp)
                        )

                        if (complete) {
                            Text(
                                text = "本轮已看完",
                                style = styles.subhead,
                                color = colors.primary,
                                modifier = Modifier.padding(top = 20.dp)
                            )
                            MochiButton(
                                onClick = { viewModel.startNewTermRound() },
                                style = MochiButtonStyle.ProminentGlass,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp)
                            ) {
                                Text("开始新一轮")
                            }
                        } else {
                            MochiButton(
                                onClick = { viewModel.nextTerm() },
                                style = MochiButtonStyle.ProminentGlass,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 20.dp)
                            ) {
                                Text("下一个")
                            }
                        }
                    }
                }
            }

        }
    }
}
