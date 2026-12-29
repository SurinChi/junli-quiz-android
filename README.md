# 军理刷题（Android）

一个使用 Kotlin + Jetpack Compose 编写的军事理论学习应用。包含刷题、错题本、模拟考试、知识点速记、名词解释、全站搜索、本地记录、JSON 数据导入导出、动态题库更新和首次使用引导。

> 这是开源 Android 版源码仓库。Gitee 发行版仍保留原有的 FormSubmit 反馈 / 题库勘误表单；本仓库版本把反馈与题库勘误/新增改为跳转 GitHub Issues，并在抽屉菜单加入「项目地址」。

## 功能

- **刷题**：顺序练习、随机 20 题、错题本、100 题 30 分钟模拟考试；按存档统计的答题面板，考试后可只读回顾。
- **平板 / 折叠屏适宽**：宽屏自动使用侧边栏和居中限宽布局，练习模式两列；答题/回顾页 ≥768dp 时题目面板停靠右侧，可收起/重开，窄屏仍使用底部面板。
- **速记与名词**：知识点逐条标记「已记住」，名词解释逐轮随机不重复。
- **搜索**：按题目、答案、存档名、知识点正文/章节、名词术语/释义搜索，支持分类 chips。
- **设置**：自动下一题与停留时间、取消二次确认（默认关闭）、存档卡片显示项、数据迁移等。
- **动态题库**：启动时在后台检查 [题库数据仓库](https://gitee.com/surinchi/junli-quiz-data)；有新版本则下载到暂存目录，下次启动替换并弹「题库已更新」公告。可在 设置 → 题库 → 题库更新 选择「静默更新」或「永不更新」。
- **数据迁移**：设置里可导出/导入单个 JSON（`formatVersion=1`），支持覆盖和融合；与最新网页版格式兼容。
- **反馈与题库勘误/新增**：打开 GitHub Issues 表单（[反馈](https://github.com/SurinChi/junli-quiz-android/issues/new?template=feedback.yml) / [题库勘误/新增](https://github.com/SurinChi/junli-quiz-android/issues/new?template=content-correction.yml)）。
- **更新提醒**：设置里可检查应用新版本，并选择启动时提醒或永不提醒。
- **应用更新来源**：GitHub 版从 [GitHub Releases](https://github.com/SurinChi/junli-quiz-android/releases) 读取并下载新 APK，不读取 Gitee 发行版；题库数据仍从 Gitee 公开题库数据仓库检查/下载。

## 题库动态更新

远端数据仓库：<https://gitee.com/surinchi/junli-quiz-data>（`main` 分支）

- `version.json`：`version`（点分数字版本）、`notes`（更新公告正文）、`publishedAt`（可选）
- `data/questions.json`、`data/knowledge.json`、`data/terms.json`

应用实现见 [`app/src/main/java/com/dsh/junli/data/BankUpdater.kt`](app/src/main/java/com/dsh/junli/data/BankUpdater.kt)：

1. 启动时只检查版本；默认「静默更新」，可在设置切换「永不更新」。
2. 发现新版本后把三份 JSON 下载到 `filesDir/bank/staged/`，完整解析校验后才保留。
3. **下次启动**时由 `MainActivity.onCreate` 在加载题库前把暂存目录切换到 `active/`，并弹出「题库已更新」公告。
4. 更新只替换题库文件，不修改答题记录、存档等 SharedPreferences。
5. 为保护历史存档引用，新题库必须保留旧题库全部 questions / knowledge / terms 的 `id`；缺少旧 ID 的更新会被拒绝。发布题库更新时请只新增条目或修改文字/答案，不要删除或重命名已有 ID。
6. Gitee raw 对含军事理论内容的 JSON 返回 451，因此三份 JSON 通过 Gitee OpenAPI contents 接口读取（base64），`version.json` 从 raw 读取。

## 构建

环境：

- JDK 17
- Android SDK Platform 36、Build-Tools 36.0.0
- Kotlin 2.3.21 / Gradle 8.14.4

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"
.\gradlew.bat assembleDebug assembleRelease lintDebug
```

当前 `app/build.gradle.kts` 的 release 构建沿用 Android 调试签名，适合自己安装测试；如需发布到应用商店请自行配置正式签名。`appVersionName = "1.23"`、`versionCode = 24`。

## 数据与隐私

- 学习记录、存档和设置只保存在本机 `SharedPreferences`，不需要账号登录。
- 联网仅用于：
  - 检查 GitHub Releases 应用更新（`UpdateChecker`）；
  - 从 Gitee 题库数据仓库检查/下载题库（仅题库数据）；
  - 打开 GitHub Issues 或项目地址（由浏览器面板加载 GitHub）。
- 源码已移除 FormSubmit 别名、个人联系邮箱、凭据；保留作者 SurinChi 的署名与头像、贡献者春离安然～的致谢与头像、个人主页链接（与 Gitee 版一致）。
- 本项目不会上传学习记录。

## 目录

```
app/src/main/java/com/dsh/junli/
  data/       题库、存档、 backups、更新器、BankUpdater
  ui/         Compose 页面与组件
  ui/screens/ 各级页面（引导、刷题、搜索、设置、许可、协议等）
app/src/main/assets/ 内置的初始题库（1.6）
app/src/main/res/    图标、头像等资源
```

## 开源许可

项目代码采用 [Apache License 2.0](LICENSE)。第三方组件（Mochi Compose、AndroidX Compose、Material Icons 等）遵循各自许可，详见应用内「开源软件许可」页。

## 贡献与致谢

- 作者：SurinChi
- 贡献者：春离安然～
- 向 Mochi Compose 及各开源组件作者致谢。

反馈、功能建议或题库勘误/新增请通过 [GitHub Issues](https://github.com/SurinChi/junli-quiz-android/issues) 提交。提交前请勿在公开 Issue 中填写联系方式或其他敏感信息。
