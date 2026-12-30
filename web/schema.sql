-- 乾隆大藏经 · 在线阅读 —— 数据库结构（MySQL / MariaDB，utf8mb4）
-- 用法：mysql -u<user> -p <dbname> < schema.sql
-- 说明：经文数据（categories / books / volumes / pages / search_terms / search_uni 的内容）
--       未随仓库提供，请自行整理导入。

SET NAMES utf8mb4;

-- 类目（17 个原部类 + 1 个「常读经典」is_featured=1）
CREATE TABLE IF NOT EXISTS categories (
    id TINYINT UNSIGNED NOT NULL PRIMARY KEY,
    name VARCHAR(32) NOT NULL,
    book_count SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    volume_count MEDIUMINT UNSIGNED NOT NULL DEFAULT 0,
    char_count INT UNSIGNED NOT NULL DEFAULT 0,
    page_count MEDIUMINT UNSIGNED NOT NULL DEFAULT 0,
    sort TINYINT UNSIGNED NOT NULL DEFAULT 0,
    is_featured TINYINT UNSIGNED NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 经书
CREATE TABLE IF NOT EXISTS books (
    id SMALLINT UNSIGNED NOT NULL PRIMARY KEY,
    category_id TINYINT UNSIGNED NOT NULL,
    book_no VARCHAR(8) NOT NULL,
    title VARCHAR(120) NOT NULL,
    translator VARCHAR(160) NOT NULL DEFAULT '',
    volume_count SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    page_count SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    char_count INT UNSIGNED NOT NULL DEFAULT 0,
    page_start INT UNSIGNED NOT NULL DEFAULT 0,
    page_end INT UNSIGNED NOT NULL DEFAULT 0,
    KEY idx_cat (category_id, id),
    KEY idx_no (book_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 卷
CREATE TABLE IF NOT EXISTS volumes (
    id INT UNSIGNED NOT NULL PRIMARY KEY,
    book_id SMALLINT UNSIGNED NOT NULL,
    seq SMALLINT UNSIGNED NOT NULL,
    title VARCHAR(200) NOT NULL,
    char_count INT UNSIGNED NOT NULL DEFAULT 0,
    page_start INT UNSIGNED NOT NULL DEFAULT 0,
    page_count SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    KEY idx_book (book_id, seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 页（阅读页按页切分，约 750 字/页）
CREATE TABLE IF NOT EXISTS pages (
    id INT UNSIGNED NOT NULL PRIMARY KEY,
    book_id SMALLINT UNSIGNED NOT NULL,
    volume_id INT UNSIGNED NOT NULL,
    vseq SMALLINT UNSIGNED NOT NULL,
    pseq SMALLINT UNSIGNED NOT NULL,
    gseq SMALLINT UNSIGNED NOT NULL,
    chars SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    content MEDIUMTEXT NOT NULL,
    KEY idx_book (book_id, gseq),
    KEY idx_vol (volume_id, pseq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 全藏检索倒排索引（term → 页号压缩列表）
CREATE TABLE IF NOT EXISTS search_terms (
    term VARBINARY(16) NOT NULL PRIMARY KEY,
    df MEDIUMINT UNSIGNED NOT NULL,
    `blob` MEDIUMBLOB NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS search_uni (
    term VARBINARY(8) NOT NULL PRIMARY KEY,
    df MEDIUMINT UNSIGNED NOT NULL,
    `blob` MEDIUMBLOB NOT NULL
) ENGINE=InnoDB;

-- 按页书签（token 为匿名访客 cookie）
CREATE TABLE IF NOT EXISTS bookmarks (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    token CHAR(32) NOT NULL,
    page_id INT UNSIGNED NOT NULL,
    book_id SMALLINT UNSIGNED NOT NULL,
    created_at DATETIME NOT NULL,
    UNIQUE KEY uq_token_page (token, page_id),
    KEY idx_token (token, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 阅读笔记（按页）
CREATE TABLE IF NOT EXISTS notes (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    token CHAR(32) NOT NULL,
    page_id INT UNSIGNED NOT NULL,
    book_id SMALLINT UNSIGNED NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    KEY idx_token (token, updated_at),
    KEY idx_page (page_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 「常读经典」书单（short_name 为经名简称）
CREATE TABLE IF NOT EXISTS famous_books (
    book_id SMALLINT UNSIGNED NOT NULL PRIMARY KEY,
    sort TINYINT UNSIGNED NOT NULL DEFAULT 0,
    short_name VARCHAR(24) NOT NULL DEFAULT ''
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- AI 解读缓存（skey = 'vol:<卷id>' 或 'book:<经id>'）
CREATE TABLE IF NOT EXISTS ai_digests (
    skey VARCHAR(24) NOT NULL PRIMARY KEY,
    model VARCHAR(40) NOT NULL DEFAULT '',
    content MEDIUMTEXT NOT NULL,
    created_at DATETIME NOT NULL,
    KEY idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- AI 解读限流日志
CREATE TABLE IF NOT EXISTS ai_log (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    uid CHAR(32) NOT NULL DEFAULT '',
    page_id INT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    KEY idx_uid_time (uid, created_at),
    KEY idx_time (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 站点元数据
CREATE TABLE IF NOT EXISTS meta (
    k VARCHAR(40) NOT NULL PRIMARY KEY,
    v VARCHAR(255) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;