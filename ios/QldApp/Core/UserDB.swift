import Foundation
import SQLite3

private let SQLITE_TRANSIENT_U = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

/// 用户数据（书签 / 笔记 / 阅读进度）：Application Support/user.db
final class UserDB {
    static let shared = UserDB()
    private var db: OpaquePointer?

    private init() {
        let fm = FileManager.default
        let dir = fm.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? fm.createDirectory(at: dir, withIntermediateDirectories: true)
        let path = dir.appendingPathComponent("user.db").path
        if sqlite3_open_v2(path, &db, SQLITE_OPEN_READWRITE | SQLITE_OPEN_CREATE | SQLITE_OPEN_FULLMUTEX, nil) == SQLITE_OK {
            sqlite3_exec(db, """
            CREATE TABLE IF NOT EXISTS bookmarks(page_id INTEGER PRIMARY KEY, book_id INTEGER, created_at TEXT);
            CREATE TABLE IF NOT EXISTS notes(id INTEGER PRIMARY KEY AUTOINCREMENT, page_id INTEGER, text TEXT, created_at TEXT);
            CREATE TABLE IF NOT EXISTS progress(book_id INTEGER PRIMARY KEY, page_id INTEGER, updated_at TEXT);
            """, nil, nil, nil)
        }
    }

    private func ts() -> String {
        let f = ISO8601DateFormatter()
        return f.string(from: Date())
    }

    private func run(_ sql: String, _ binds: [Any] = []) {
        guard let db = db else { return }
        var st: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &st, nil) == SQLITE_OK, let s = st else { return }
        defer { sqlite3_finalize(s) }
        for (i, v) in binds.enumerated() {
            let idx = Int32(i + 1)
            if let str = v as? String { sqlite3_bind_text(s, idx, str, -1, SQLITE_TRANSIENT_U) }
            else if let n = v as? Int { sqlite3_bind_int64(s, idx, Int64(n)) }
        }
        sqlite3_step(s)
    }

    private func all<T>(_ sql: String, _ binds: [Any] = [], _ map: (OpaquePointer) -> T) -> [T] {
        guard let db = db else { return [] }
        var st: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &st, nil) == SQLITE_OK, let s = st else { return [] }
        defer { sqlite3_finalize(s) }
        for (i, v) in binds.enumerated() {
            let idx = Int32(i + 1)
            if let str = v as? String { sqlite3_bind_text(s, idx, str, -1, SQLITE_TRANSIENT_U) }
            else if let n = v as? Int { sqlite3_bind_int64(s, idx, Int64(n)) }
        }
        var out: [T] = []
        while sqlite3_step(s) == SQLITE_ROW { out.append(map(s)) }
        return out
    }

    private func txt(_ s: OpaquePointer, _ i: Int32) -> String {
        if let p = sqlite3_column_text(s, i) { return String(cString: p) }
        return ""
    }
    private func num(_ s: OpaquePointer, _ i: Int32) -> Int { Int(sqlite3_column_int64(s, i)) }

    // MARK: - 书签

    func bookmarkPages(bookId: Int) -> [Int] {
        all("SELECT page_id FROM bookmarks WHERE book_id=? ORDER BY page_id", [bookId]) { s in self.num(s, 0) }
    }

    func isBookmarked(pageId: Int) -> Bool {
        !all("SELECT 1 FROM bookmarks WHERE page_id=?", [pageId]) { s in self.num(s, 0) }.isEmpty
    }

    func addBookmark(pageId: Int, bookId: Int) {
        run("INSERT OR IGNORE INTO bookmarks(page_id,book_id,created_at) VALUES (?,?,?)", [pageId, bookId, ts()])
    }

    func removeBookmark(pageId: Int) {
        run("DELETE FROM bookmarks WHERE page_id=?", [pageId])
    }

    func allBookmarks() -> [BookmarkRow] {
        all("SELECT page_id,book_id,created_at FROM bookmarks ORDER BY rowid DESC") { s in
            BookmarkRow(pageId: self.num(s, 0), bookId: self.num(s, 1), createdAt: self.txt(s, 2))
        }
    }

    // MARK: - 笔记

    func addNote(pageId: Int, text: String) {
        run("INSERT INTO notes(page_id,text,created_at) VALUES (?,?,?)", [pageId, text, ts()])
    }

    func deleteNote(id: Int) {
        run("DELETE FROM notes WHERE id=?", [id])
    }

    func allNotes() -> [Note] {
        all("SELECT id,page_id,text,created_at FROM notes ORDER BY rowid DESC") { s in
            Note(id: self.num(s, 0), pageId: self.num(s, 1), text: self.txt(s, 2), createdAt: self.txt(s, 3))
        }
    }

    // MARK: - 进度

    func setProgress(bookId: Int, pageId: Int) {
        run("INSERT INTO progress(book_id,page_id,updated_at) VALUES (?,?,?) ON CONFLICT(book_id) DO UPDATE SET page_id=excluded.page_id, updated_at=excluded.updated_at",
            [bookId, pageId, ts()])
    }

    func lastProgress() -> (bookId: Int, pageId: Int)? {
        let rows = all("SELECT book_id,page_id FROM progress ORDER BY updated_at DESC LIMIT 1") { s in
            (self.num(s, 0), self.num(s, 1))
        }
        return rows.first
    }
}