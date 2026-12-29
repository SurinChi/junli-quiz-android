package com.dsh.junli.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dsh.junli.data.Question
import com.dsh.junli.data.QuizSave
import com.dsh.junli.ui.QuizViewModel
import com.dsh.junli.ui.displayName
import com.dsh.junli.ui.subtitle
import com.dsh.junli.ui.title
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun SearchScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(SearchFilter.ALL.name) }
    var detailTitle by remember { mutableStateOf<String?>(null) }
    var detailMessage by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()
    BackHandler { viewModel.closeSearch() }

    MochiCompactTitleScaffold(
        title = "搜索",
        navigationIcon = { MochiBackButton(onClick = { viewModel.closeSearch() }) },
        scrollState = scrollState,
        modifier = Modifier.mochiVelocityBlur(scrollState)
    ) {
        MochiTextField(
            value = query,
            onValueChange = { query = it.take(40) },
            placeholder = "搜索题目、答案、存档、知识点、名词",
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            clearButton = true,
            maxLength = 40
        )

        val text = query.trim()
        if (text.isEmpty()) {
            MochiEmptyState(
                title = "输入关键词搜索",
                message = "可以搜索题目、答案、存档、知识点和名词。"
            )
        } else {
            val questions = viewModel.searchQuestions(text)
            val knowledgePoints = viewModel.searchKnowledgePoints(text)
            val terms = viewModel.searchTerms(text)
            val quizSaves = viewModel.searchQuizSaves(text)
            val knowledgeSaves = viewModel.searchKnowledgeSaves(text)
            val termSaves = viewModel.searchTermSaves(text)
            val total = questions.size + knowledgePoints.size + terms.size +
                quizSaves.size + knowledgeSaves.size + termSaves.size
            if (total == 0) {
                MochiEmptyState(
                    title = "没有找到相关内容",
                    message = "换个关键词试试。"
                )
            } else {
                val category = runCatching { SearchFilter.valueOf(filterName) }.getOrDefault(SearchFilter.ALL)
                val counts = mapOf(
                    SearchFilter.ALL to total,
                    SearchFilter.QUESTIONS to questions.size,
                    SearchFilter.QUIZ to quizSaves.size,
                    SearchFilter.KNOWLEDGE to knowledgePoints.size + knowledgeSaves.size,
                    SearchFilter.TERMS to terms.size + termSaves.size
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchFilter.values().forEach { option ->
                        MochiChip(
                            label = "${option.label} ${counts[option] ?: 0}",
                            selected = category == option,
                            onClick = { filterName = option.name },
                            showCheck = true
                        )
                    }
                }

                var shown = 0
                if (category == SearchFilter.ALL || category == SearchFilter.QUESTIONS) {
                    if (questions.isNotEmpty()) {
                        shown += 1
                        MochiListSection(
                            header = "题目 · ${questions.size}${if (questions.size >= 40) "+" else ""}",
                            footer = if (questions.size >= 40) "结果较多，仅显示前 40 条。" else null
                        ) {
                            questions.forEach { question ->
                                MochiListRow(
                                    title = question.stem,
                                    value = "答案 ${answerLetters(question)}",
                                    chevron = true,
                                    onClick = {
                                        detailTitle = "题目"
                                        detailMessage = buildQuestionMessage(question)
                                    }
                                )
                            }
                        }
                    }
                }
                if (category == SearchFilter.ALL || category == SearchFilter.QUIZ) {
                    if (quizSaves.isNotEmpty()) {
                        shown += 1
                        MochiListSection(header = "刷题存档 · ${quizSaves.size}") {
                            quizSaves.forEach { save ->
                                QuizSaveSearchRow(viewModel, save)
                            }
                        }
                    }
                }
                if (category == SearchFilter.ALL || category == SearchFilter.KNOWLEDGE) {
                    if (knowledgePoints.isNotEmpty()) {
                        shown += 1
                        MochiListSection(
                            header = "知识点 · ${knowledgePoints.size}${if (knowledgePoints.size >= 40) "+" else ""}",
                            footer = if (knowledgePoints.size >= 40) "结果较多，仅显示前 40 条。" else null
                        ) {
                            knowledgePoints.forEach { point ->
                                MochiListRow(
                                    title = searchSnippet(point.content),
                                    subtitle = "${point.chapter} · 第 ${point.index} 条",
                                    chevron = true,
                                    onClick = {
                                        detailTitle = "知识点"
                                        detailMessage = "${point.chapter} · 第 ${point.index} 条\n\n${point.content}"
                                    }
                                )
                            }
                        }
                    }
                    if (knowledgeSaves.isNotEmpty()) {
                        shown += 1
                        MochiListSection(header = "知识点存档 · ${knowledgeSaves.size}") {
                            knowledgeSaves.forEach { save ->
                                MochiListRow(
                                    title = save.displayName(),
                                    value = "${viewModel.knowledgeSaveMasteredCount(save)}/${viewModel.totalKnowledge}",
                                    chevron = true,
                                    onClick = { viewModel.openKnowledgeSave(save.id) }
                                )
                            }
                        }
                    }
                }
                if (category == SearchFilter.ALL || category == SearchFilter.TERMS) {
                    if (terms.isNotEmpty()) {
                        shown += 1
                        MochiListSection(
                            header = "名词解释 · ${terms.size}${if (terms.size >= 40) "+" else ""}",
                            footer = if (terms.size >= 40) "结果较多，仅显示前 40 条。" else null
                        ) {
                            terms.forEach { term ->
                                MochiListRow(
                                    title = term.term,
                                    subtitle = searchSnippet(term.definition),
                                    chevron = true,
                                    onClick = {
                                        detailTitle = "名词"
                                        detailMessage = "${term.term}\n\n${term.definition}"
                                    }
                                )
                            }
                        }
                    }
                    if (termSaves.isNotEmpty()) {
                        shown += 1
                        MochiListSection(header = "名词存档 · ${termSaves.size}") {
                            termSaves.forEach { save ->
                                MochiListRow(
                                    title = save.displayName(),
                                    value = "${viewModel.termSaveSeenCount(save)}/${viewModel.totalTerms}",
                                    chevron = true,
                                    onClick = { viewModel.openTermSave(save.id) }
                                )
                            }
                        }
                    }
                }
                if (shown == 0) {
                    MochiEmptyState(
                        title = "没有找到相关内容",
                        message = "换个关键词或切换分类试试。"
                    )
                }
            }
        }
    }

    val title = detailTitle
    if (title != null) {
        MochiDialog(
            visible = true,
            onDismissRequest = { detailTitle = null },
            title = title,
            message = detailMessage,
            actions = persistentListOf(
                MochiDialogAction(label = "关闭", role = MochiDialogActionRole.Cancel)
            )
        )
    }
}

private fun buildQuestionMessage(question: Question): String = buildString {
    append(question.stem)
    append("\n\n")
    question.options.forEachIndexed { index, option ->
        append(('A' + index).toString())
        append(". ")
        append(option)
        append('\n')
    }
    append("\n正确答案：")
    append(answerLetters(question))
}

private fun searchSnippet(text: String, max: Int = 42): String =
    if (text.length <= max) text else text.take(max) + "…"

@Composable
private fun QuizSaveSearchRow(viewModel: QuizViewModel, save: QuizSave) {
    val colors = MochiTheme.colorScheme
    MochiListRow(
        title = save.displayName(),
        value = save.mode.title(),
        trailing = if (save.pinned) {
            {
                Text(
                    text = "置顶",
                    style = MochiTheme.textStyles.footnote,
                    color = colors.primary
                )
            }
        } else null,
        chevron = true,
        onClick = { viewModel.openQuizSave(save.id) }
    )
}

private fun answerLetters(question: Question): String =
    question.answers.sorted().joinToString("、") { ('A' + it).toString() }

private enum class SearchFilter(val label: String) {
    ALL("全部"),
    QUESTIONS("题目"),
    QUIZ("刷题"),
    KNOWLEDGE("知识点"),
    TERMS("名词")
}
