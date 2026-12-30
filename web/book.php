<?php
/** 经书详情 & 目录 */
require __DIR__ . '/inc/layout.php';

$id = (int)($_GET['id'] ?? 0);
$st = db()->prepare('SELECT b.*, c.name AS cat_name, c.sort AS cat_sort FROM books b JOIN categories c ON c.id = b.category_id WHERE b.id = ?');
$st->execute([$id]);
$book = $st->fetch();

if (!$book) {
    http_response_code(404);
    render_header(['title' => '经书不存在', 'robots' => 'noindex,follow', 'canonical' => '']);
    echo '<div class="empty-state"><p class="empty-ico">☸</p><h1>未找到这部经</h1><p><a class="btn" href="/">回到首页</a></p></div>';
    render_footer();
    exit;
}

$st = db()->prepare('SELECT id, seq, title, char_count, page_start, page_count FROM volumes WHERE book_id = ? ORDER BY seq');
$st->execute([$id]);
$vols = $st->fetchAll();

$bookUrl = abs_url(book_url((int)$book['id']));
$catUrl  = abs_url(cat_url((int)$book['category_id']));
$bookDesc = $book['title'] . '（' . $book['cat_name'] . '）'
    . ($book['translator'] !== '' ? '，' . $book['translator'] : '')
    . '。全 ' . num($book['volume_count']) . ' 卷、' . num($book['page_count']) . ' 页、约 ' . num((int)round($book['char_count'] / 10000)) . ' 万字，'
    . '乾隆大藏经（龙藏）全文在线阅读，可全文检索、加书签、记笔记、语音朗读。';

$bookLd = [
    '@context' => 'https://schema.org',
    '@type' => 'Book',
    'name' => $book['title'],
    'url' => $bookUrl,
    'inLanguage' => 'zh-CN',
    'description' => $bookDesc,
    'numberOfPages' => (int)$book['page_count'],
    'isPartOf' => ['@type' => 'BookSeries', 'name' => '乾隆大藏经（龙藏）', 'url' => 'https://www.cnfww.cn/'],
];
if ($book['translator'] !== '') $bookLd['translator'] = ['@type' => 'Person', 'name' => $book['translator']];

render_header([
    'title' => $book['title'],
    'active' => 'index',
    'body_class' => 'book-body',
    'body_attrs' => 'data-book-id="' . (int)$book['id'] . '"',
    'desc' => $bookDesc,
    'keywords' => $book['title'] . ',' . $book['cat_name'] . ',乾隆大藏经,龙藏,' . ($book['translator'] !== '' ? $book['translator'] . ',' : '') . '佛经原文,在线阅读',
    'og_type' => 'book',
    'canonical' => $bookUrl,
    'jsonld' => [
        breadcrumb_ld([['首页', 'https://www.cnfww.cn/'], [$book['cat_name'], $catUrl], [$book['title'], $bookUrl]]),
        $bookLd,
    ],
]);
?>
<nav class="crumbs" aria-label="面包屑">
  <a href="/">首页</a><span class="crumb-sep">›</span>
  <a href="<?= cat_url((int)$book['category_id']) ?>"><?= h($book['cat_name']) ?></a><span class="crumb-sep">›</span>
  <span class="crumb-cur"><?= h($book['title']) ?></span>
</nav>

<header class="book-head">
  <p class="book-head-kicker"><?= h($book['cat_name']) ?> · 第 <?= h($book['book_no']) ?> 部</p>
  <h1 class="book-head-title"><?= h($book['title']) ?></h1>
  <?php if ($book['translator'] !== ''): ?><p class="book-head-trans"><?= h($book['translator']) ?></p><?php endif; ?>
  <p class="book-head-stats">
    <span><b><?= num($book['volume_count']) ?></b> 卷</span>
    <span><b><?= num($book['page_count']) ?></b> 页</span>
    <span><b><?= num(round($book['char_count'] / 10000)) ?></b> 万字</span>
  </p>
  <div class="book-actions">
    <a class="btn primary" href="/read.php?page=<?= (int)$book['page_start'] ?>">开始阅读</a>
    <a class="btn ghost" id="bookContinue" href="#" hidden>继续上次阅读</a>
    <a class="btn ghost" href="#toc">目录</a>
  </div>
</header>

<section class="toc-section" id="toc">
  <div class="toc-head">
    <h2>目录</h2>
    <span>共 <?= num($book['volume_count']) ?> 卷</span>
  </div>
  <ol class="toc-list">
    <?php foreach ($vols as $i => $v): ?>
      <li>
        <a class="toc-item" href="/read.php?page=<?= (int)$v['page_start'] ?>">
          <span class="toc-seq"><?= str_pad((string)($i + 1), 3, '0', STR_PAD_LEFT) ?></span>
          <span class="toc-title"><?= h($v['title']) ?></span>
          <span class="toc-pages"><?= (int)$v['page_count'] ?> 页</span>
        </a>
      </li>
    <?php endforeach; ?>
  </ol>
</section>

<?php render_footer(); ?>