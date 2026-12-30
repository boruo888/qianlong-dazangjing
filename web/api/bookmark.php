<?php
/** 书签接口：POST {page_id} → 切换收藏状态 */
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
if ($pageId <= 0) {
    echo json_encode(['ok' => false, 'err' => '无效的页码'], JSON_UNESCAPED_UNICODE);
    exit;
}

try {
    $uid = uid();
    $pdo = db();
    $st = $pdo->prepare('SELECT id FROM bookmarks WHERE token = ? AND page_id = ?');
    $st->execute([$uid, $pageId]);
    $bid = $st->fetchColumn();

    if ($bid) {
        $pdo->prepare('DELETE FROM bookmarks WHERE id = ?')->execute([$bid]);
        echo json_encode(['ok' => true, 'bookmarked' => false], JSON_UNESCAPED_UNICODE);
    } else {
        $st = $pdo->prepare('SELECT book_id FROM pages WHERE id = ?');
        $st->execute([$pageId]);
        $bookId = $st->fetchColumn();
        if (!$bookId) {
            echo json_encode(['ok' => false, 'err' => '页面不存在'], JSON_UNESCAPED_UNICODE);
            exit;
        }
        $st = $pdo->prepare('INSERT IGNORE INTO bookmarks (token, page_id, book_id, created_at) VALUES (?,?,?,?)');
        $st->execute([$uid, $pageId, (int)$bookId, date('Y-m-d H:i:s')]);
        echo json_encode(['ok' => true, 'bookmarked' => true], JSON_UNESCAPED_UNICODE);
    }
} catch (Throwable $e) {
    http_response_code(500);
    echo json_encode(['ok' => false, 'err' => $e->getMessage()], JSON_UNESCAPED_UNICODE);
}