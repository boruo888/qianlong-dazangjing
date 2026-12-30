<?php
/** 我的书签 */
require __DIR__ . '/inc/layout.php';

$uid = uid();
$st = db()->prepare('SELECT bm.id, bm.page_id, bm.created_at, p.vseq, p.pseq, p.content,
        b.title AS btitle, v.title AS vtitle
    FROM bookmarks bm
    JOIN pages p ON p.id = bm.page_id
    JOIN books b ON b.id = p.book_id
    JOIN volumes v ON v.id = p.volume_id
    WHERE bm.token = ? ORDER BY bm.id DESC LIMIT 300');
$st->execute([$uid]);
$rows = $st->fetchAll();

render_header(['title' => '我的书签', 'active' => 'bookmarks', 'robots' => 'noindex,nofollow', 'canonical' => '']);
?>
<header class="list-head">
  <p class="list-kicker">阅读记录</p>
  <h1 class="list-title">我的书签</h1>
  <p class="list-sub">共 <?= count($rows) ?> 个书签 · 按页收藏，跨会话保存于本站数据库</p>
</header>

<?php if (!$rows): ?>
  <div class="empty-state">
    <p class="empty-ico">⚑</p>
    <h2>还没有书签</h2>
    <p>阅读时点击右上角的「收藏本页」，这一页就会出现书签；页首的书签标签可一键跳回。</p>
    <p><a class="btn primary" href="/">去挑选一部经 →</a></p>
  </div>
<?php else: ?>
  <section class="bm-list" aria-label="书签列表">
    <?php foreach ($rows as $r): ?>
      <?php $vl = vol_label(['vol_title' => $r['vtitle'], 'vseq' => $r['vseq']]); ?>
      <article class="bm-card" data-page="<?= (int)$r['page_id'] ?>">
        <a class="bm-card-main" href="<?= read_url((int)$r['page_id']) ?>">
          <span class="bm-card-book"><?= h($r['btitle']) ?></span>
          <span class="bm-card-loc"><?= h($vl) ?> · 第 <?= (int)$r['pseq'] ?> 页</span>
          <p class="bm-card-snip"><?= h(mb_substr(str_replace("\n", ' ', $r['content']), 0, 90)) ?>…</p>
        </a>
        <div class="bm-card-side">
          <span class="bm-card-time"><?= h(ago($r['created_at'])) ?></span>
          <a class="link-btn" href="<?= read_url((int)$r['page_id']) ?>">前往阅读 →</a>
          <button class="link-btn danger" type="button" data-del-bm="<?= (int)$r['page_id'] ?>">删除</button>
        </div>
      </article>
    <?php endforeach; ?>
  </section>
<?php endif; ?>

<?php render_footer(); ?>