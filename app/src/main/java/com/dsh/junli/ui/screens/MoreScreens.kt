package com.dsh.junli.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dsh.junli.ui.QuizViewModel
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

private data class LicenseEntry(
    val name: String,
    val license: String,
    val url: String
)

private val licenses = listOf(
    LicenseEntry("Mochi Compose / Mochi iOS 0.7.0", "Apache License 2.0", "https://github.com/feice11/mochi-compose"),
    LicenseEntry("AndroidX Jetpack Compose", "Apache License 2.0", "https://developer.android.com/jetpack/androidx"),
    LicenseEntry("AndroidX Core / Activity / Lifecycle", "Apache License 2.0", "https://developer.android.com/jetpack/androidx"),
    LicenseEntry("Material Icons Core 1.7.8", "Apache License 2.0", "https://fonts.google.com/icons"),
    LicenseEntry("Kotlin / kotlinx.coroutines / kotlinx.collections.immutable", "Apache License 2.0", "https://kotlinlang.org/"),
    LicenseEntry("Kyant0 Backdrop / Capsule", "Apache License 2.0", "https://github.com/Kyant0/AndroidLiquidGlass"),
    LicenseEntry("Material Color Utilities", "Apache License 2.0", "https://github.com/material-foundation/material-color-utilities"),
    LicenseEntry("AndroidX Graphics Shapes", "Apache License 2.0", "https://developer.android.com/jetpack/androidx/releases/graphics")
)

@Composable
fun LicensesScreen(viewModel: QuizViewModel) {
    BackHandler { viewModel.closeLicenses() }
    val scrollState = rememberScrollState()
    MochiCompactTitleScaffold(
        title = "开源软件许可",
        subtitle = "本应用使用的开源组件",
        scrollState = scrollState,
        navigationIcon = { MochiBackButton(onClick = { viewModel.closeLicenses() }) },
        modifier = Modifier.mochiVelocityBlur(scrollState)
    ) {
        MochiListSection(
            header = "第三方组件",
            footer = "以上组件均采用 Apache License 2.0 许可；点击条目可在浏览器中打开项目页查看完整许可文本。"
        ) {
            licenses.forEach { entry ->
                MochiListRow(
                    title = entry.name,
                    chevron = true,
                    onClick = { viewModel.openBrowser(entry.url) }
                )
            }
        }
        Text(
            text = "Apache License 2.0: https://www.apache.org/licenses/LICENSE-2.0",
            style = MochiTheme.textStyles.footnote,
            color = MochiTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
fun UserAgreementScreen(viewModel: QuizViewModel) {
    BackHandler { viewModel.closeUserAgreement() }
    val scrollState = rememberScrollState()
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    MochiCompactTitleScaffold(
        title = "用户协议",
        subtitle = "军理刷题使用条款",
        scrollState = scrollState,
        navigationIcon = { MochiBackButton(onClick = { viewModel.closeUserAgreement() }) },
        modifier = Modifier.mochiVelocityBlur(scrollState)
    ) {
        Text(
            text = "更新日期：2026 年 12 月 26 日",
            style = styles.footnote,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        MochiListSection {
            Column(modifier = Modifier.padding(18.dp)) {
                agreementSections.forEachIndexed { index, (heading, body) ->
                    Text(
                        text = heading,
                        style = styles.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = body,
                        style = styles.body.copy(lineHeight = 26.sp),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    if (index < agreementSections.lastIndex) Spacer(Modifier.height(18.dp))
                }
            }
        }
        MochiButton(
            onClick = { viewModel.closeUserAgreement() },
            style = MochiButtonStyle.Glass
        ) {
            Text("我已阅读，返回")
        }
    }
}

internal val agreementSections = listOf(
    "一、服务内容" to
        "“军理刷题”是一款本地运行的军事理论学习工具，提供单项选择题练习、知识点速记、名词解释和本地学习记录。题库与学习资料由你提供或整理，仅供学习参考，不代表官方答案。",
    "二、使用方式" to
        "本应用无需注册账号，也不提供在线账号服务。请按自己的学习需要合理使用；请勿将本应用用于考试作弊或其他违反法律法规和考场规则的用途。",
    "三、本地数据" to
        "答题记录、存档和设置只保存在你的设备上。你可以在设置中清除答题记录，或在对应的存档列表里删除存档。卸载应用会移除本机保存的数据。",
    "四、联网与数据" to
        "只有以下操作会联网：检查更新会读取 GitHub 上的发行版信息，并在你确认后下载安装包；题库静默更新会从 Gitee 读取题库版本并下载题库文件；点击「反馈」或「题库勘误/新增」会在浏览器中打开 GitHub Issues 页面，由 GitHub 处理你填写的内容。本应用不会上传你的学习记录。",
    "五、内容与责任" to
        "我们尽力校对题库和知识点，但不保证全部内容完全无误。请自行判断并合理使用；因依赖本应用内容或使用本应用产生的后果，由使用者自行承担。",
    "六、协议变更" to
        "本协议可能随版本更新而调整。协议更新后继续使用本应用，即表示你接受更新后的内容；如不同意，请停止使用。"
)
