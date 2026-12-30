<?php
/** 笔记接口：POST {page_id, content} 保存 / {page_id, del:true} 删除 */
declare(strict_types=1);
require __DIR__ . '/../inc/helpers.php';
header('Content-Type: application/json; charset=utf-8');

if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
    http_response_code(405);
    echo json_encode(['ok' => false, 'err' => 'method not allowed'], JSON_UNESCAPED_UNICODE);
    exit;
}

$in = json_decode((string)file_get_contents('php://input'), true);
if (!is_array($in)) $in = $_POST;
$pageId = (int)($in['page_id'] ?? 0);
$del    = !empty($in['del']);
if ($pageId <= 0) {
    echo json_encode(['ok' => false, 'err' => '无效的页码'], JSON_UNESCAPED_UNICODE);
    exit;
}

try {
    $uid = uid();
    $pdo = db();

    if ($del) {
        $st = $pdo->prepare('DELETE FROM notes WHERE token = ? AND page_id = ?');
        $st->execute([$uid, $pageId]);
        echo json_encode(['ok' => true, 'deleted' => true], JSON_UNESCAPED_UNICODE);
        exit;
    }

    $content = trim((string)($in['content'] ?? ''));
    if ($content === '') {
        echo json_encode(['ok' => false, 'err' => '笔记内容不能为空'], JSON_UNESCAPED_UNICODE);
        exit;
    }
    if (mb_strlen($content) > 4000) $content = mb_substr($content, 0, 4000);

    $now = date('Y-m-d H:i:s');
    $st = $pdo->prepare('SELECT id FROM notes WHERE token = ? AND page_id = ? ORDER BY id DESC LIMIT 1');
    $st->execute([$uid, $pageId]);
    $nid = $st->fetchColumn();
    if ($nid) {
        $st = $pdo->prepare('UPDATE notes SET content = ?, updated_at = ? WHERE id = ?');
        $st->execute([$content, $now, $nid]);
        echo json_encode(['ok' => true, 'id' => (int)$nid, 'updated' => true], JSON_UNESCAPED_UNICODE);
    } else {
        $st = $pdo->prepare('SELECT book_id FROM pages WHERE id = ?');
        $st->execute([$pageId]);
        $bookId = $st->fetchColumn();
        if (!$bookId) {
            echo json_encode(['ok' => false, 'err' => '页面不存在'], JSON_UNESCAPED_UNICODE);
            exit;
        }
        $st = $pdo->prepare('INSERT INTO notes (token, page_id, book_id, content, created_at, updated_at) VALUES (?,?,?,?,?,?)');
        $st->execute([$uid, $pageId, (int)$bookId, $content, $now, $now]);
        echo json_encode(['ok' => true, 'id' => (int)$pdo->lastInsertId(), 'updated' => false], JSON_UNESCAPED_UNICODE);
    }
} catch (Throwable $e) {
    http_response_code(500);
    echo json_encode(['ok' => false, 'err' => $e->getMessage()], JSON_UNESCAPED_UNICODE);
}