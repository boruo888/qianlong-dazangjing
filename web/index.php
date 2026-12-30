<?php
/** 首页：全藏类目总览 */
require __DIR__ . '/inc/layout.php';

$s    = site_stats();
$cats = db()->query('SELECT * FROM categories ORDER BY sort, id')->fetchAll();

// 每类取前三部经名做预览
$preview = [];
foreach (db()->query('SELECT category_id, title FROM books ORDER BY id')->fetchAll() as $b) {
    $cid = (int)$b['category_id'];
    if (count($preview[$cid] ?? []) < 3) $preview[$cid][] = $b['title'];
}
// 常读经典：取前三个短名（心经 · 金刚经 · 阿弥陀经）
$famousPreview = db()->query('SELECT f.short_name FROM famous_books f ORDER BY f.sort LIMIT 3')->fetchAll(PDO::FETCH_COLUMN);
$origCatCount = count(array_filter($cats, function ($c) { return empty($c['is_featured']); }));

$HOT = ['般若', '菩提心', '如是我闻', '观世音', '涅槃', '阿弥陀佛', '五蕴', '布施'];

$siteLd = [
    '@context' => 'https://schema.org',
    '@type' => 'WebSite',
    'name' => '乾隆大藏经 · 在线阅读',
    'alternateName' => '乾隆大藏经（龙藏）全文在线阅读',
    'url' => 'https://www.cnfww.cn/',
    'inLanguage' => 'zh-CN',
    'description' => '乾隆大藏经（龙藏）全文在线阅读：' . num($s['books']) . ' 部经、' . num($s['vols']) . ' 卷、约 ' . num(round($s['chars'] / 10000)) . ' 万字，支持全藏检索、书签、笔记与语音朗读。',
    'potentialAction' => [
        '@type' => 'SearchAction',
        'target' => ['@type' => 'EntryPoint', 'urlTemplate' => 'https://www.cnfww.cn/search.php?q={search_term_string}'],
        'query-input' => 'required name=search_term_string',
    ],
];

render_header([
    'active' => 'index',
    'canonical' => 'https://www.cnfww.cn/',
    'keywords' => '乾隆大藏经,龙藏,大藏经,大藏经在线阅读,佛经,佛经原文,乾隆大藏经全文,大般若波罗蜜多经,经藏,律藏,论藏',
    'jsonld' => [$siteLd],
]);
?>

<section class="hero">
  <div class="hero-inner">
    <p class="hero-kicker">清 · 龙藏 · 全藏在线阅读</p>
    <h1 class="hero-title">乾隆大藏经</h1>
    <p class="hero-sub">雍正十一年至乾隆三年敕修 · 又称《清藏》或《龙藏》</p>
    <form class="hero-search" action="/search.php" method="get" role="search">
      <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="11" cy="11" r="7" fill="none" stroke="currentColor" stroke-width="2"/><path d="M20 20l-3.8-3.8" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
      <input type="search" name="q" placeholder="在全藏 <?= num(round($s['chars'] / 10000)) ?> 万字中检索经文…" autocomplete="off" aria-label="全藏检索">
      <button type="submit">开始检索</button>
    </form>
    <div class="hot-terms">
      <span>试搜：</span>
      <?php foreach ($HOT as $t): ?><a href="/search.php?q=<?= rawurlencode($t) ?>"><?= h($t) ?></a><?php endforeach; ?>
    </div>
  </div>
</section>

<div id="continueCard" class="continue-card" hidden>
  <span class="continue-ico" aria-hidden="true">❖</span>
  <div class="continue-main">
    <p class="continue-kicker">继续上次阅读</p>
    <p class="continue-title" id="continueTitle"></p>
  </div>
  <a class="continue-btn" id="continueLink" href="#">接着读 →</a>
</div>

<section class="stat-strip" aria-label="全藏统计">
  <div class="stat"><b><?= num($s['books']) ?></b><span>部经</span></div>
  <div class="stat"><b><?= num($s['vols']) ?></b><span>卷</span></div>
  <div class="stat"><b><?= num($s['pages']) ?></b><span>页</span></div>
  <div class="stat"><b><?= num(round($s['chars'] / 10000)) ?></b><span>万字</span></div>
</section>

<section class="section">
  <div class="sec-head">
    <h2>全藏类目</h2>
    <p>依原分类 17 部类 · 另设「常读经典」</p>
  </div>
  <div class="cat-grid">
    <?php foreach ($cats as $i => $c): ?>
      <?php $isFamous = !empty($c['is_featured']); $peek = $isFamous ? $famousPreview : ($preview[(int)$c['id']] ?? []); ?>
      <a class="cat-card<?= $isFamous ? ' cat-card-famous' : '' ?>" href="<?= cat_url((int)$c['id']) ?>">
        <span class="cat-idx"><?= str_pad((string)($i + 1), 2, '0', STR_PAD_LEFT) ?></span>
        <h3 class="cat-name"><?= h($c['name']) ?></h3>
        <p class="cat-desc"><?= h(cat_desc($c['name'])) ?></p>
        <p class="cat-meta"><b><?= num($c['book_count']) ?></b> 部 · <b><?= num($c['volume_count']) ?></b> 卷 · <b><?= num(round($c['char_count'] / 10000)) ?></b> 万字</p>
        <p class="cat-peek"><?= h(implode(' · ', $peek)) ?></p>
        <span class="cat-arrow" aria-hidden="true">→</span>
      </a>
    <?php endforeach; ?>
  </div>
</section>

<?php render_footer(); ?>