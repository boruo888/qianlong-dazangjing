<?php
/** 全藏检索：二元组倒排索引交集 + 原文校验 */
require __DIR__ . '/inc/layout.php';

$qRaw  = trim((string)($_GET['q'] ?? ''));
$q     = norm_text($qRaw);
$pageNo = max(1, (int)($_GET['page'] ?? 1));
$per   = 20;

$t0 = microtime(true);
$total = 0;
$ids = [];
$matched = [];
$err = '';
$titleHits = [];
$qLen = mb_strlen($q);

/** 解压 + varint 解码倒排列表（库中为 zlib 原始数据） */
function decode_postings(string $blob): array
{
    $raw = @gzuncompress($blob);
    if ($raw === false) return [];
    $out = [];
    $n = strlen($raw);
    $i = 0;
    $cur = 0;
    while ($i < $n) {
        $shift = 0;
        $val = 0;
        do {
            $b = ord($raw[$i++]);
            $val |= ($b & 0x7f) << $shift;
            $shift += 7;
        } while ($b & 0x80);
        $cur += $val;
        $out[] = $cur;
    }
    return $out;
}

/** 从原文中截取匹配片段并高亮 */
function make_snippet(string $content, string $q): string
{
    $pos = mb_strpos($content, $q);
    if ($pos !== false) {
        $start = max(0, $pos - 42);
        $s = mb_substr($content, $start, 42 + mb_strlen($q) + 70);
        $s = str_replace(["\n", "\r"], ' ', $s);
        $e = h($s);
        $qe = h($q);
        return str_replace($qe, '<mark class="hl">' . $qe . '</mark>', $e);
    }
    // 原文因标点断开时：用规范化的文本截取
    $norm = norm_text($content);
    $p = mb_strpos($norm, $q);
    if ($p === false) return h(mb_substr($content, 0, 90));
    $start = max(0, $p - 42);
    $s = mb_substr($norm, $start, 42 + mb_strlen($q) + 70);
    $e = h($s);
    $qe = h($q);
    return str_replace($qe, '<mark class="hl">' . $qe . '</mark>', $e);
}

$pdo = db();

if ($qRaw !== '') {
    if ($qLen === 0) {
        $err = '请输入要检索的文字。';
    } else {
        try {
            if ($qLen === 1) {
                // 单字：查单字索引
                $st = $pdo->prepare('SELECT term, df, `blob` FROM search_uni WHERE term = ?');
                $st->execute([$q]);
                $row = $st->fetch();
                if ($row) {
                    $ids = decode_postings($row['blob']);
                    $total = count($ids);
                }
            } else {
                // 二元组索引
                $chars = preg_split('//u', $q, -1, PREG_SPLIT_NO_EMPTY);
                $bigrams = [];
                for ($i = 0; $i < count($chars) - 1; $i++) {
                    $bigrams[] = $chars[$i] . $chars[$i + 1];
                }
                $bigrams = array_values(array_unique($bigrams));
                $in = implode(',', array_fill(0, count($bigrams), '?'));
                $st = $pdo->prepare("SELECT term, df, `blob` FROM search_terms WHERE term IN ($in)");
                $st->execute($bigrams);
                $rows = [];
                foreach ($st->fetchAll() as $r) {
                    $rows[$r['term']] = $r;
                }
                if (count($rows) === count($bigrams)) {
                    // 先用最稀有的二元组，逐级求交
                    usort($rows, fn($a, $b) => $a['df'] <=> $b['df']);
                    $cand = decode_postings($rows[0]['blob']);
                    for ($i = 1; $i < count($rows) && $cand; $i++) {
                        $arr = decode_postings($rows[$i]['blob']);
                        $cand = array_values(array_intersect($cand, $arr));
                    }
                    if ($qLen === 2) {
                        $ids = $cand;           // 二字词：二元组命中即精确命中
                        $total = count($ids);
                    } elseif ($cand) {
                        // 三字及以上：回原文校验（规范文本），并统计每页出现次数用于排序
                        if (count($cand) > 12000) $cand = array_slice($cand, 0, 12000);
                        foreach (array_chunk($cand, 500) as $chunk) {
                            $in2 = implode(',', array_fill(0, count($chunk), '?'));
                            $st2 = $pdo->prepare("SELECT id, content FROM pages WHERE id IN ($in2)");
                            $st2->execute($chunk);
                            foreach ($st2->fetchAll() as $r) {
                                $cnt = mb_substr_count(norm_text($r['content']), $q);
                                if ($cnt > 0) $matched[(int)$r['id']] = $cnt;
                            }
                        }
                        $ids = array_keys($matched);
                        usort($ids, function ($a, $b) use ($matched) {
                            if ($matched[$a] === $matched[$b]) return $a <=> $b;
                            return $matched[$b] <=> $matched[$a];
                        });
                        $total = count($ids);
                    }
                }
            }

            // 经名匹配
            $like = '%' . str_replace(['\\', '%', '_'], ['\\\\', '\\%', '\\_'], $qRaw) . '%';
            $st = $pdo->prepare('SELECT id, book_no, title, category_id FROM books WHERE title LIKE ? ORDER BY id LIMIT 8');
            $st->execute([$like]);
            $titleHits = $st->fetchAll();
        } catch (Throwable $e) {
            $err = '检索出错：' . $e->getMessage();
        }
    }
}

$elapsed = microtime(true) - $t0;
$pages = max(1, (int)ceil($total / $per));
if ($pageNo > $pages) $pageNo = $pages;
$sliceIds = array_slice($ids, ($pageNo - 1) * $per, $per);

// 取结果页详情
$results = [];
if ($sliceIds) {
    $in = implode(',', array_fill(0, count($sliceIds), '?'));
    $st = $pdo->prepare("SELECT p.id, p.vseq, p.pseq, p.content, b.title AS btitle, v.title AS vtitle
        FROM pages p JOIN books b ON b.id = p.book_id JOIN volumes v ON v.id = p.volume_id
        WHERE p.id IN ($in)");
    $st->execute($sliceIds);
    $map = [];
    foreach ($st->fetchAll() as $r) $map[(int)$r['id']] = $r;
    foreach ($sliceIds as $rid) {
        if (!isset($map[$rid])) continue;
        $r = $map[$rid];
        $r['vol'] = vol_label(['vol_title' => $r['vtitle'], 'vseq' => $r['vseq']]);
        $r['snip'] = make_snippet($r['content'], $q);
        $results[] = $r;
    }
}

render_header([
    'title' => $qRaw !== '' ? '检索“' . $qRaw . '”' : '全藏检索',
    'q' => $qRaw,
    'active' => 'search',
    'robots' => 'noindex,follow',
    'canonical' => '',
]);
?>
<div class="search-page">
  <header class="search-head">
    <h1 class="search-title">全藏检索</h1>
    <form class="search-big" action="/search.php" method="get" role="search">
      <input type="search" name="q" value="<?= h($qRaw) ?>" placeholder="输入关键词，全藏 5,701 万字中检索…" autocomplete="off" autofocus aria-label="检索词">
      <button class="btn primary" type="submit">检 索</button>
    </form>
    <?php if ($qRaw !== '' && $err === ''): ?>
      <p class="search-summary">
        <?php if ($total > 0): ?>
          共找到 <b><?= num($total) ?></b> 页含有「<span class="qword"><?= h($qRaw) ?></span>」<?php if ($qLen > 2): ?>，按出现次数排序<?php endif; ?> · 用时 <?= number_format($elapsed, 3) ?> 秒
        <?php else: ?>
          未找到含有「<span class="qword"><?= h($qRaw) ?></span>」的经文 · 用时 <?= number_format($elapsed, 3) ?> 秒
        <?php endif; ?>
      </p>
    <?php elseif ($qRaw === ''): ?>
      <p class="search-summary">在全藏 <?= num(round(site_stats()['chars'] / 10000)) ?> 万字经文中检索，支持一词多页 · 按出现次数排序</p>
    <?php endif; ?>
  </header>

  <?php if ($err !== ''): ?>
    <div class="notice"><?= h($err) ?></div>
  <?php endif; ?>

  <?php if ($titleHits): ?>
    <section class="title-hits">
      <h2>经名匹配</h2>
      <div class="th-list">
        <?php foreach ($titleHits as $th): ?>
          <a class="th-item" href="<?= book_url((int)$th['id']) ?>">
            <span class="th-ico" aria-hidden="true">📖</span>
            <span class="th-title"><?= highlight($th['title'], $qRaw) ?></span>
            <span class="th-no">第 <?= h($th['book_no']) ?> 部</span>
          </a>
        <?php endforeach; ?>
      </div>
    </section>
  <?php endif; ?>

  <?php if ($qRaw !== '' && $err === '' && $total === 0 && !$titleHits): ?>
    <div class="empty-state">
      <p class="empty-ico">☸</p>
      <h2>没有找到相关经文</h2>
      <p>可以试试：缩短关键词、换一个字词，或检查是否有多余的字符。</p>
      <p class="empty-hint">例如：<a href="/search.php?q=<?= rawurlencode('般若') ?>">般若</a> · <a href="/search.php?q=<?= rawurlencode('菩提心') ?>">菩提心</a> · <a href="/search.php?q=<?= rawurlencode('如是我闻') ?>">如是我闻</a></p>
    </div>
  <?php endif; ?>

  <?php if ($results): ?>
    <section class="results" aria-label="检索结果">
      <?php foreach ($results as $r): ?>
        <article class="result-card">
          <a class="result-head" href="<?= read_url((int)$r['id'], $q) ?>">
            <span class="r-book"><?= h($r['btitle']) ?></span>
            <span class="r-loc"><?= h($r['vol']) ?> · 第 <?= (int)$r['pseq'] ?> 页</span>
            <span class="r-go">阅读原文 →</span>
          </a>
          <p class="r-snippet">…<?= $r['snip'] ?>…</p>
        </article>
      <?php endforeach; ?>
    </section>
    <?= pager('/search.php?q=' . rawurlencode($qRaw), $pageNo, $pages) ?>
  <?php elseif ($qRaw === '' && !$err): ?>
    <div class="search-intro">
      <p class="si-title">试试这些常见检索</p>
      <div class="hot-grid">
        <?php foreach (['般若', '菩提心', '如是我闻', '观世音', '涅槃', '阿弥陀佛', '五蕴', '布施', '空性', '大般涅槃'] as $t): ?>
          <a class="hot-chip" href="/search.php?q=<?= rawurlencode($t) ?>"><?= h($t) ?></a>
        <?php endforeach; ?>
      </div>
    </div>
  <?php endif; ?>
</div>
<?php render_footer(); ?>