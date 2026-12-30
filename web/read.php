<?php
/** 阅读页（按页） */
require __DIR__ . '/inc/helpers.php';

$pageId = (int)($_GET['page'] ?? 0);
$hl     = trim((string)($_GET['hl'] ?? ''));
if (mb_strlen($hl) > 80) $hl = mb_substr($hl, 0, 80);

$st = db()->prepare('SELECT p.id, p.book_id, p.volume_id, p.vseq, p.pseq, p.gseq, p.chars, p.content,
        b.title AS book_title, b.translator, b.category_id, b.volume_count, b.page_count AS book_pages, b.page_start, b.page_end,
        v.title AS vol_title, v.page_count AS vol_pages, c.name AS cat_name
    FROM pages p
    JOIN books b ON b.id = p.book_id
    JOIN volumes v ON v.id = p.volume_id
    JOIN categories c ON c.id = b.category_id
    WHERE p.id = ?');
$st->execute([$pageId]);
$page = $st->fetch();

if (!$page) {
    http_response_code(404);
    ?><!doctype html><html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>页面不存在 · 乾隆大藏经</title><link rel="stylesheet" href="/assets/style.css"></head>
    <body class="reader-body"><div class="empty-state"><p class="empty-ico">☸</p><h1>未找到这一页</h1><p><a class="btn" href="/">回到首页</a></p></div></body></html><?php
    exit;
}

$uid    = uid();
$pdo    = db();
$hasPrev = $page['id'] > $page['page_start'];
$hasNext = $page['id'] < $page['page_end'];

// 上一页 / 下一页是否跨卷
$prevVol = false; $nextVol = false;
if ($hasPrev) {
    $s = $pdo->prepare('SELECT pseq FROM pages WHERE id = ?');
    $s->execute([$page['id'] - 1]);
    $prevVol = ((int)$s->fetchColumn() === (int)$page['vol_pages']);
}
if ($hasNext) {
    $s = $pdo->prepare('SELECT pseq FROM pages WHERE id = ?');
    $s->execute([$page['id'] + 1]);
    $nextVol = ((int)$s->fetchColumn() === 1);
}

// 本页是否已收藏
$s = $pdo->prepare('SELECT 1 FROM bookmarks WHERE token = ? AND page_id = ?');
$s->execute([$uid, $page['id']]);
$isBm = (bool)$s->fetchColumn();

// 本经最近的书签（页首标签：一键跳回）
$s = $pdo->prepare('SELECT bm.page_id, p.vseq, p.pseq, v.title AS vol_title
    FROM bookmarks bm JOIN pages p ON p.id = bm.page_id JOIN volumes v ON v.id = p.volume_id
    WHERE bm.token = ? AND bm.book_id = ? ORDER BY bm.id DESC LIMIT 4');
$s->execute([$uid, $page['book_id']]);
$bmTabs = $s->fetchAll();

// 本页笔记
$s = $pdo->prepare('SELECT id, content, updated_at FROM notes WHERE token = ? AND page_id = ? ORDER BY id DESC LIMIT 1');
$s->execute([$uid, $page['id']]);
$note = $s->fetch();

$vlabel  = vol_label($page);
$isVolStart = ((int)$page['pseq'] === 1);
$bookTitle = $page['book_title'];

// —— SEO：canonical / 描述 / 结构化数据 ——
$pageUrl = 'https://www.cnfww.cn/read.php?page=' . (int)$page['id'];
$snippet = trim(preg_replace('/\s+/u', '', mb_substr($page['content'], 0, 64)));
$metaDesc = $bookTitle . ' ' . $vlabel . ' 第 ' . (int)$page['pseq'] . ' 页：' . $snippet . '……乾隆大藏经（龙藏）全文在线阅读，支持全藏检索、书签、笔记与语音朗读。';
$breadcrumbLd = [
    '@context' => 'https://schema.org',
    '@type' => 'BreadcrumbList',
    'itemListElement' => [
        ['@type' => 'ListItem', 'position' => 1, 'name' => '首页', 'item' => 'https://www.cnfww.cn/'],
        ['@type' => 'ListItem', 'position' => 2, 'name' => $page['cat_name'], 'item' => 'https://www.cnfww.cn/category.php?id=' . (int)$page['category_id']],
        ['@type' => 'ListItem', 'position' => 3, 'name' => $bookTitle, 'item' => 'https://www.cnfww.cn/book.php?id=' . (int)$page['book_id']],
        ['@type' => 'ListItem', 'position' => 4, 'name' => $vlabel . ' · 第 ' . (int)$page['pseq'] . ' 页'],
    ],
];
$chapterLd = [
    '@context' => 'https://schema.org',
    '@type' => 'Chapter',
    'name' => $vlabel . ' 第 ' . (int)$page['pseq'] . ' 页',
    'inLanguage' => 'zh-CN',
    'url' => $pageUrl,
    'isPartOf' => [
        '@type' => 'Book',
        'name' => $bookTitle,
        'url' => 'https://www.cnfww.cn/book.php?id=' . (int)$page['book_id'],
        'inLanguage' => 'zh-CN',
    ],
];
?>
<!doctype html>
<html lang="zh-CN" data-theme="light">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title><?= h($vlabel) ?> · 第 <?= (int)$page['pseq'] ?> 页 — <?= h($bookTitle) ?> · 乾隆大藏经</title>
<meta name="description" content="<?= h($metaDesc) ?>">
<meta name="keywords" content="<?= h($bookTitle . ',' . $vlabel . ',' . $page['cat_name'] . ',乾隆大藏经,佛经原文,在线阅读') ?>">
<link rel="canonical" href="<?= h($pageUrl) ?>">
<?php if ($hasPrev): ?><link rel="prev" href="https://www.cnfww.cn/read.php?page=<?= (int)$page['id'] - 1 ?>">
<?php endif; ?><?php if ($hasNext): ?><link rel="next" href="https://www.cnfww.cn/read.php?page=<?= (int)$page['id'] + 1 ?>">
<?php endif; ?><meta property="og:site_name" content="乾隆大藏经">
<meta property="og:locale" content="zh_CN">
<meta property="og:type" content="article">
<meta property="og:title" content="<?= h($vlabel) ?> · 第 <?= (int)$page['pseq'] ?> 页 — <?= h($bookTitle) ?> · 乾隆大藏经">
<meta property="og:description" content="<?= h($metaDesc) ?>">
<meta property="og:url" content="<?= h($pageUrl) ?>">
<meta name="twitter:card" content="summary">
<script type="application/ld+json"><?= json_encode($breadcrumbLd, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_HEX_TAG) ?></script>
<script type="application/ld+json"><?= json_encode($chapterLd, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_HEX_TAG) ?></script>
<meta name="theme-color" content="#f5f0e4">
<link rel="icon" href="data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'%3E%3Crect width='64' height='64' rx='12' fill='%239a4b2d'/%3E%3Ctext x='32' y='45' font-size='38' text-anchor='middle' fill='%23fff7e8' font-family='serif'%3E%E8%97%8F%3C/text%3E%3C/svg%3E">
<script>try{var t=localStorage.getItem('qld_theme');if(t==='night')document.documentElement.dataset.theme='night';}catch(e){}</script>
<link rel="stylesheet" href="/assets/style.css?v=20261230b">
</head>
<body class="reader-body" data-page-id="<?= (int)$page['id'] ?>" data-book-id="<?= (int)$page['book_id'] ?>"
      data-book-title="<?= h($bookTitle) ?>" data-vol-id="<?= (int)$page['volume_id'] ?>" data-vol-label="<?= h($vlabel) ?>" data-pseq="<?= (int)$page['pseq'] ?>">

<header class="reader-top">
  <div class="reader-top-inner">
    <a class="reader-back" href="<?= book_url((int)$page['book_id']) ?>#toc" title="返回目录">
      <span class="rb-arrow" aria-hidden="true">‹</span><span class="rb-title"><?= h($bookTitle) ?></span>
    </a>
    <div class="reader-pos" aria-live="polite">
      <span class="rp-vol"><?= h($vlabel) ?></span>
      <span class="rp-sep">·</span>
      <span class="rp-page">第 <?= (int)$page['pseq'] ?> / <?= (int)$page['vol_pages'] ?> 页</span>
    </div>
    <div class="reader-tools">
      <button class="tool-btn <?= $isBm ? 'on' : '' ?>" id="btnBm" type="button" aria-pressed="<?= $isBm ? 'true' : 'false' ?>">
        <span class="tb-ico" aria-hidden="true">🔖</span><span class="tb-label"><?= $isBm ? '已收藏' : '收藏本页' ?></span>
      </button>
      <button class="tool-btn" id="btnNote" type="button">
        <span class="tb-ico" aria-hidden="true">✎</span><span class="tb-label"><?= $note ? '编辑笔记' : '记笔记' ?></span>
      </button>
      <button class="tool-btn" id="btnTts" type="button" title="语音朗读本页">
        <span class="tb-ico" aria-hidden="true">🔊</span><span class="tb-label">朗读</span>
      </button>
      <button class="tool-btn" id="btnAi" type="button" title="AI 解读（本卷 / 全经）">
        <span class="tb-ico" aria-hidden="true">✦</span><span class="tb-label">AI 解读</span>
      </button>
      <a class="tool-btn" href="<?= book_url((int)$page['book_id']) ?>#toc">
        <span class="tb-ico" aria-hidden="true">☰</span><span class="tb-label">目录</span>
      </a>
    </div>
  </div>
</header>

<div class="reader-wrap">

  <nav class="crumbs reader-crumbs" aria-label="面包屑">
    <a href="/">首页</a><span class="crumb-sep">›</span>
    <a href="/category.php?id=<?= (int)$page['category_id'] ?>"><?= h($page['cat_name']) ?></a><span class="crumb-sep">›</span>
    <a href="<?= book_url((int)$page['book_id']) ?>"><?= h($bookTitle) ?></a><span class="crumb-sep">›</span>
    <span class="crumb-cur"><?= h($vlabel) ?> · 第 <?= (int)$page['pseq'] ?> 页</span>
  </nav>

  <?php if ($bmTabs): ?>
  <div class="bm-bar" aria-label="书签标签">
    <?php foreach ($bmTabs as $i => $t): ?>
      <?php $tl = vol_label($t); ?>
      <a class="bm-tab<?= $i === 0 ? ' bm-tab-main' : '' ?><?= (int)$t['page_id'] === (int)$page['id'] ? ' bm-tab-self' : '' ?>"
         href="<?= read_url((int)$t['page_id']) ?>"
         title="一键跳回书签页：<?= h($tl) ?> 第 <?= (int)$t['pseq'] ?> 页">
        <span class="bm-ico" aria-hidden="true">⚑</span>书签 · <?= h($tl) ?> 第 <?= (int)$t['pseq'] ?> 页
        <?php if ($i === 0): ?><span class="bm-jump">跳回 →</span><?php endif; ?>
      </a>
    <?php endforeach; ?>
    <a class="bm-more" href="/bookmarks.php">全部书签 →</a>
  </div>
  <?php endif; ?>

  <article class="sheet" id="sheet">
    <?php if ($isVolStart): ?>
      <header class="sheet-vol">
        <p class="sheet-bookname"><?= h($bookTitle) ?></p>
        <h1 class="sheet-voltitle"><?= h($page['vol_title']) ?></h1>
        <div class="sheet-orn" aria-hidden="true">卐</div>
      </header>
    <?php else: ?>
      <h1 class="sr-only"><?= h($bookTitle) ?> <?= h($vlabel) ?> 第 <?= (int)$page['pseq'] ?> 页</h1>
      <p class="sheet-running"><span><?= h($bookTitle) ?></span><span class="dot">·</span><span><?= h($vlabel) ?></span></p>
    <?php endif; ?>

    <div class="prose">
      <?php foreach (explode("\n", $page['content']) as $para): ?>
        <?php if (trim($para) === '') continue; ?>
        <p><?= $hl !== '' ? highlight($para, $hl) : h($para) ?></p>
      <?php endforeach; ?>
    </div>

    <footer class="sheet-foot">
      <span class="sf-left">
        <span>本卷第 <?= (int)$page['pseq'] ?> / <?= (int)$page['vol_pages'] ?> 页</span>
        <span class="font-ctl" role="group" aria-label="字号缩放">
          <button class="font-btn" id="fontDec" type="button" title="缩小字号" aria-label="缩小字号">A-</button>
          <button class="font-btn" id="fontReset" type="button" title="恢复默认字号" aria-label="恢复默认字号">A</button>
          <button class="font-btn" id="fontInc" type="button" title="放大字号" aria-label="放大字号">A+</button>
        </span>
      </span>
      <span>全书第 <?= (int)$page['gseq'] ?> / <?= (int)$page['book_pages'] ?> 页</span>
    </footer>
  </article>

  <?php if ($note): ?>
  <section class="note-card" id="myNote">
    <div class="note-head">
      <span class="note-title">✎ 我的笔记</span>
      <span class="note-time"><?= h(ago($note['updated_at'])) ?></span>
    </div>
    <div class="note-body"><?= nl2br(h($note['content'])) ?></div>
    <div class="note-actions">
      <button type="button" class="link-btn" data-note-edit>编辑</button>
      <button type="button" class="link-btn danger" data-note-del>删除</button>
    </div>
  </section>
  <?php endif; ?>

  <nav class="pager" aria-label="翻页">
    <?php if ($hasPrev): ?>
      <a class="pager-btn prev" href="<?= read_url((int)$page['id'] - 1, $hl) ?>">‹ <?= $prevVol ? '上一卷' : '上一页' ?></a>
    <?php else: ?>
      <span class="pager-btn disabled">‹ 上一页</span>
    <?php endif; ?>

    <div class="pager-mid">
      <div class="pager-count">第 <b><?= (int)$page['pseq'] ?></b> / <?= (int)$page['vol_pages'] ?> 页</div>
      <div class="pager-bar" aria-hidden="true"><span style="width:<?= round(100 * $page['gseq'] / max(1, $page['book_pages']), 2) ?>%"></span></div>
      <div class="pager-sub">全书进度 <?= (int)round(100 * $page['gseq'] / max(1, $page['book_pages'])) ?>%</div>
    </div>

    <?php if ($hasNext): ?>
      <a class="pager-btn next" href="<?= read_url((int)$page['id'] + 1, $hl) ?>"><?= $nextVol ? '下一卷' : '下一页' ?> ›</a>
    <?php else: ?>
      <span class="pager-btn disabled">下一页 ›</span>
    <?php endif; ?>
  </nav>

  <p class="reader-tip">点击屏幕两侧翻页 · 键盘← → 翻页 · 左右滑动翻页</p>
</div>

<div class="edge-hint edge-prev" aria-hidden="true">‹</div>
<div class="edge-hint edge-next" aria-hidden="true">›</div>

<dialog id="noteDialog" class="note-dialog" aria-labelledby="ndTitle">
  <form method="dialog" id="noteForm">
    <h3 class="nd-title" id="ndTitle">✎ 阅读笔记</h3>
    <p class="nd-ctx">《<?= h($bookTitle) ?>》· <?= h($vlabel) ?> · 第 <?= (int)$page['pseq'] ?> 页</p>
    <textarea id="noteText" rows="7" maxlength="4000" placeholder="写下这一页的感悟…"></textarea>
    <div class="nd-actions">
      <button type="button" class="btn ghost" id="noteCancel">取消</button>
      <button type="submit" class="btn primary" id="noteSave">保存笔记</button>
    </div>
  </form>
</dialog>

<dialog id="aiDialog" class="note-dialog ai-dialog" aria-labelledby="aiTitle">
  <div class="ai-wrap">
    <div class="ai-head">
      <h3 class="nd-title" id="aiTitle">✦ AI 解读</h3>
      <button type="button" class="btn ghost ai-read-btn" id="aiRead">🔊 朗读</button>
    </div>
    <p class="nd-ctx" id="aiCtx">《<?= h($bookTitle) ?>》· <?= h($vlabel) ?></p>
    <div class="ai-tabs" role="tablist" aria-label="解读范围">
      <button type="button" class="ai-tab on" data-scope="vol" role="tab" aria-selected="true">本卷解读</button>
      <button type="button" class="ai-tab" data-scope="book" role="tab" aria-selected="false">全经速览</button>
    </div>
    <div class="ai-body" id="aiBody"></div>
    <p class="ai-note">AI 解读仅供参考，请以经文原意为准</p>
    <div class="nd-actions">
      <button type="button" class="btn ghost" id="aiCopy">复制</button>
      <button type="button" class="btn primary" id="aiClose">关闭</button>
    </div>
  </div>
</dialog>

<div class="tts-bar" id="ttsBar" role="region" aria-label="语音朗读" hidden>
  <button class="tts-main" id="ttsToggle" type="button" aria-label="暂停朗读">⏸</button>
  <div class="tts-meta">
    <div class="tts-line"><span class="tts-state" id="ttsState">正在朗读</span><span class="tts-pos" id="ttsPos"></span></div>
    <div class="tts-track" aria-hidden="true"><span id="ttsFill"></span></div>
  </div>
  <button class="tts-chip" id="ttsRate" type="button" title="朗读语速">1×</button>
  <button class="tts-chip voice" id="ttsVoice" type="button" title="选择声音">声音</button>
  <button class="tts-chip on" id="ttsCont" type="button" title="读完本页自动翻到下一页继续朗读" aria-pressed="true">连读</button>
  <button class="tts-close" id="ttsStop" type="button" aria-label="停止朗读">✕</button>
</div>

<div class="tts-voices" id="ttsVoices" role="dialog" aria-label="选择朗读声音" hidden>
  <div class="tts-voices-head">选择声音</div>
  <div class="tts-voices-list" id="ttsVoiceList"></div>
  <p class="tts-voices-tip" id="ttsVoiceTip"></p>
</div>

<div id="toast" class="toast" role="status" aria-live="polite"></div>
<script src="/assets/app.js?v=20261230b"></script>
</body>
</html>