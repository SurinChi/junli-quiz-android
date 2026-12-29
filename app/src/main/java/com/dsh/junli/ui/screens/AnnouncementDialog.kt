package com.dsh.junli.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dsh.junli.ui.QuizViewModel
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

/** 版本更新后只弹一次的「重要更新」；新用户完成引导时直接标记当前版本已读。 */
@Composable
fun AnnouncementDialog(viewModel: QuizViewModel) {
    if (!viewModel.announcementVisible) return
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    MochiDialog(
        visible = true,
        onDismissRequest = { viewModel.dismissAnnouncement() },
        title = "重要更新",
        actions = persistentListOf(
            MochiDialogAction(
                label = "知道了",
                role = MochiDialogActionRole.Primary,
                onClick = { viewModel.dismissAnnouncement() }
            )
        ),
        content = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AnnouncementItem(
                    title = "1. 题库动态更新",
                    note = "启动时后台检查 Gitee 题库，下载完成后在下次启动替换并弹出公告；原有答题记录和存档会保留。可在 设置 → 题库 → 题库更新 选择「静默更新」或「永不更新」。"
                )
                AnnouncementItem(
                    title = "2. 全新应用图标",
                    note = "应用启用了全新的书本、金星与红花图标。"
                )
                AnnouncementItem(
                    title = "3. 首次使用引导",
                    note = "首次进入会分步介绍刷题模式、题目面板、速记与名词、搜索菜单和题库更新，可随时跳过。"
                )
                AnnouncementItem(
                    title = "4. GitHub 开源",
                    note = "反馈和题库勘误/新增改为跳转 GitHub Issues；抽屉菜单新增「项目地址」一栏。"
                )
            }
        }
    )
}

@Composable
private fun AnnouncementItem(title: String, note: String) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    Text(
        text = title,
        style = styles.titleMedium,
        color = colors.onSurface,
        modifier = Modifier.padding(top = 14.dp)
    )
    Text(
        text = note,
        style = styles.footnote,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
}
