# 乾隆大藏经 iOS App（离线全量版）・框架设计 v1

> 目标：把 
>
> [cnfww.cn](https://cnfww.cn)
>
>  整站内容与功能 1:1 做成一个 
>
> **iPhone /iPad 原生 App**
>
> ，
> 所有内容打进 App 包内，
>
> **完全离线可用，不依赖网站**
>
> 。
> 本文件是「先设计框架」的产物；AI 解读全部生成完后，按第 8 节把数据装进去即可。



***

## 1. 功能对标（网站 = App，一项不少）



| 网站功能                                                          | App 实现                                                   |
| ------------------------------------------------------------- | -------------------------------------------------------- |
| 首页：标题 / 副标「雍正十一年至乾隆三年敕修・又称《清藏》或《龙藏》」/ 统计 / 常读经典 19 部 / 17 大类目 | `HomeView`（数据来自 content.db）                              |
| 类目页 → 经书列表（分页）                                                | `CategoryView`                                           |
| 书页：卷列表 → 选卷                                                   | `BookView`（多卷选卷；单卷书直达阅读页，同网站逻辑）                          |
| 阅读页：每页 750 字分页                                                | 沿用 `pages` 表一行 = 一页（不重排）                                 |
| 点击屏幕左右两侧翻页                                                    | 左 1/3 上一页 / 右 1/3 下一页（中间区域呼出 / 隐藏工具条）                    |
| 手机左右滑动翻页                                                      | `DragGesture` 左右滑                                        |
| 键盘 ← → 翻页（iPad / 外接键盘）                                        | `.onKeyPress` / `UIKeyCommand`                           |
| A- / A / A+ 字号（无级、无限缩放）                                       | `@AppStorage fontScale`，A-/A+ 连续调、A 复位                   |
| 日 / 夜模式                                                       | `Theme.system / light / dark`（色彩照搬网站）                    |
| 书签：按页收藏、页首标签一键跳回、跨会话保存                                        | `user.db` 的 `bookmarks` + 阅读页顶部书签 chips                  |
| 笔记：按页记感悟、笔记列表可跳转 / 删除                                         | `user.db` 的 `notes` + `NotesView`                        |
| 语音朗读：音色选择、语速最高 3 倍、翻页预加载下一页                                   | `AVSpeechSynthesizer`，见 §5.3                             |
| 移动端禁止息屏                                                       | `UIApplication.shared.isIdleTimerDisabled = true`（阅读页期间） |
| AI 解读：本卷解读 / 全经速览 两 tab、「✦ AI 解读」弹窗、弹窗内「🔊 朗读」                | `ai_digests` 表（8,514 条已预生成入库）+ `DigestSheet`             |
| 全藏检索：单字 / 二字 / 多字按出现次数排序、经名匹配、分页、摘要高亮                         | `SearchEngine`（同一套二元组倒排索引，见 §4）                          |
| 卷首页「卐」金色装饰、页脚「欢迎提出宝贵意见 ❖ 运维微信：WZJJKFQ」等文案                     | 照搬网站文案 / 配色                                              |

**明确不做**：联网、账号、服务器 API、统计 SDK、广告。App 不发任何网络请求。



***

## 2. 技术选型



| 项       | 选择                                                        | 理由                           |
| ------- | --------------------------------------------------------- | ---------------------------- |
| 语言 / UI | SwiftUI（Swift 5.9+），iOS 16+，iPhone + iPad 自适应             | 原生、轻量、现代                     |
| 内容库     | SQLite（系统 libsqlite3，**只读**）单文件 `content.db`，放 App Bundle | 零依赖；Bundle 内只读直接打开，不用拷贝 / 解压 |
| 用户数据    | 独立可写 `user.db`（Application Support）                       | 书签 / 笔记 / 进度，跨会话             |
| 检索      | 沿用网站那套「单字 + 二元组倒排索引」（zlib + delta-varint）                 | 与网站语义完全一致；比 FTS5 更省体积        |
| 朗读      | `AVSpeechSynthesizer`（系统 TTS，离线）                          | 无需联网，系统中文音色可选                |
| 依赖      | 零第三方（或仅 GRDB.swift 可选）                                    | 好编译、好维护                      |



***

## 3. 内容数据（来源 → content.db）

### 3.1 数据来源（全部本地已有 / 可从线上库导出）



| 数据            | 来源                                                                               | 规模          |
| ------------- | -------------------------------------------------------------------------------- | ----------- |
| books         | `build/out/books.jsonl` + extra（1593 地藏经 / 1594 圆觉经）                             | 1,594 部     |
| volumes       | `build/out/volumes.jsonl` + extra（6918–6920）                                     | 6,920 卷     |
| pages         | `build/out/pages_*.jsonl.gz`（1–85,475）+ extra 52 页（85,476–85,527）                | 85,527 页    |
| categories    | 线上 DB 导出（17 部类 + id18 常读经典，is\_featured 标记）                                      | 18 行        |
| famous\_books | 线上 DB 导出（sort 1–19 + short\_name）                                                | 19 行        |
| ai\_digests   | 线上 DB（`skey` = `vol:<vol_id>` / `book:<book_id>`）或 `build/precall/results.jsonl` | **8,514 条** |
| 检索索引          | `build/build_index.py` 重建（含 extra 52 页）或线上 `search_terms` / `search_uni`         | 见 §4        |

### 3.2 体量预估（实测口径）



| 块                                     | 原始             | 压缩后                                                 |
| ------------------------------------- | -------------- | --------------------------------------------------- |
| 正文 57,014,537 字                       | ≈171 MB（UTF-8） | ≈50–56 MB（zlib，实测 pages\_\*.jsonl.gz 共 56.1 MB 含外壳） |
| 倒排索引                                  | —              | big 55.7 MB + uni 7.4 MB ≈ **63 MB**（zlib blob）     |
| AI 解读 8,514 条（均～518 字）                | ≈13 MB         | ≈6 MB                                               |
| books / volumes / categories / famous | < 1 MB         | < 1 MB                                              |
| **content.db 合计**                     |                | **≈ 120–135 MB**                                    |

→ App Store 下载还要再压一次，预计～100 MB 内，**低于 200 MB 蜂窝下载上限**。

（若正文不压缩存 → 240 MB+，不要这么做。）

### 3.3 content.db Schema（SQLite，只读）



```
CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT);
-- schema_version / built_at / books=1594 / volumes=6920 / pages=85527 / chars=57014537 / digests=8514

CREATE TABLE categories(
  id INTEGER PRIMARY KEY, name TEXT, sort INTEGER, is_featured INTEGER,
  book_count INTEGER, volume_count INTEGER, char_count INTEGER, page_count INTEGER);

CREATE TABLE books(
  id INTEGER PRIMARY KEY, category_id INTEGER, book_no TEXT,
  title TEXT, translator TEXT,
  volume_count INTEGER, page_count INTEGER, char_count INTEGER,
  page_start INTEGER, page_end INTEGER);
CREATE INDEX ix_books_cat ON books(category_id);

CREATE TABLE volumes(
  id INTEGER PRIMARY KEY, book_id INTEGER, seq INTEGER, title TEXT,
  char_count INTEGER, page_start INTEGER, page_count INTEGER);
CREATE INDEX ix_vol_book ON volumes(book_id);

CREATE TABLE pages(
  id INTEGER PRIMARY KEY, book_id INTEGER, volume_id INTEGER,
  vseq INTEGER, pseq INTEGER, gseq INTEGER, chars INTEGER,
  z BLOB NOT NULL);                -- zlib(deflate) 压缩的 UTF-8 正文
CREATE INDEX ix_pages_vol ON pages(volume_id);
CREATE INDEX ix_pages_book ON pages(book_id);

CREATE TABLE famous_books(book_id INTEGER PRIMARY KEY, sort INTEGER, short_name TEXT);

CREATE TABLE ai_digests(
  skey TEXT PRIMARY KEY,           -- 'vol:123' 本卷解读 | 'book:1593' 全经速览
  z BLOB NOT NULL,                 -- zlib 压缩的解读正文
  model TEXT, created_at TEXT);

-- 倒排（与网站 search_terms / search_uni 二进制格式一致）
CREATE TABLE search_terms(term BLOB PRIMARY KEY, df INTEGER, z BLOB) WITHOUT ROWID; -- 二元组
CREATE TABLE search_uni  (term BLOB PRIMARY KEY, df INTEGER, z BLOB) WITHOUT ROWID; -- 单字
```



* `term` = UTF-8 字节（黑名单标点已剔除后的二元组 / 单字）。

* `z` = `zlib( delta_varint(postings) )`，postings = 该词出现过的 page\_id 升序列表。

* 解码：`zlib inflate → varint 累加` ，Swift 用系统 zlib `uncompress()` + 十几行 varint 解码。

### 3.4 打包脚本：`ios/tools/build_ios_content.py`

输入 → 输出 `QldApp/Resources/content.db`：



1. 读 books /volumes/pages（含 extra 2 部 52 页）

2. 读导出的 categories /famous\_books/ai\_digests（8,514 条）

3. **校验硬指标**：books=1594、volumes=6920、pages=85527、chars=57014537、digests=8514，缺一不发包

4. 建表 + 插入（正文 / 解读 `zlib.compress(level=9)`）；重建 search\_terms /search\_uni（含 extra 52 页）

5. `VACUUM; ANALYZE;` → 打印体积报告与 checksum

> 运行时机：
>
> **等 8,514 条 AI 解读全部跑完后**
>
> （当前 7,4xx / 8,514，还剩～1,090 条，预计 12-31 完成）。



***

## 4. 全藏检索（与网站 search.php 同语义）



1. 查询规范化 `norm_text`：去掉空白 + 标点（字符表同网站 `PUNCT_CHARS`）

2. `q` 长度 1 → 查 `search_uni`；≥2 → 拆全部不重叠二元组（去重）→ 逐个查 `search_terms`

* 缺任何一个二元组 → 0 结果

* 取 df 最小的先解码，再逐级交集

* 长度 = 2 → 交集即结果

* 长度 ≥ 3 → 解压候选页原文校验 `contains`，并按出现次数降序（同网站，候选上限 12,000）

1. 经名匹配：`books.title LIKE '%q%' LIMIT 8`

2. 每页 20 条：书名 / 卷名 / 摘要（前后 42 字 + 高亮）/ 出现次数；点结果跳 `read.php` 对应页

3. 优化：查询 debounce 300ms、结果缓存、在后台线程解码



***

## 5. App 工程结构（SwiftUI）



```
QldApp/
├── QldAppApp.swift            @main：打开 content.db（只读）+ user.db
├── Core/
│   ├── ContentDB.swift        sqlite3 只读封装：books / volumes / pages / digests / categories / famous
│   ├── UserDB.swift           bookmarks / notes / progress 读写
│   ├── SearchEngine.swift     倒排检索（§4）
│   ├── Zlib.swift             zlib inflate
│   ├── SpeechService.swift    AVSpeechSynthesizer 封装（音色、语速×、队列、预载）
│   └── Settings.swift         @AppStorage：theme / fontScale / voiceID / rate
├── Models/                    Book / Volume / Page / Category / Digest / FamousBook
├── Features/
│   ├── Home/                  HomeView（hero、stats、常读经典 19、17 类目）
│   ├── Category/              CategoryView（经书列表分页）
│   ├── Book/                  BookView（卷列表、开始阅读）
│   ├── Reader/                ReaderView + ReaderToolbar + PageTurner
│   ├── Search/                SearchView + SearchResultRow
│   ├── Bookmarks/             BookmarksView
│   ├── Notes/                 NotesView + NoteEditor
│   ├── Digest/                DigestSheet（本卷解读 / 全经速览 + 朗读）
│   └── Settings/              SettingsView
└── Resources/
    └── content.db             （打包脚本产出，~120–135 MB）
```

### 5.1 阅读页（核心）



* 顶部：`书名 · 卷名` + 书签标签行（点击回该页） + 工具按钮：`☆ 收藏本页` / `✎ 笔记` / `✦ AI 解读` / `🔊 朗读` / `☰ 目录`

* 正文：`Text`（行距～1.9，段间空行），字号 = 基准 × fontScale；卷首页「卐」

* 底部：`本卷第 X 页` + `A-  A  A+` + `点击屏幕两侧翻页 · 键盘← → 翻页 · 左右滑动翻页`

* 翻页：左 / 右 1/3 点击、左右滑、键盘 ← →；跨卷边界提示并给「下一卷」；

* 夜间：`preferredColorScheme(.dark)` + 夜晚纸色

### 5.2 书签 / 笔记 / 进度（user.db）



```
CREATE TABLE bookmarks(page_id INTEGER PRIMARY KEY, created_at TEXT);
CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT, page_id INTEGER, text TEXT, created_at TEXT);
CREATE TABLE progress(book_id INTEGER PRIMARY KEY, page_id INTEGER, updated_at TEXT);
```



* 书签：当前书内已收藏页 → 顶部 chips，点击跳页；跨会话保存

* 笔记：按页写感悟 → `NotesView` 列表（时间倒序），点条目跳页、左滑删除

* 进度：离开阅读页记录 `book_id → page_id`，首页「继续阅读」

### 5.3 朗读（AVSpeechSynthesizer）



* 音色：`AVSpeechSynthesisVoice.speechVoices().filter { $0.language.hasPrefix("zh") }`，默认系统中文

* 语速：滑块 0.5×–3.0×（映射到 `AVSpeechUtterance.rate`，上限 1.0）

* 预载：读完当前页前，把下一页文本提前 `enqueue` → 换页不停顿（对齐网站痛点需求）

* 正文朗读与 AI 解读朗读互斥（开一个自动停另一个）

* 阅读页期间 `isIdleTimerDisabled = true`，离开恢复

### 5.4 AI 解读（离线）



* `ai_digests['vol:<vid>']` → 本卷解读；`ai_digests['book:<bid>']` → 全经速览

* 弹窗结构照网站：标题行「✦ AI 解读」+ 右侧「🔊 朗读」；两个 tab；正文四段（【一句话主旨】【重点】【要点】【痛点】）

* 朗读前清洗：`【…】` → 「…」，去 `- ` 项目符号



***

## 6. 里程碑（建议顺序）



| 阶段 | 内容                                         | 状态            |
| -- | ------------------------------------------ | ------------- |
| M0 | 等 AI 解读 8,514 条全部完成（现在～7,4xx）              | 进行中（预计 12-31） |
| M1 | `build_ios_content.py` 生成 content.db + 校验  | 等 M0          |
| M2 | Xcode 工程骨架 + 数据层 + 首页 / 类目 / 书页 / 阅读页（纯文本） |               |
| M3 | 翻页（点 / 滑 / 键盘）+ 字号 + 夜间                    |               |
| M4 | 书签 / 笔记 / 进度                               |               |
| M5 | 全藏检索                                       |               |
| M6 | 朗读（音色 / 语速 / 预载 / 常亮）                      |               |
| M7 | AI 解读 + AI 朗读                              |               |
| M8 | UI 打磨、真机测试、App Store 打包（隐私：不收集数据）          |               |



***

## 7. 风险 / 注意



1. **需要 Mac + Xcode 编译**：Windows 这边能出数据包、脚本、源码；编译 / 签名 / 上架需要 Mac。

2. **包体**：content.db ≈120–135 MB；苹果再压后下载～100 MB，在 200 MB 蜂窝上限内。Bundle 内 sqlite 直接只读打开，首启无需解压 / 拷贝。

3. **朗读音色**：系统 TTS 中文音色因机型 / 系统已装语音而异，Siri 音色需用户在系统里自行下载。

4. **字号无限缩放**：做成无级（A-/A+ 步进 + 滑块），范围给宽（如 12–48 pt）。

5. **后续改内容**（补字 / 补录）：重跑打包脚本 → 换 content.db → 升版本号。

6. 内容全是古籍（公版），无版权问题。



```
```