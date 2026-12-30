# 乾隆大藏经 · Android 离线版

与 iOS 版同一套内容包 `content.db`（1,594 部 / 6,920 卷 / 85,527 页 / 约 5,705 万字 / 8,514 条 AI 解读 + 二元组倒排索引），
**完全离线**：不联网、无账号、无第三方依赖（朗读用系统 TTS）。

- 语言：Kotlin + Jetpack Compose（Material3）
- 包名：`cn.cnfww.qld`
- minSdk 26（Android 8.0+），compileSdk / targetSdk 34（本机 SDK 只有 platform 36，因此 compileSdk 实际设为 36，并加了 `android.suppressUnsupportedCompileSdk=36`）
- AGP 8.9.1 / Kotlin 1.9.24 / Gradle 8.11.1 / Compose BOM 2024.06.00 / JDK 17+
- 依赖：Compose（ui / material3 / foundation / material-icons-core）、activity-compose、core-ktx、lifecycle-runtime-ktx

## 目录

```
android/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties            (-Xmx3g、android.overridePathCheck=true：路径含中文时必须)
├── README.md
└── app/
    ├── build.gradle.kts         (noCompress "db"，assets 里的 content.db 不压缩进 APK)
    └── src/main/
        ├── AndroidManifest.xml  (label 乾隆大藏经，单 Activity，无权限)
        ├── assets/content.db    ← 195.4MB 内容包（与 iOS 相同，204,935,168 字节）
        └── java/cn/cnfww/qld/
            ├── MainActivity.kt          入口 + 底部 Tab + 自定义回退栈（Screen sealed）
            ├── AppPrefs.kt              主题 / 字号 / 语速 / 音色（SharedPreferences "qld"）
            ├── data/
            │   ├── Models.kt            Category / Book / Volume / FamousBook / PageMeta / Note / volLabel / fmtInt
            │   ├── ContentDB.kt         只读 content.db（首启从 assets 拷到 filesDir）；zlib 用 java.util.zip.Inflater
            │   ├── SearchEngine.kt      全藏检索（同网站 search.php 语义；3 字+ 回原文校验）
            │   └── UserDB.kt            书签 / 笔记 / 进度（user.db）
            ├── tts/Speech.kt            系统 TextToSpeech：音色 / 语速 0.5–3.0× / 读完续读下一页
            └── ui/
                ├── Theme.kt             配色（照网站 style.css：宣纸 / 墨 / 朱印 + 夜间）
                ├── HomeScreen.kt        首页：标题 + 统计 + 常读经典 19 + 经藏目录 17 + 页脚
                ├── CategoryScreen.kt    类目页（常读经典走 famous_books 顺序；单卷直达阅读页）
                ├── BookScreen.kt        书页：卷列表 + 开始阅读 + ✦ 全经速览
                ├── ReaderScreen.kt      阅读页（核心）
                ├── SearchScreen.kt      全藏检索 + 分页
                ├── BookmarksScreen.kt   书签列表（BookmarksScreen）+ 笔记列表（NotesScreen）
                ├── DigestDialog.kt      AI 解读弹窗（本卷解读 / 全经速览 + 朗读；概览 / 主旨 映射）
                └── SettingsScreen.kt    外观 / 字号 / 语速 / 音色 / 关于
```

## 功能（与网页 / iOS 版 1:1）

| 功能 | 说明 |
|---|---|
| 分类浏览 | 首页常读经典 19 部（单卷直达阅读页、多卷进书页选卷）+ 17 类目；书页卷列表 |
| 阅读页 | 点击屏幕左/右 1/3 翻页、左右滑动翻页、底部 上一页/下一页；卷首 卐 |
| 字号 | 底部「A- / A / A+」0.1 步进 0.5×–3.0×（设置里也有滑块 + 预览） |
| 书签 | 「☆ 收藏本页」按页收藏 → 变为「★ 已收藏」，顶部出现「书签 <页码>」标签可一键跳回，跨会话保存 |
| 笔记 | 「✎ 笔记」按页记感悟；底部「笔记」Tab 可跳转 / 删除 |
| 朗读 | 系统 TTS：音色选择（列出系统中文音色）、语速 0.5–3.0×、读完自动续读下一页；阅读时屏幕常亮 |
| AI 解读 | 阅读页「✦ AI 解读」弹窗：本卷解读 / 全经速览两 tab + 朗读；显示文案 概览 / 主旨（同网站） |
| 全藏检索 | 单字→search_uni；≥2 字→二元组倒排交集；≥3 字→批量取候选页回原文校验按出现次数排序；经名匹配；每页 20 条 |
| 夜间模式 | 跟随系统 / 日间 / 夜间（设置，立刻生效） |
| 阅读进度 | 每次翻页写入 progress 表 |

## 怎么编译

**本机已实际编译通过并打出 APK（见下）**。命令行（本机环境）：

```powershell
$gb = "$env:USERPROFILE\.gradle\wrapper\dists\gradle-8.11.1-bin\<hash>\gradle-8.11.1\bin\gradle.bat"
& $gb -p "G:\乾隆大藏经\android" :app:assembleDebug
# 输出：app\build\outputs\apk\debug\app-debug.apk
```

或用 Android Studio（Ladybug 2024.2+，JDK 17+）打开 `android/` 目录 → Gradle Sync → Run。
环境变量 `ANDROID_HOME` 指向 SDK（本机 `D:\Android\Sdk`，platform 36 + build-tools 35/36）。

> 注意：工程路径含中文时 AGP 默认报错，已在 `gradle.properties` 加 `android.overridePathCheck=true`。
> 首次启动会把 content.db 从 assets 拷到 `files/content.db`（~5–10 秒），之后直接只读打开。

## 本机实测（Android 14 模拟器 Pixel_14_x64 / 1080×2424 / 3G 网络无影响）

已跑通的清单（截图在 `shots/`）：

- [x] 首页：标题/副标/统计、常读经典 19 部（无卷数标注的为单卷）、经藏目录 17 类、页脚
- [x] 点常读经典单卷（阿弥陀经）→ 直达阅读页；点带「N 卷」的 → 进书页选卷（代码路径同 iOS）
- [x] 阅读页：卐 卷首、衬线正文、本卷第 X 页
- [x] 点击屏幕右侧 → 下一页；左侧 → 上一页（第1页→第3页→…）
- [x] ☆ 收藏本页 → ★ 已收藏 + 顶部「书签 24201」标签；书签 Tab 列出 → 点行跳回第 3 页
- [x] ✦ AI 解读 → 弹窗显示【概览】【重点】…；切「全经速览」tab 文案变化；朗读/关闭按钮
- [x] ✎ 笔记 → 输入文字 → 保存 → 笔记 Tab 出现「佛说八佛名号经 · 第 3 页 / note_from_android / 删除」
- [x] 设置：外观（跟随系统/日间/夜间）、正文字号滑块 + 预览、朗读语速滑块、9 个系统中文 TTS 音色可选
- [x] 夜间模式：阅读页/首页整体切换（截图 09_reader_dark）
- [x] 朗读：点「🔊 朗读」→ 变「⏹ 停止」（系统 TTS 已就绪）；再点停止
- [x] 全藏检索：搜「般若」→ 经名匹配 8 条 + 共找到 11,337 页 · 用时 0.14 秒（与离线校验完全一致）
- [x] 点搜索结果 → 跳阅读页（大般若波罗蜜多经 卷第一 第 3 页）
- [x] 搜「般若波罗蜜」→ 8,927 页（与离线校验一致）· 模拟器 **7.07 秒**（优化 norm 前 47.28 秒）
- [x] 搜「波罗蜜」→ 11,999 页（候选上限 12000；与 Python 校验一致）· 模拟器 **11.29 秒**
- [x] 覆盖安装（adb install -r）后书签/笔记仍在 → 跨会话持久化 OK

> 性能备注（2026-12-30 真机反馈「3 字很慢」后定位并修复）：
> 2 字词 0.1–0.3 秒；3 字及以上要回原文逐页校验（候选上限 12000 页），耗时与候选数成正比（3 字常见词候选 3k–13k，4 字常见词也可能 9k+，如「一切众生」9,763）。
> 根因：每页都调 `norm()` 用 `java.util.regex` 去标点 —— JDK21 实测 0.112 ms/页 vs 手写字符表 0.017 ms/页（差 6.5 倍），**Android ART 上差距更大**，12000 页被放大成几十秒。
> 修复：Android `SearchEngine.norm` 改为 `BooleanArray(65536)` 字符表手写过滤（iOS Swift 同步改：弃 NSRegularExpression、改 UnicodeScalar 扫描 + range(of:) 计数）。
> 模拟器复测：般若波罗蜜 47.28s→7.07s、波罗蜜 11.29s，均快约 6 倍，命中数不变。
> 另做了：候选页分批 `IN` 查询（400/批）+ `Dispatchers.Default` 并发 + indexOf 计数（不再 split 分配数组）。

## 与 iOS 版的差异 / 已知待办

- TTS 用 Android 系统 `TextToSpeech`（音色取决于手机装的 TTS 引擎，模拟器里能看到 cmn-cn-x-ccc / ccd / cce / ssa 等 Google 音色）
- 朗读「预加载下一页」= onDone 后立即接下一页（和 iOS 一样，不是提前 enqueue）
- 图标暂用系统默认图标（`@android:drawable/sym_def_app_icon`），上架前需换正式图标
- 阅读进度「继续阅读」入口、外接键盘 ←→ 翻页未做
- 包体：debug APK 约 203MB（content.db 195.4MB 未压缩）；release 可再压（按卷压缩正文、索引合并）与 iOS 版共用同一优化点
## 修复记录

- 2026-12-30 检索 3 字慢：
orm() 由 java.util.regex 改为 BooleanArray 字符表手写过滤（详见上文性能备注）；iOS Swift 同步改。
- 2026-12-30 真机「朗读无反应」：
  - 根因：AndroidManifest.xml 缺 `<queries>` TTS_SERVICE 声明 —— targetSdk 34 在 Android 11+ 包可见性过滤下，
    `TextToSpeech` 绑不到手机上（用户安装的）TTS 引擎；模拟器里的 Google TTS 是系统 App 才碰巧能绑。
    官方文档：apps targeting Android 11+ that use TextToSpeech must declare `<intent><action android:name="android.intent.action.TTS_SERVICE" /></intent>` in `<queries>`。
  - 已补 `<queries>`；`Speech` 增加 `statusText` / `lastError`（引擎名、中文是否支持、中文音色数），speak 返回码检查 + onError 处理；
  - 阅读页点朗读失败会弹「系统朗读不可用」对话框（去系统语音设置 / 重新检测）；设置页新增「语音引擎」状态栏 + 这俩按钮。
  - 不内置语音包，直接调用手机系统自带的「文字转语音（TTS）」。
  - 模拟器回归：点朗读 →「⏹ 停止」正常切换；设置页显示「引擎：com.google.android.tts · 中文：支持 · 中文音色 16 个」。
- 2026-12-30 UI 对齐网页移动端 + App 图标：
  - **App 图标**：朱红印章 + 楷体「藏」+ 内圈描边。自适应图标：`res/mipmap-anydpi-v26/ic_launcher.xml`（背景渐变 `drawable/ic_launcher_bg.xml` #A95534→#8A3F23 + 各密度 `mipmap-*/ic_launcher_foreground.png`），另带各密度 `ic_launcher.png`；主图在 `icon_build/`。
  - **首页照网页移动端**：hero（清·龙藏·全藏在线阅读 / 乾隆大藏经 / 副标 / 胶囊搜索条+开始检索 / 试搜 8 热词）→ 继续上次阅读卡 → 四格统计（1,592 部经 / 6,917 卷 / 85,475 页 / 5,701 万字）→ 全藏类目（单列 18 张 cat-card：序号、名称、简介 cat_desc、部/卷/万字、前三经名预览；常读经典朱红置顶）→ 页脚三段。
  - **阅读页照网页移动端**：顶栏 ‹书名 + 5 个圆形工具（🔖 ✎ 🔊 ✦ ☰；收藏/有笔记/朗读中为朱红态）+「卷标 · 第 X / Y 页」；面包屑；书签条（⚑ 书签 · 卷 第X页 [跳回 →] / 全部书签 →）；卷轴卡（卷首：书名小字+卷题大字+卐；非卷首：抄造行「书名 · 卷」；正文宋体 17sp 两端对齐 首行缩进2em 行距2.15；页脚：本卷第 X / Y 页 + A- A A+ + 全书第 X / Y 页）；我的笔记卡（编辑/删除）；翻页器（‹ 上一卷/上一页 · 第 X / Y 页 + 渐变进度条 + 下一页/下一卷 ›）；提示行。
  - **朗读条照网页移动端**：底部悬浮胶囊 [⏸/▶] [正在朗读|已暂停 · n / N 句 + 进度条] [1× 语速（8 档循环）] [声音 → 选择声音弹层：系统中文音色列表 + ✓ + 提示] [连读 开关] [✕]；按句切分（移植 ttsSplit：句末标点断句、长句按逗号切块）；暂停记句、继续从当前句读；连读读完自动翻下一页；切换语速/声音时重读当前句。
  - Speech 状态机改写（Mode.READER / ONCE）；新增 AppPrefs.ttsAutoNext、UserDB.bookmarksOfBook / noteForPage、ContentDB.bookTitlesOf；首页搜索条/热词带词切到搜索 Tab 自动检索（SearchBus.pending）。
  - 模拟器实测：新首页/卷首页/页脚/翻页器截图核对；朗读条：⏸→已暂停→▶恢复、「1×」→1.25×、连读开关、声音弹层列出 16 个中文音色并选中生效。
- 2026-12-30 朗读句间停顿修复（流畅度对齐网页）：
  - 原因：旧实现每读完一句（onDone）才 `speak` 下一句（QUEUE_FLUSH）—— Android TTS 每次 IPC 往返造成句间顿挫；网页 `speechSynthesis` 是排队，所以顺。
  - 修复：一次把本页所有句子用 QUEUE_ADD 排进引擎队列（首句 QUEUE_FLUSH），引擎连续播放无缝衔接；
    `onStart(id="qld|epoch|i")` 只更新「第几句」，`onDone` 只在最后一句触发 `onPageFinished` → 连读翻页（loadNext）→ 接着排队下一页；
    `epoch` 自增作废旧回调，用于 暂停/继续、切语速、切声音 时从当前句重新排队。
  - 另照网页 ttsPrefetchNext：读到本页最后 3 句时提前取好下一页句子（prefetched），翻页续读更无缝。
  - 实测（模拟器）：日志 onDone(i) → onStart(i+1) 约 1ms（无缝）；连读读完整页 76 句后自动翻到第 2 页继续（72 句）；书末自动停；暂停/继续、切语速、切音色正常。
- 2026-12-30 ✦ AI 解读弹窗照网页重排（DigestDialog.kt 重写）：
  - 标题行 「✦ AI 解读」+ 右上「🔊 朗读 / ⏹ 停止朗读」小圆按钮（朗读中朱红描边）；上下文行 《书名》· 卷label（全经 tab 为 《书名》· 全经）；
  - 两个胶囊 tab：本卷解读 / 全经速览（选中朱红底米白字，未选 card2 底描边）；
  - 正文同网页 aiRender：按【标题】分节（痛点→主旨、一句话主旨→概览），serif 16 朱红小节题，-  条目改用朱红「·」圆点，**加粗** 生效；
  - 小字「AI 解读仅供参考，请以经文原意为准」；底部右侧「复制」（ghost）「关闭」（朱红主按钮），关闭/返回键关弹窗时一并停止弹窗朗读（readingOne）；
  - 复制=当前 tab 原文 → Toast「已复制解读内容」（空→暂无内容可复制）；实测复制剪贴板预览正常、切 tab 上下文与正文切换、朗读按钮变 ⏹ 停止朗读、关闭复原阅读页。
- 2026-12-30 类目页「常读经典」经名样式对齐其他类目（CategoryScreen.kt）：去掉 p.famous 朱红 + SemiBold，改 p.ink 16sp 常规字重。