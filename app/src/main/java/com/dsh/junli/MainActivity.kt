package com.dsh.junli

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dsh.junli.data.BankRepository
import com.dsh.junli.ui.QuizApp
import com.dsh.junli.ui.theme.JunliTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 若上次运行已静默下载好新题库，在加载题库/ViewModel 之前切换到新题库。
        // promoteStaged 只操作 filesDir/bank，不修改答题记录和存档。
        BankRepository.promoteStaged(applicationContext)
        enableEdgeToEdge()
        setContent {
            JunliTheme {
                QuizApp()
            }
        }
    }
}
