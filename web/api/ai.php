<?php
/** AI 解读接口：POST {scope:'vol'|'book', id:volume_id|book_id}
 *   - 解读对象：本卷（volume）或 全经（book），不再按页
 *   - 已缓存（ai_digests）：直接返回 JSON {ok, cached:true, content}
 *   - 未缓存：SSE 流式转发大模型输出；完成后写缓存
 */
declare(strict_types=1);
require __DIR__ . '/../inc/helpers.php';

/** AI 接口配置来自 inc/config.local.php：ai_api_base / ai_api_key / ai_model */
define('AI_API_BASE', rtrim(qld_cfg('ai_api_base', 'https://api.deepseek.com/v1'), '/'));
define('AI_API_KEY', qld_cfg('ai_api_key', ''));
define('AI_MODEL', qld_cfg('ai_model', 'deepseek-chat'));
const AI_UID_LIMIT  = 8;      // 同一访客每 10 分钟最多触发次数（缓存命中不计数）
const AI_UID_WINDOW = 600;
const AI_DAY_LIMIT  = 2000;   // 全站每日生成上限
const AI_VOL_FULL   = 30000;  // 本卷全文上限（字）；超出则取首尾节选
const AI_BOOK_FULL  = 100000; // 全经全文上限（字）；超出则用卷题目录 + 首尾节选

function ai_json(array $arr, int $code = 200): void
{
    http_response_code($code);
    header('Content-Type: application/json; charset=utf-8');
    echo json_encode($arr, JSON_UNESCAPED_UNICODE);
    exit;
}

function ai_sse(array $arr): void
{
    echo 'data: ' . json_encode($arr, JSON_UNESCAPED_UNICODE) . "\n\n";
    @flush();
}

function ai_pdo(): PDO
{
    return new PDO(
        'mysql:host=' . DB_HOST . ';dbname=' . DB_NAME . ';charset=utf8mb4',
        DB_USER,
        DB_PASS,
        [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION, PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC, PDO::ATTR_EMULATE_PREPARES => false]
    );
}

if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
    ai_json(['ok' => false, 'err' => 'method not allowed'], 405);
}
if (AI_API_KEY === '') {
    ai_json(['ok' => false, 'err' => 'AI 解读未配置（请在 inc/config.local.php 填写 ai_api_key）'], 503);
}

$in = json_decode((string)file_get_contents('php://input'), true);
if (!is_array($in)) $in = $_POST;
$scope = ($in['scope'] ?? 'vol') === 'book' ? 'book' : 'vol';
$id    = (int)($in['id'] ?? 0);
if ($id <= 0) ai_json(['ok' => false, 'err' => '参数错误']);

$SYS = '你是一位严谨、简练的佛经阅读助手。回答用简体中文，抓重点、说人话、不啰嗦、不编造。';
$note = '';
$text = '';

try {
    $pdo = db();
    if ($scope === 'vol') {
        $st = $pdo->prepare('SELECT v.id AS vol_id, v.book_id, v.seq, v.title AS vol_title, v.page_count,
                b.title AS book_title, b.translator, b.volume_count, b.page_count AS book_pages
            FROM volumes v JOIN books b ON b.id = v.book_id WHERE v.id = ?');
        $st->execute([$id]);
        $row = $st->fetch();
        if (!$row) ai_json(['ok' => false, 'err' => '卷不存在']);
        $skey = 'vol:' . $id;
        $vlbl = vol_label(['vol_title' => $row['vol_title'], 'vseq' => $row['seq']]);

        $st = $pdo->prepare('SELECT content FROM pages WHERE volume_id = ? ORDER BY pseq');
        $st->execute([$id]);
        $text = implode("\n", $st->fetchAll(PDO::FETCH_COLUMN));
        if (mb_strlen($text, 'UTF-8') > AI_VOL_FULL) {
            $text = mb_substr($text, 0, 20000, 'UTF-8') . "\n……（中略）……\n" . mb_substr($text, -8000, null, 'UTF-8');
            $note = "（本卷经文较长，以下为开头与结尾节选）\n";
        }
        $user = "【经名】《{$row['book_title']}》" . ($row['translator'] !== '' ? "（{$row['translator']}）" : '') . "\n"
            . "【范围】{$vlbl}（全经共 {$row['volume_count']} 卷）\n"
            . $note
            . "【经文全文】\n\"\"\"\n{$text}\n\"\"\"\n\n"
            . "请为读者做「本卷解读」：抓重点、说人话、简洁（300 字以内），严格按以下格式输出：\n"
            . "【一句话主旨】\n一句话说清这一卷最核心在讲什么。\n"
            . "【重点】\n- 2~4 条：这一卷最核心的义理、事件或修行方法。\n"
            . "【要点】\n- 2~4 条：值得记住的具体点（名相、人物、数字、因果、方法）。\n"
            . "【痛点】\n- 1~3 条：这一卷针对的众生困惑 / 毛病 / 苦难，以及它给出的对治。";
        $title_tag = '本卷解读';
    } else {
        $st = $pdo->prepare('SELECT id, title, translator, volume_count, page_count, char_count FROM books WHERE id = ?');
        $st->execute([$id]);
        $bk = $st->fetch();
        if (!$bk) ai_json(['ok' => false, 'err' => '经书不存在']);
        $skey = 'book:' . $id;

        if ((int)$bk['char_count'] <= AI_BOOK_FULL) {
            $st = $pdo->prepare('SELECT content FROM pages WHERE book_id = ? ORDER BY id');
            $st->execute([$id]);
            $text = implode("\n", $st->fetchAll(PDO::FETCH_COLUMN));
            $head = "【经文全文】\n\"\"\"\n{$text}\n\"\"\"\n\n";
        } else {
            // 篇幅浩大：卷题目录 + 首尾节选
            $st = $pdo->prepare('SELECT seq, title FROM volumes WHERE book_id = ? ORDER BY seq');
            $st->execute([$id]);
            $vt = [];
            foreach ($st->fetchAll() as $v) $vt[] = $v['seq'] . '. ' . $v['title'];
            $vtxt = implode('；', $vt);
            if (mb_strlen($vtxt, 'UTF-8') > 2500) $vtxt = mb_substr($vtxt, 0, 2500, 'UTF-8') . '……';
            $st = $pdo->prepare('SELECT content FROM pages WHERE book_id = ? ORDER BY id LIMIT 2');
            $st->execute([$id]);
            $firstT = implode("\n", $st->fetchAll(PDO::FETCH_COLUMN));
            if (mb_strlen($firstT, 'UTF-8') > 1600) $firstT = mb_substr($firstT, 0, 1600, 'UTF-8') . '……';
            $st = $pdo->prepare('SELECT content FROM pages WHERE book_id = ? ORDER BY id DESC LIMIT 1');
            $st->execute([$id]);
            $lastT = implode('', $st->fetchAll(PDO::FETCH_COLUMN));
            if (mb_strlen($lastT, 'UTF-8') > 600) $lastT = '……' . mb_substr($lastT, -600, null, 'UTF-8');
            $head = "此经篇幅浩大（共 {$bk['volume_count']} 卷、约 " . round($bk['char_count'] / 10000) . " 万字），以下仅提供卷题目录与首尾节选；请据此并参考你对该经的了解来概述，不确定处不要编造。\n\n"
                . "【卷题目录】\n{$vtxt}\n\n【开头节选】\n{$firstT}\n\n【结尾节选】\n{$lastT}\n\n";
        }
        $user = "【经名】《{$bk['title']}》" . ($bk['translator'] !== '' ? "（{$bk['translator']}）" : '') . "，共 {$bk['volume_count']} 卷\n"
            . $head
            . "请为读者做「全经速览」：抓重点、说人话、简洁（350 字以内），严格按以下格式输出：\n"
            . "【一句话主旨】\n一句话说清这部经最核心在讲什么。\n"
            . "【重点】\n- 2~4 条：全经最核心的义理或主旨。\n"
            . "【要点】\n- 2~4 条：最值得记住的具体内容（名相、人物、数字、方法、因果等）。\n"
            . "【痛点】\n- 1~3 条：这部经针对的众生困惑 / 毛病 / 苦难，以及它给出的对治。";
        $title_tag = '全经速览';
    }

    // 1) 命中缓存
    $st = $pdo->prepare('SELECT content, model, created_at FROM ai_digests WHERE skey = ?');
    $st->execute([$skey]);
    $row2 = $st->fetch();
    if ($row2 && trim((string)$row2['content']) !== '') {
        ai_json(['ok' => true, 'cached' => true, 'scope' => $scope, 'content' => $row2['content'], 'model' => $row2['model']]);
    }

    // 2) 限流（按匿名访客 uid + 全站日上限）
    $uid = uid();
    $now = time();
    $st = $pdo->prepare('SELECT COUNT(*) FROM ai_log WHERE uid = ? AND created_at >= ?');
    $st->execute([$uid, date('Y-m-d H:i:s', $now - AI_UID_WINDOW)]);
    if ((int)$st->fetchColumn() >= AI_UID_LIMIT) ai_json(['ok' => false, 'err' => '请求太频繁，请稍后再试']);

    $st = $pdo->prepare('SELECT COUNT(*) FROM ai_log WHERE created_at >= ?');
    $st->execute([date('Y-m-d 00:00:00', $now)]);
    if ((int)$st->fetchColumn() >= AI_DAY_LIMIT) ai_json(['ok' => false, 'err' => '今日 AI 解读额度已用完，请明天再来']);

    $pdo->prepare('INSERT INTO ai_log (uid, page_id, created_at) VALUES (?,?,?)')->execute([$uid, 0, date('Y-m-d H:i:s', $now)]);
} catch (Throwable $e) {
    ai_json(['ok' => false, 'err' => '服务暂时不可用'], 500);
}

$sys = $SYS;
$payload = json_encode([
    'model' => AI_MODEL,
    'messages' => [
        ['role' => 'system', 'content' => $sys],
        ['role' => 'user', 'content' => $user],
    ],
    'max_tokens' => 600,
    'temperature' => 0.35,
    'stream' => true,
], JSON_UNESCAPED_UNICODE);

// 4) 流式转发
@ini_set('zlib.output_compression', '0');
while (ob_get_level() > 0) { @ob_end_clean(); }
@set_time_limit(120);
header('Content-Type: text/event-stream; charset=utf-8');
header('Cache-Control: no-cache, no-transform');
header('X-Accel-Buffering: no');

$buf = '';
$full = '';
$ch = curl_init(AI_API_BASE . '/chat/completions');
curl_setopt_array($ch, [
    CURLOPT_POST => true,
    CURLOPT_POSTFIELDS => $payload,
    CURLOPT_HTTPHEADER => [
        'Authorization: Bearer ' . AI_API_KEY,
        'Content-Type: application/json',
        'Accept: text/event-stream',
    ],
    CURLOPT_CONNECTTIMEOUT => 15,
    CURLOPT_TIMEOUT => 150,
    CURLOPT_WRITEFUNCTION => function ($ch, $chunk) use (&$buf, &$full) {
        $buf .= $chunk;
        while (($pos = strpos($buf, "\n")) !== false) {
            $line = trim(substr($buf, 0, $pos));
            $buf = substr($buf, $pos + 1);
            if ($line === '' || strncmp($line, 'data:', 5) !== 0) continue;
            $data = trim(substr($line, 5));
            if ($data === '' || $data === '[DONE]') continue;
            $j = json_decode($data, true);
            $delta = $j['choices'][0]['delta']['content'] ?? null;
            if (is_string($delta) && $delta !== '') {
                $full .= $delta;
                ai_sse(['t' => $delta]);
            }
        }
        return strlen($chunk);
    },
]);
curl_exec($ch);
curl_close($ch);

if ($full === '') {
    ai_sse(['error' => 'AI 暂时没有返回内容，请稍后重试']);
    exit;
}

// 5) 写缓存（流式耗时较长，期间 MySQL 连接可能已被断开，重新建连接写入）
$saved = false;
for ($try = 0; $try < 2 && !$saved; $try++) {
    try {
        $pdo2 = ai_pdo();
        $st = $pdo2->prepare('INSERT INTO ai_digests (skey, model, content, created_at) VALUES (?,?,?,?)
            ON DUPLICATE KEY UPDATE model=VALUES(model), content=VALUES(content), created_at=VALUES(created_at)');
        $st->execute([$skey, AI_MODEL, $full, date('Y-m-d H:i:s')]);
        $saved = true;
    } catch (Throwable $e) {
        if ($try === 1) {
            @file_put_contents(__DIR__ . '/../_ai_err.log', date('c') . ' ' . $skey . ' ' . $e->getMessage() . "\n", FILE_APPEND);
        }
    }
}

ai_sse(['done' => true, 'content' => $full]);