<?php
/** 公共页头 / 页脚 */
declare(strict_types=1);
require_once __DIR__ . '/helpers.php';

function site_stats(): array
{
    static $s = null;
    if ($s === null) {
        $r = db()->query('SELECT SUM(book_count) b, SUM(volume_count) v, SUM(char_count) c, SUM(page_count) p FROM categories WHERE is_featured = 0')->fetch();
        $s = ['books' => (int)$r['b'], 'vols' => (int)$r['v'], 'chars' => (int)$r['c'], 'pages' => (int)$r['p']];
    }
    return $s;
}

/** 绝对地址 */
function abs_url(string $path): string
{
    return 'https://www.cnfww.cn' . $path;
}

/** 当前页默认 canonical（去掉 hl 等非规范参数） */
function default_canonical(): string
{
    $path = (string)(parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/');
    if ($path === '/' || $path === '/index.php') return 'https://www.cnfww.cn/';
    $qs = $_GET;
    unset($qs['hl']);
    $q = $qs ? http_build_query($qs) : '';
    return 'https://www.cnfww.cn' . $path . ($q !== '' ? '?' . $q : '');
}

/** 输出 JSON-LD 结构化数据 */
function jsonld_tags(array $blocks): void
{
    foreach ($blocks as $b) {
        if (!$b) continue;
        echo '<script type="application/ld+json">'
            . json_encode($b, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_HEX_TAG)
            . "</script>\n";
    }
}

/** 面包屑结构化数据：$items = [[名称, 链接|null], ...] */
function breadcrumb_ld(array $items): array
{
    $list = [];
    foreach ($items as $i => $it) {
        $e = ['@type' => 'ListItem', 'position' => $i + 1, 'name' => (string)$it[0]];
        if (!empty($it[1])) $e['item'] = (string)$it[1];
        $list[] = $e;
    }
    return ['@context' => 'https://schema.org', '@type' => 'BreadcrumbList', 'itemListElement' => $list];
}

/**
 * 页头
 * 可选：title, q, active, body_class, desc, keywords, robots, canonical, og_type, jsonld[], prev, next
 */
function render_header(array $o = []): void
{
    $active = $o['active'] ?? current_page();
    $q      = $o['q'] ?? '';
    $title  = $o['title'] ?? '';
    $desc   = $o['desc'] ?? '乾隆大藏经（龙藏）全文在线阅读：十七大类目、约 5700 万字原文，支持全藏检索、按页书签、阅读笔记、语音朗读，电脑手机自适应。';
    $full   = $title !== '' ? $title . ' · 乾隆大藏经' : '乾隆大藏经 · 在线阅读';
    $bodyClass = $o['body_class'] ?? '';
    $canonical = array_key_exists('canonical', $o) ? (string)$o['canonical'] : default_canonical();
    $robots  = $o['robots'] ?? '';
    $ogType  = $o['og_type'] ?? 'website';
    $keywords = $o['keywords'] ?? '';
    $jsonld  = $o['jsonld'] ?? [];
    $prevUrl = $o['prev'] ?? '';
    $nextUrl = $o['next'] ?? '';
    ?>
<!doctype html>
<html lang="zh-CN" data-theme="light">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title><?= h($full) ?></title>
<meta name="description" content="<?= h($desc) ?>">
<?php if ($keywords !== ''): ?><meta name="keywords" content="<?= h($keywords) ?>">
<?php endif; ?><?php if ($robots !== ''): ?><meta name="robots" content="<?= h($robots) ?>">
<?php endif; ?><?php if ($canonical !== ''): ?><link rel="canonical" href="<?= h($canonical) ?>">
<?php endif; ?><?php if ($prevUrl !== ''): ?><link rel="prev" href="<?= h($prevUrl) ?>">
<?php endif; ?><?php if ($nextUrl !== ''): ?><link rel="next" href="<?= h($nextUrl) ?>">
<?php endif; ?><meta property="og:site_name" content="乾隆大藏经">
<meta property="og:locale" content="zh_CN">
<meta property="og:type" content="<?= h($ogType) ?>">
<meta property="og:title" content="<?= h($full) ?>">
<meta property="og:description" content="<?= h($desc) ?>">
<?php if ($canonical !== ''): ?><meta property="og:url" content="<?= h($canonical) ?>">
<?php endif; ?><meta name="twitter:card" content="summary">
<meta name="twitter:title" content="<?= h($full) ?>">
<meta name="twitter:description" content="<?= h($desc) ?>">
<?php jsonld_tags($jsonld); ?>
<meta name="theme-color" content="#f5f0e4">
<link rel="icon" href="data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'%3E%3Crect width='64' height='64' rx='12' fill='%239a4b2d'/%3E%3Ctext x='32' y='45' font-size='38' text-anchor='middle' fill='%23fff7e8' font-family='serif'%3E%E8%97%8F%3C/text%3E%3C/svg%3E">
<script>try{var t=localStorage.getItem('qld_theme');if(t==='night')document.documentElement.dataset.theme='night';}catch(e){}</script>
<link rel="stylesheet" href="/assets/style.css?v=20261230b">
</head>
<body class="<?= h($bodyClass) ?>" <?= $o['body_attrs'] ?? '' ?>>
<header class="topbar">
  <div class="topbar-inner">
    <a class="brand" href="/" aria-label="乾隆大藏经 首页">
      <span class="brand-seal" aria-hidden="true">藏</span>
      <span class="brand-text"><span class="brand-name">乾隆大藏经</span><span class="brand-sub">在线阅读</span></span>
    </a>
    <form class="search-box" action="/search.php" method="get" role="search">
      <svg class="search-ico" viewBox="0 0 24 24" aria-hidden="true"><circle cx="11" cy="11" r="7" fill="none" stroke="currentColor" stroke-width="2"/><path d="M20 20l-3.8-3.8" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
      <input type="search" name="q" value="<?= h($q) ?>" placeholder="全藏检索 · 经名或经文" autocomplete="off" enterkeyhint="search" aria-label="全藏检索">
      <button type="submit" class="search-go">检索</button>
    </form>
    <nav class="topnav" aria-label="主导航">
      <a href="/" class="<?= $active === 'index' ? 'on' : '' ?>">首页</a>
      <a href="/bookmarks.php" class="<?= $active === 'bookmarks' ? 'on' : '' ?>">书签</a>
      <a href="/notes.php" class="<?= $active === 'notes' ? 'on' : '' ?>">笔记</a>
      <button class="theme-btn" id="themeBtn" type="button" aria-label="切换日间/夜间" title="日间 / 夜间">☾</button>
    </nav>
  </div>
</header>
<main class="page">
<?php
}

function render_footer(): void
{
    $s = site_stats();
    ?>
</main>
<footer class="site-foot">
  <div class="foot-inner">
    <p class="foot-seal" aria-hidden="true">乾隆大藏经</p>
    <p class="foot-sub">全藏共分正藏和续藏两类  正藏共485函</p>
    <p class="foot-tip">欢迎提出宝贵意见 ❖ 运维微信：WZJJKFQ</p>
  </div>
</footer>
<div id="toast" class="toast" role="status" aria-live="polite"></div>
<script src="/assets/app.js?v=20261230b"></script>
</body>
</html>
<?php
}