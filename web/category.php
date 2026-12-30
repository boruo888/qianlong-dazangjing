<?php
/** 分类经目列表 */
require __DIR__ . '/inc/layout.php';

$id = (int)($_GET['id'] ?? 0);
$st = db()->prepare('SELECT * FROM categories WHERE id = ?');
$st->execute([$id]);
$cat = $st->fetch();
if (!$cat) {
    http_response_code(404);
    render_header(['title' => '类目不存在', 'robots' => 'noindex,follow', 'canonical' => '']);
    echo '<div class="empty-state"><p class="empty-ico">☸</p><h1>未找到这个类目</h1><p><a class="btn" href="/">回到首页</a></p></div>';
    render_footer();
    exit;
}

$isFamous = !empty($cat['is_featured']);

$page  = max(1, (int)($_GET['page'] ?? 1));
$per   = 60;
if ($isFamous) {
    $st = db()->query('SELECT b.id, b.book_no, b.title, b.translator, b.volume_count, b.page_count, b.char_count, b.page_start, f.short_name
        FROM famous_books f JOIN books b ON b.id = f.book_id ORDER BY f.sort');
    $books = $st->fetchAll();
    $total = count($books);
} else {
    $total = (int)$cat['book_count'];
}
$pages = max(1, (int)ceil($total / $per));
if ($page > $pages) $page = $pages;
$off   = ($page - 1) * $per;

if (!$isFamous) {
    $st = db()->prepare('SELECT id, book_no, title, translator, volume_count, page_count, char_count FROM books WHERE category_id = ? ORDER BY id LIMIT ? OFFSET ?');
    $st->bindValue(1, $id, PDO::PARAM_INT);
    $st->bindValue(2, $per, PDO::PARAM_INT);
    $st->bindValue(3, $off, PDO::PARAM_INT);
    $st->execute();
    $books = $st->fetchAll();
}

$mkPage = function (int $n) use ($id): string {
    return abs_url('/category.php?id=' . $id . ($n > 1 ? '&page=' . $n : ''));
};
$catDesc = $cat['name'] . '：' . cat_desc($cat['name']) . '。共 ' . num($cat['book_count']) . ' 部、' . num($cat['volume_count']) . ' 卷、约 ' . num((int)round($cat['char_count'] / 10000)) . ' 万字，乾隆大藏经（龙藏）全文在线阅读。';

render_header([
    'title' => $cat['name'] . ($page > 1 ? '（第 ' . $page . ' 页）' : ''),
    'active' => 'index',
    'desc' => $catDesc,
    'keywords' => $cat['name'] . ',乾隆大藏经,' . $cat['name'] . '经典,龙藏,大藏经,佛经原文',
    'canonical' => $mkPage($page),
    'prev' => $page > 1 ? $mkPage($page - 1) : '',
    'next' => $page < $pages ? $mkPage($page + 1) : '',
    'jsonld' => [
        breadcrumb_ld([['首页', 'https://www.cnfww.cn/'], [$cat['name'], $mkPage(1)]]),
        [
            '@context' => 'https://schema.org',
            '@type' => 'CollectionPage',
            'name' => $cat['name'] . ' · 乾隆大藏经',
            'url' => $mkPage($page),
            'description' => $catDesc,
            'inLanguage' => 'zh-CN',
            'isPartOf' => ['@type' => 'WebSite', 'name' => '乾隆大藏经 · 在线阅读', 'url' => 'https://www.cnfww.cn/'],
        ],
    ],
]);
?>
<nav class="crumbs" aria-label="面包屑">
  <a href="/">首页</a><span class="crumb-sep">›</span><span class="crumb-cur"><?= h($cat['name']) ?></span>
</nav>

<header class="cat-head<?= $isFamous ? ' cat-head-famous' : '' ?>">
  <p class="cat-head-kicker"><?= $isFamous ? '常读经典 · 最常诵读的名篇' : '全藏类目 · 第 ' . (int)$cat['sort'] . ' 类' ?></p>
  <h1 class="cat-head-title"><?= h($cat['name']) ?></h1>
  <p class="cat-head-desc"><?= h(cat_desc($cat['name'])) ?></p>
  <p class="cat-head-meta">
    <span><b><?= num($cat['book_count']) ?></b> 部</span>
    <span><b><?= num($cat['volume_count']) ?></b> 卷</span>
    <span><b><?= num($cat['page_count']) ?></b> 页</span>
    <span><b><?= num(round($cat['char_count'] / 10000)) ?></b> 万字</span>
  </p>
</header>

<section class="book-list" aria-label="经目列表">
<?php foreach ($books as $b): ?>
  <?php /* 常读经典：单卷直达阅读页；分卷的（如地藏经卷上/卷下）先到书页选卷 */ ?>
  <?php $rowHref = $isFamous ? ((int)$b['volume_count'] > 1 ? book_url((int)$b['id']) : read_url((int)$b['page_start'])) : book_url((int)$b['id']); ?>
  <a class="book-row" href="<?= $rowHref ?>">
    <span class="book-no"><?= h($b['book_no']) ?></span>
    <span class="book-main">
      <span class="book-title"><?php if ($isFamous && !empty($b['short_name'])): ?><span class="book-short"><?= h($b['short_name']) ?></span><?php endif; ?><?= h($b['title']) ?></span>
      <?php if ($b['translator'] !== ''): ?><span class="book-sub"><?= h($b['translator']) ?></span><?php endif; ?>
    </span>
    <span class="book-meta"><?= num($b['volume_count']) ?> 卷<span class="dot">·</span><?= $isFamous ? num($b['char_count']) . ' 字' : num(round($b['char_count'] / 10000)) . ' 万字' ?></span>
    <span class="book-chev" aria-hidden="true">›</span>
  </a>
<?php endforeach; ?>
</section>

<?= pager('/category.php?id=' . $id, $page, $pages) ?>

<?php render_footer(); ?>