# 乾隆大藏经 · iOS 离线版（开发中）

所有内容都打进 App Bundle（`QldApp/Resources/content.db`），**不联网、无账号、无第三方依赖**。
本目录在 Windows 上写就；**编译/运行/上架需要在 Mac + Xcode 15+ 上做**。

## 已完成（M1 + M2–M7 初版源码）

### 1) 内容包 content.db —— 已生成并校验

`QldApp/Resources/content.db`（195.4 MB），由 `..\build\build_ios_content.py` 生成：

| 表 | 数量 | 说明 |
|---|---|---|
| books | 1,594 | 1592 部（十七类）+ 常读经典补录 2 部（1593 地藏经 / 1594 圆觉经） |
| volumes | 6,920 | 6917 + 3 |
| pages | 85,527 | 85475 + 52；`z` = zlib 压缩的正文 |
| ai_digests | 8,514 | 6,920 本卷 + 1,594 全经；`z` = zlib 压缩的解读 |
| categories | 18 | 17 类 + 常读经典（is_featured=1, sort=0） |
| famous_books | 19 | 常读经典排序 |
| search_terms / search_uni | 1,537,368 / 9,031 | 二元组 / 单字倒排（同网站 search.php 格式：zlib + delta-varint） |

校验基准：pages 字数合计 **57,049,401**（主库 57,014,537 + extra 34,864）。
测试检索：佛 = 57,692 页，般若 = 11,337 页，般若波罗蜜 = 8,927 页，地藏 = 251 页。

> 体积比 DESIGN 预估（120–135MB）大：pages 87.7 + search_terms 86.7 + search_uni 10.3 + ai_digests 8.3。
> 后续优化方向：正文按卷压缩（省 ~25MB）、索引合并打包。

### 2) SwiftUI 源码（初版，全部页面）

```
QldApp/
├── QldAppApp.swift        @main + RootView（TabView：首页 / 搜索 / 书签 / 笔记 / 设置）
├── Models.swift           Category / Book / Volume / FamousBook / PageMeta / Note / BookmarkRow；volLabel() / fmtInt()
├── Theme.swift            Palette（照网站 style.css 的宣纸/墨/朱印 + 夜间两套）
├── Core/
│   ├── ContentDB.swift    只读 content.db（SQLite3）；zlibInflate（Compression 框架）
│   ├── SearchEngine.swift 全藏检索（与网站同语义）
│   ├── UserDB.swift       书签 / 笔记 / 进度（Application Support/user.db）
│   └── SpeechService.swift AVSpeechSynthesizer 朗读（音色/语速/自动续读下一页）
├── Views/
│   ├── HomeView.swift     首页：标题 + 统计 + 常读经典 19 + 十七类目 + 页脚
│   ├── CategoryView.swift 类目页（常读经典走 famous_books 顺序）
│   ├── BookView.swift     书页：卷列表 + 开始阅读 + ✦ 全经速览
│   ├── ReaderView.swift   阅读页（核心）：点击两侧/滑动翻页、字号 A-/A/A+、书签、笔记、AI 解读、朗读、息屏常亮
│   ├── SearchView.swift   全藏检索（经名匹配 + 分页结果）
│   ├── BookmarksView.swift / NotesView.swift  书签 / 笔记列表（可跳转、左滑删除）
│   ├── DigestSheet.swift  AI 解读弹窗（本卷解读 / 全经速览 + 朗读；显示已把 一句话主旨→概览、痛点→主旨）
│   └── SettingsView.swift 主题 / 字号 / 音色 / 语速 / 关于
└── Resources/content.db   内容包（195.4MB）
```

## 怎么编译（Mac 上）

### 方式 A：XcodeGen（最快）

```bash
brew install xcodegen
cd 乾隆大藏经/ios
xcodegen generate        # 读取 project.yml → 生成 QldApp.xcodeproj
open QldApp.xcodeproj    # 选 iPhone 模拟器 / 真机，Run
```

### 方式 B：手动建工程

1. Xcode → New Project → iOS → App：Product Name `QldApp`，Interface SwiftUI，Language Swift，Minimum Deployment iOS 16。
2. 删掉模板自带的 `ContentView.swift` 与 `*App.swift`；把本目录 `QldApp/` 下的 `.swift` 文件（含 `Core/`、`Views/`）拖进工程（Copy items if needed）。
3. 把 `QldApp/Resources/content.db` 拖进工程（Target Membership 选 QldApp → 进 Copy Bundle Resources）。
4. Run。

系统框架：`SQLite3`、`Compression`、`AVFoundation`、`SwiftUI` —— 全部系统自带，无 SPM 依赖。

## 已知待办（下一轮）

- [ ] iPad 外接键盘 ← → 翻页（`UIKeyCommand` / iOS17 `onKeyPress`）
- [ ] 朗读「预加载下一页」：现在是读完立即接下一页（间隙很小），可再提前 enqueue
- [ ] AVSpeech 语速上限 1.0（≈2×），3× 为封顶
- [ ] 包体从 195MB 压到 ~150MB（按卷压缩正文 + 索引合并）
- [ ] AI 解读弹窗里「朗读」与正文朗读互斥；进度「继续阅读」入口
- [ ] 真机测试 + App Store 打包（隐私：不收集数据）