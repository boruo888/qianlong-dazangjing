<?php
/** 公共函数 */
declare(strict_types=1);

date_default_timezone_set('Asia/Shanghai');

require_once __DIR__ . '/db.php';

/** HTML 转义 */
function h(?string $s): string
{
    return htmlspecialchars((string)$s, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

/** 数字千分位 */
function num($n): string
{
    return number_format((float)$n);
}

/** 生成/读取本设备的匿名 token（存 cookie 一年，跨会话保持书签与笔记） */
function uid(): string
{
    static $uid = null;
    if ($uid !== null) return $uid;
    $c = $_COOKIE['qld_uid'] ?? '';
    if (preg_match('/^[a-f0-9]{32}$/', $c)) {
        $uid = $c;
        return $uid;
    }
    $uid = bin2hex(random_bytes(16));
    if (!headers_sent()) {
        setcookie('qld_uid', $uid, [
            'expires'  => time() + 86400 * 365,
            'path'     => '/',
            'secure'   => !empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off',
            'httponly' => true,
            'samesite' => 'Lax',
        ]);
    }
    $_COOKIE['qld_uid'] = $uid;
    return $uid;
}

/** 中文数字（卷次等，1..9999） */
function cn_num(int $n): string
{
    $d = ['零', '一', '二', '三', '四', '五', '六', '七', '八', '九'];
    if ($n <= 0) return (string)$n;
    if ($n < 10) return $d[$n];
    if ($n < 20) return '十' . ($n % 10 ? $d[$n % 10] : '');
    if ($n < 100) return $d[intdiv($n, 10)] . '十' . ($n % 10 ? $d[$n % 10] : '');
    if ($n < 1000) {
        $h = intdiv($n, 100);
        $r = $n % 100;
        $s = $d[$h] . '百';
        if ($r === 0) return $s;
        if ($r < 10) return $s . '零' . $d[$r];
        return $s . ($r < 20 ? '一' : '') . cn_num($r);
    }
    $t = intdiv($n, 1000);
    $r = $n % 1000;
    $s = $d[$t] . '千';
    if ($r === 0) return $s;
    if ($r < 100) return $s . '零' . ($r < 10 ? $d[$r] : cn_num($r));
    return $s . cn_num($r);
}

/** 相对时间（如 3 分钟前） */
function ago(string $dt): string
{
    $t = strtotime($dt);
    if (!$t) return $dt;
    $diff = time() - $t;
    if ($diff < 60) return '刚刚';
    if ($diff < 3600) return intdiv($diff, 60) . ' 分钟前';
    if ($diff < 86400) return intdiv($diff, 3600) . ' 小时前';
    if ($diff < 86400 * 30) return intdiv($diff, 86400) . ' 天前';
    return date('Y-m-d', $t);
}

/** 规范化文本（与离线索引一致：去除空白与标点） */
const PUNCT_CHARS = "。！？；，：、（）()《》【】「」『』“”‘’…—·,.!?;:'\"[]{}<>~`@#$%^&*_+=|\\/";

function norm_text(string $s): string
{
    static $re = null;
    if ($re === null) {
        $re = '/[\s\x{3000}\x{00a0}' . preg_quote(PUNCT_CHARS, '/') . ']+/u';
    }
    $r = preg_replace($re, '', $s);
    return $r === null ? $s : $r;
}

/** 把字符串里的查询词高亮（输入已 HTML 转义或未转义都可，这里统一转义） */
function highlight(string $text, string $q): string
{
    $e = h($text);
    if ($q === '') return $e;
    $qe = h($q);
    return str_replace($qe, '<mark class="hl">' . $qe . '</mark>', $e);
}

/** 阅读页链接 */
function read_url(int $pageId, string $hl = ''): string
{
    $u = '/read.php?page=' . $pageId;
    if ($hl !== '') $u .= '&hl=' . rawurlencode($hl);
    return $u;
}

function book_url(int $id): string  { return '/book.php?id=' . $id; }
function cat_url(int $id): string   { return '/category.php?id=' . $id; }

/** 卷的短标签：卷第一 / 卷上 / 卷首（$v 需含 vol_title 或 title，以及 vseq/seq） */
function vol_label(array $v): string
{
    $t = $v['vol_title'] ?? $v['title'] ?? '';
    if ($t === '卷首') return '卷首';
    if (preg_match('/卷\s*(?:第)?(?:[0-9〇零一二三四五六七八九十百千两]+|[上中下])(?:\s*[\(（][^\)）]{1,8}[\)）])?/u', $t, $m)) {
        return preg_replace('/\s+/u', '', $m[0]);
    }
    $seq = (int)($v['vseq'] ?? $v['seq'] ?? 0);
    return '第 ' . $seq . ' 卷';
}

/** 类目简介 */
function cat_desc(string $name): string
{
    static $m = [
        '常读经典'          => '常读名篇：心经、金刚经、地藏经、圆觉经等十九部',
        '大乘般若部'        => '般若系经典，《大般若波罗蜜多经》等',
        '大乘宝积部'        => '宝积系经典，《大宝积经》等',
        '大乘大集部'        => '大集系经典，《大方等大集经》等',
        '大乘华严部'        => '华严系经典，《大方广佛华严经》等',
        '大乘涅槃部'        => '涅槃系经典，《大般涅槃经》等',
        '大乘五大部外重译经' => '五大部之外的重译大乘经',
        '大乘单译经'        => '单译本大乘经',
        '大乘律'            => '大乘律典',
        '大乘论'            => '大乘论典',
        '宋元入藏诸大小乘经' => '宋元时期入藏的大小乘经',
        '宋元续入藏诸论'    => '宋元续入藏的论典',
        '西土圣贤撰集'      => '印度圣贤所撰集',
        '小乘阿含部'        => '四阿含等小乘经',
        '小乘单译经'        => '小乘单译经',
        '小乘律'            => '小乘律典',
        '小乘论'            => '小乘论典',
        '此土著述'          => '中国本土撰述：注疏、史传、语录等',
    ];
    return $m[$name] ?? '';
}

/** 取当前页面名（用于导航高亮） */
function current_page(): string
{
    $p = basename($_SERVER['SCRIPT_NAME'] ?? 'index.php');
    return preg_replace('/\.php$/', '', $p);
}

/** 通用分页条 HTML */
function pager(string $urlbase, int $page, int $pages): string
{
    if ($pages <= 1) return '';
    $mk = function (int $n) use ($urlbase) {
        return $urlbase . (strpos($urlbase, '?') === false ? '?' : '&') . 'page=' . $n;
    };
    $win = [];
    for ($i = 1; $i <= $pages; $i++) {
        if ($i === 1 || $i === $pages || abs($i - $page) <= 2) $win[] = $i;
    }
    $out = '<nav class="pagination" aria-label="分页">';
    if ($page > 1) {
        $out .= '<a class="pg-btn" href="' . h($mk($page - 1)) . '" rel="prev">‹ 上一页</a>';
    } else {
        $out .= '<span class="pg-btn disabled">‹ 上一页</span>';
    }
    $out .= '<span class="pg-nums">';
    $last = 0;
    foreach ($win as $i) {
        if ($last && $i - $last > 1) $out .= '<span class="pg-gap">…</span>';
        if ($i === $page) $out .= '<span class="pg-num on">' . $i . '</span>';
        else $out .= '<a class="pg-num" href="' . h($mk($i)) . '">' . $i . '</a>';
        $last = $i;
    }
    $out .= '</span>';
    if ($page < $pages) {
        $out .= '<a class="pg-btn" href="' . h($mk($page + 1)) . '" rel="next">下一页 ›</a>';
    } else {
        $out .= '<span class="pg-btn disabled">下一页 ›</span>';
    }
    $out .= '</nav>';
    return $out;
}