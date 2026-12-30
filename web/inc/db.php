<?php
/**
 * 数据库连接
 *
 * 部署前：把 inc/config.example.php 复制为 inc/config.local.php，填入自己的数据库配置。
 * config.local.php 含凭据，已在 .gitignore 中排除，请勿提交到仓库。
 */
declare(strict_types=1);

$__qld_cfg = __DIR__ . '/config.local.php';
if (!is_file($__qld_cfg)) {
    http_response_code(500);
    header('Content-Type: text/plain; charset=utf-8');
    exit('缺少 inc/config.local.php —— 请复制 inc/config.example.php 并填写数据库配置。');
}
$GLOBALS['QLD_CFG'] = require $__qld_cfg;

define('DB_HOST', (string)($GLOBALS['QLD_CFG']['db_host'] ?? 'localhost'));
define('DB_NAME', (string)($GLOBALS['QLD_CFG']['db_name'] ?? ''));
define('DB_USER', (string)($GLOBALS['QLD_CFG']['db_user'] ?? ''));
define('DB_PASS', (string)($GLOBALS['QLD_CFG']['db_pass'] ?? ''));

/** 读取 config.local.php 中的一项配置（如 AI 解读接口） */
function qld_cfg(string $key, string $default = ''): string
{
    $v = $GLOBALS['QLD_CFG'][$key] ?? $default;
    return is_string($v) ? $v : $default;
}

function db(): PDO
{
    static $pdo = null;
    if ($pdo === null) {
        $pdo = new PDO(
            'mysql:host=' . DB_HOST . ';dbname=' . DB_NAME . ';charset=utf8mb4',
            DB_USER,
            DB_PASS,
            [
                PDO::ATTR_ERRMODE            => PDO::ERRMODE_EXCEPTION,
                PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
                PDO::ATTR_EMULATE_PREPARES   => false,
            ]
        );
    }
    return $pdo;
}