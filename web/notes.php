<?php
/** 我的笔记 */
require __DIR__ . '/inc/layout.php';

$uid = uid();
$st = db()->prepare('SELECT n.id, n.page_id, n.content, n.created_at, n.updated_at, p.vseq, p.pseq,
        b.title AS btitle, v.title AS vtitle
    FROM notes n
    JOIN pages p ON p.id = n.page_id
    JOIN books b ON b.id = p.book_id
    JOIN volumes v ON v.id = p.volume_id
    WHERE n.token = ? ORDER BY n.updated_at DESC, n.id DESC LIMIT 300');
$st->execute([$uid]);
$rows = $st->fetchAll();

render_header(['title' => '我的笔记', 'active' => 'notes', 'robots' => 'noindex,nofollow', 'canonical' => '']);
?>
<header class="list-head">
  <p class="list-kicker">阅读记录</p>
  <h1 class="list-title">我的笔记</h1>
  <p class="list-sub">共 <?= count($rows) ?> 条笔记 · 按页记下感悟，可随时跳转回原文</p>
</header>

<?php if (!$rows): ?>
  <div class="empty-state">
    <p class="empty-ico">✎</p>
    <h2>还没有笔记</h2>
    <p>阅读时点击右上角的「记笔记」，就可以为当前这一页写下感悟；笔记会出现在这里，可跳转回原页。</p>
    <p><a class="btn primary" href="/">去读一部经 →</a></p>
  </div>
<?php else: ?>
  <section class="note-list" aria-label="笔记列表">
    <?php foreach ($rows as $r): ?>
      <?php $vl = vol_label(['vol_title' => $r['vtitle'], 'vseq' => $r['vseq']]); ?>
      <article class="note-item" data-id="<?= (int)$r['id'] ?>">
        <a class="note-item-head" href="<?= read_url((int)$r['page_id']) ?>">
          <span class="note-item-book"><?= h($r['btitle']) ?></span>
          <span class="note-item-loc"><?= h($vl) ?> · 第 <?= (int)$r['pseq'] ?> 页</span>
        </a>
        <div class="note-item-body"><?= nl2br(h($r['content'])) ?></div>
        <div class="note-item-foot">
          <span class="note-item-time"><?= h(ago($r['updated_at'])) ?> · <?= h(date('Y-m-d H:i', strtotime($r['updated_at']))) ?></span>
          <span class="note-item-actions">
            <a class="link-btn" href="<?= read_url((int)$r['page_id']) ?>">跳转原文 →</a>
            <button class="link-btn danger" type="button" data-del-note="<?= (int)$r['id'] ?>" data-page="<?= (int)$r['page_id'] ?>">删除</button>
          </span>
        </div>
      </article>
    <?php endforeach; ?>
  </section>
<?php endif; ?>

<?php render_footer(); ?>