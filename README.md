# 乾隆大藏经 · 在线阅读（网站 + Android + iOS 离线 App）

《乾隆大藏经》（清·龙藏）的在线阅读项目，包含一个 MySQL/PHP 网站与两个完全离线的手机 App（Android / iOS）。
线上站点：<https://www.cnfww.cn/>

> 全藏共分正藏和续藏两类，正藏共 485 函；收录 1,592 部经、6,917 卷、约 5,701 万字。

## 功能

**网站（web/）**

- 全藏类目：17 个原部类 + 「常读经典」19 部单列
- 全藏全文检索（自建倒排索引）
- 阅读页：点击屏幕两侧翻页 / 键盘 ← → / 手机左右滑动；A- / A / A+ 无限字号缩放；日间 / 夜间模式
- 按页书签（页首标签一键跳回，跨会话保存）
- 按页阅读笔记（列表可跳转 / 删除）
- 语音朗读（Web Speech，音色选择、语速最高 3×、自动预取下一页、手机屏幕常亮）
- ✦ AI 解读：按卷「本卷解读」与按经「全经速览」，SSE 流式输出，结果入库缓存（`ai_digests`）
- 响应式布局，PC / 移动端自适应；SEO（canonical、JSON-LD、sitemap 所需元数据）

**Android App（android/）** — Kotlin + Jetpack Compose

- 完全离线：内置 `assets/content.db`（SQLite，与 iOS 同一份）
- 与网站 1:1：首页 / 类目 / 书页 / 阅读页 / 全藏检索 / 书签 / 笔记 / AI 解读 / 朗读 / 设置
- 朗读调用系统 TTS（不内置语音包）：音色、语速、连读、跨页续读
- 随机仿手写「藏」字图标、夜间模式、字号缩放

**iOS App（ios/）** — SwiftUI

- 与 Android 同样的完全离线结构与功能（content.db、检索、书签、笔记、朗读、AI 解读）

## 目录结构

```
web/                    网站源码（PHP + MySQL）
  index.php             首页（类目总览、搜索框、统计）
  category.php          类目页 / 常读经典
  book.php              书详情（选卷）
  read.php              阅读页（翻页 / 书签 / 笔记 / 朗读 / AI 解读弹窗）
  search.php            全藏检索
  bookmarks.php         书签列表
  notes.php             笔记列表
  404.php
  inc/                  helpers.php、layout.php（公共页头页脚 / SEO）、
                        db.php（读取 config.local.php）、config.example.php
  api/                  ai.php（AI 解读 SSE）、bookmark.php、note.php
  assets/               style.css、app.js
  schema.sql            数据库结构（需自行导入）
android/                Android 工程（Kotlin + Jetpack Compose）
  app/src/main/java/cn/cnfww/qld/…   源码
  app/src/main/res/…                 资源（含图标）
  icon_build/                        图标源图
  README.md                          开发与构建说明
ios/                    iOS 工程（SwiftUI）
  QldApp/…             源码（Core / Views / Models / Theme）
  project.yml          xcodegen 工程描述
  DESIGN.md            设计说明
  README.md
```

## 快速开始

### 网站

1. 建一个 MySQL 数据库（utf8mb4），导入结构：`mysql -u<user> -p <db> < web/schema.sql`
2. 把 `web/inc/config.example.php` 复制为 `web/inc/config.local.php`，填入数据库信息
   （以及可选的 AI 解读接口 `ai_api_base` / `ai_api_key` / `ai_model`，OpenAI 兼容的 `/chat/completions`）
3. 将 `web/` 部署到 PHP 站点根目录（Apache 可直接用自带 `.htaccess`）
4. 经文数据（`categories` / `books` / `volumes` / `pages` / `search_terms` / `search_uni` 的内容）不随仓库提供，请自行整理导入

> `web/inc/config.local.php` 已被 `.gitignore` 排除，切勿提交真实凭据。

### Android

1. 准备 `content.db`（与 iOS 共用同一份 SQLite 结构，见 `android/README.md`），放到 `android/app/src/main/assets/content.db`
2. 用 Android Studio 打开 `android/` 构建（compileSdk 36、Kotlin 1.9.24、Compose BOM 2024.06.00）

### iOS

1. 把 `content.db` 放到 `ios/QldApp/Resources/content.db`
2. `xcodegen generate`（或直接用 Xcode 打开生成的工程）后编译

## 开源范围与安全说明

本仓库**只包含阅读端的应用源码**（网站前端 + 两个 App），不包含任何站点运营/管理内容：

- 不包含网站部署、上传、同步等运维脚本
- 不包含数据库、FTP、服务器等任何凭据（仓库中的 `web/inc/db.php` 改为读取不入库的 `config.local.php`）
- 不包含 AI 接口 Key 等密钥（AI 配置从本地配置读取）
- 不包含数据导入 / 探针脚本与日志
- 不包含经文数据 `content.db`、APK 等大文件

## 数据与声明

- 经文原文为《乾隆大藏经》（清·龙藏）古籍公版文本，仅供学习阅览
- AI 解读由大模型生成，仅供参考，请以经文原意为准

## License

代码以 MIT 协议开源，详见 [LICENSE](LICENSE)。
经文原文属公有领域古籍，不受本协议限制。