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
                    title = "1. 平板 / 折叠屏宽屏布局",
                    note = "平板、折叠屏和横屏窗口下，一级页面自动使用侧边栏导航；列表、设置与表单限制在居中的阅读宽度，练习模式的四种入口排成两列。"
                )
                AnnouncementItem(
                    title = "2. 题目面板宽屏停靠",
                    note = "可用宽度 ≥768dp 时，答题页和回顾页的题目面板停在右侧，不再弹底部面板；点顶栏「题目」或面板「关闭」可收起/重开，切题时面板自动跟随。窄屏仍使用底部面板。"
                )
                AnnouncementItem(
                    title = "3. 旋转与折叠自适应",
                    note = "解除竖屏锁定；旋转屏幕、展开折叠屏或调整窗口大小时，布局会随宽度切换，答题进度和题目面板停靠偏好都会保留。"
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
