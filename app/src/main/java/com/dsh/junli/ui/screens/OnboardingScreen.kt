package com.dsh.junli.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dsh.junli.ui.QuizViewModel
import com.dsh.junli.ui.components.Icon
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme

/** 首次启动引导的一页：欢迎页只用文字，功能页用标题 + 若干功能说明。 */
private data class GuidePage(
    val title: String,
    val subtitle: String,
    val items: List<Pair<String, String>> = emptyList()
)

private val guidePages = listOf(
    GuidePage(
        title = "欢迎使用军理刷题",
        subtitle = "刷题、速记、名词，一个本地学习工具。接下来用 5 步带你了解主要功能。"
    ),
    GuidePage(
        title = "刷题模式",
        subtitle = "四种模式，按你的节奏学。",
        items = listOf(
            "顺序练习" to "按题库顺序逐题练习，适合完整过一遍。",
            "随机 20 题" to "每次随机抽取 20 道单选题，快速自测。",
            "错题本" to "集中收录答错过的题目，反复巩固。",
            "模拟考试" to "100 题、30 分钟；交卷后可用只读回顾查看题目与答案。"
        )
    ),
    GuidePage(
        title = "答题与题目面板",
        subtitle = "答题时的小工具，都在这一页。",
        items = listOf(
            "按存档统计的答题面板" to "点右下角「题目」打开；绿色为答对、红色为答错、灰色为未做，点题号可直接跳转。",
            "自动下一题" to "在设置里开启答对后自动跳题并调整停留时间；也可以开启「取消二次确认」，选中答案即提交。",
            "错题与回顾" to "答错的题会进入错题本；交卷后可只读回顾每道题和你的作答。"
        )
    ),
    GuidePage(
        title = "速记与名词",
        subtitle = "知识点和名词，分开记更清楚。",
        items = listOf(
            "知识点速记" to "按章节逐条浏览知识点，标记「已记住」后记录进度，可随时继续。",
            "名词解释" to "逐条查看术语与释义；同轮内随机轮转、不重复。"
        )
    ),
    GuidePage(
        title = "搜索与菜单",
        subtitle = "找内容、调设置、迁移数据，都在这里。",
        items = listOf(
            "全站搜索" to "顶栏左侧搜索按钮：可按题目、答案、知识点、名词和存档搜索，结果可用分类 chips 筛选。",
            "右侧菜单" to "顶栏右侧菜单按钮：设置、题库勘误/新增、反馈、开源软件许可、用户协议、项目地址。",
            "数据迁移" to "设置 → 数据迁移：可导出/导入 JSON 备份；学习记录只保存在本机。"
        )
    ),
    GuidePage(
        title = "题库与更新",
        subtitle = "题库可以静默更新，也不会丢记录。",
        items = listOf(
            "题库静默更新" to "启动时后台检查 Gitee 题库，下载完成后在下次启动替换，并弹出公告说明更新内容。",
            "永不更新" to "在 设置 → 题库 → 题库更新 里选择「永不更新」，就不会检查和下载题库。",
            "答题记录保留" to "题库更新只替换题库文件，不删除原有答题记录和存档；新题库必须保留已有题号才会生效。",
            "应用更新" to "设置 → 更新 可以检查新版本，并选择启动时提醒或永不提醒。"
        )
    )
)

/**
 * 首次启动引导：0 页用户协议，1 页欢迎，之后 5 页分步介绍主要功能。
 * 每页右下角“>”进入下一步；途中可跳过；最后一页点击“开始使用”。
 */
@Composable
fun OnboardingScreen(viewModel: QuizViewModel) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    var page by rememberSaveable { mutableIntStateOf(0) }
    val scrollState = rememberScrollState()
    // page 0 是用户协议，page 1..guidePages.size 对应 guidePages[0..lastIndex]
    val lastPage = guidePages.size
    BackHandler(enabled = page > 0) { page -= 1 }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (page == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .mochiVelocityBlur(scrollState)
                    .verticalScroll(scrollState)
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(top = 28.dp, bottom = 112.dp)
            ) {
                Text(
                    text = "用户协议",
                    style = styles.largeTitle,
                    color = colors.onSurface
                )
                Text(
                    text = "开始使用前，请阅读并同意以下条款。",
                    style = styles.subhead,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Spacer(Modifier.height(20.dp))
                agreementSections.forEachIndexed { index, (heading, body) ->
                    Text(
                        text = heading,
                        style = styles.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = body,
                        style = styles.body.copy(lineHeight = 25.sp),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    if (index < agreementSections.lastIndex) Spacer(Modifier.height(16.dp))
                }
            }
        } else {
            val guide = guidePages[page - 1]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .mochiVelocityBlur(scrollState)
                    .verticalScroll(scrollState)
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(top = 28.dp, bottom = 132.dp)
            ) {
                Text(
                    text = if (page == 1) "首次使用引导" else "首次使用引导 · 第 ${page - 1} / ${lastPage - 1} 步",
                    style = styles.footnote,
                    color = colors.primary
                )
                Text(
                    text = guide.title,
                    style = styles.largeTitle,
                    color = colors.onSurface,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(
                    text = guide.subtitle,
                    style = styles.subhead,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
                if (page == 1) {
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = "1085 道单选题 · 416 条知识点 · 15 个名词",
                        style = styles.footnote,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = "没有账号，不需要登录；所有学习记录都保存在本机。",
                        style = styles.body,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                } else {
                    Spacer(Modifier.height(20.dp))
                    MochiListSection {
                        guide.items.forEach { (title, description) ->
                            MochiListRow(
                                title = title,
                                subtitle = description
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                GuideDots(page = page, lastPage = lastPage)
            }
        }

        if (page in 1 until lastPage) {
            MochiButton(
                onClick = { viewModel.acceptOnboarding() },
                style = MochiButtonStyle.Glass,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 24.dp, bottom = 24.dp),
            ) {
                Text("跳过引导")
            }
        }

        MochiIconButton(
            onClick = {
                if (page < lastPage) page += 1 else viewModel.acceptOnboarding()
            },
            style = MochiButtonStyle.ProminentGlass,
            size = 56.dp,
            cornerRadius = 28.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = when {
                    page == 0 -> "下一页"
                    page < lastPage -> "下一步"
                    else -> "开始使用"
                },
                tint = colors.onPrimary
            )
        }
    }
}

@Composable
private fun GuideDots(page: Int, lastPage: Int) {
    val colors = MochiTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (index in 1..lastPage) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (index == page) colors.primary else colors.outline.copy(alpha = 0.35f))
            )
        }
    }
}
