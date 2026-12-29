package com.dsh.junli.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.ios.MochiIosTheme

/** iOS 系统绿，用于“答对 / 已记住”这类成功反馈。 */
val SuccessGreen = Color(0xFF34C759)

@Composable
fun JunliTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // 深色模式使用 iOS 的深灰背景，而不是纯黑。
    MochiIosTheme(isDark = darkTheme, pureBlackDark = false, content = content)
}
