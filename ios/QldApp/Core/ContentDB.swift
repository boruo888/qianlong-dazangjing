import Foundation
import SQLite3
import Compression

private let SQLITE_TRANSIENT_UNSAFE = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

/// 解 zlib 容器（2 字节头 + raw deflate + 4 字节 adler32）——App 的 blob 都用 zlib.compress 压的
func zlibInflate(_ data: Data) -> Data? {
    guard data.count > 6 else { return nil }
    let body = data.subdata(in: 2..<(data.count - 4))
    var cap = max(1024, data.count * 4)
    while cap <= 64 * 1024 * 1024 {
        var out = Data(count: cap)
        let n: Int = out.withUnsafeMutableBytes { dst in
            body.withUnsafeBytes { src in
                compression_decode_buffer(
                    dst.bindMemory(to: UInt8.self).baseAddress!, cap,
                    src.bindMemory(to: UInt8.self).baseAddress!, body.count,
                    nil, COMPRESSION_ZLIB)
            }
        }
        if n > 0 {
            out.removeSubrange(n..<cap)
            return out
        }
        cap *= 2
    }
    return nil
}

/// 只读内容库 content.db（打在 App Bundle 里）
final class ContentDB {
    static let shared = ContentDB()
    private var db: OpaquePointer?

    private init() {
        let path = Bundle.main.path(forResource: "content", ofType: "db") ?? ""
        if sqlite3_open_v2(path, &db, SQLITE_OPEN_READONLY | SQLITE_OPEN_FULLMUTEX, nil) != SQLITE_OK {
            db = nil
        }
    }

    private func all<T>(_ sql: String, _ binds: [Any] = [], _ map: (OpaquePointer) -> T) -> [T] {
        guard let db = db else { return [] }
        var st: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &st, nil) == SQLITE_OK, let s = st else { return [] }
        defer { sqlite3_finalize(s) }
        for (i, v) in binds.enumerated() {
            let idx = Int32(i + 1)
            if let str = v as? String { sqlite3_bind_text(s, idx, str, -1, SQLITE_TRANSIENT_UNSAFE) }
            else if let n = v as? Int { sqlite3_bind_int64(s, idx, Int64(n)) }
            else if let d = v as? Data { sqlite3_bind_blob(s, idx, (d as NSData).bytes, Int32(d.count), SQLITE_TRANSIENT_UNSAFE) }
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
    private func dat(_ s: OpaquePointer, _ i: Int32) -> Data {
        let n = Int(sqlite3_column_bytes(s, i))
        if n > 0, let p = sqlite3_column_blob(s, i) { return Data(bytes: p, count: n) }
        return Data()
    }

    // MARK: - 分类 / 常读经典 / 书 / 卷

    func categories() -> [Category] {
        all("SELECT id,name,sort,is_featured,book_count,volume_count,char_count,page_count FROM categories ORDER BY sort,id") { s in
            Category(id: self.num(s, 0), name: self.txt(s, 1), sort: self.num(s, 2), isFeatured: self.num(s, 3) == 1,
                     bookCount: self.num(s, 4), volumeCount: self.num(s, 5), charCount: self.num(s, 6), pageCount: self.num(s, 7))
        }
    }

    func famous() -> [FamousBook] {
        all("SELECT f.book_id,f.sort,f.short_name,b.title,b.page_start,b.volume_count FROM famous_books f JOIN books b ON b.id=f.book_id ORDER BY f.sort") { s in
            FamousBook(bookId: self.num(s, 0), sort: self.num(s, 1), shortName: self.txt(s, 2),
                       title: self.txt(s, 3), pageStart: self.num(s, 4), volumeCount: self.num(s, 5))
        }
    }

    private static let bookCols = "id,category_id,book_no,title,translator,volume_count,page_count,char_count,page_start,page_end"

    private func readBook(_ s: OpaquePointer) -> Book {
        Book(id: num(s, 0), categoryId: num(s, 1), bookNo: txt(s, 2), title: txt(s, 3), translator: txt(s, 4),
             volumeCount: num(s, 5), pageCount: num(s, 6), charCount: num(s, 7), pageStart: num(s, 8), pageEnd: num(s, 9))
    }

    func books(categoryId: Int) -> [Book] {
        all("SELECT \(Self.bookCols) FROM books WHERE category_id=? ORDER BY id", [categoryId]) { s in self.readBook(s) }
    }

    func book(id: Int) -> Book? {
        all("SELECT \(Self.bookCols) FROM books WHERE id=?", [id]) { s in self.readBook(s) }.first
    }

    func books(titleLike q: String) -> [Book] {
        all("SELECT \(Self.bookCols) FROM books WHERE title LIKE ? ORDER BY id LIMIT 8", ["%\(q)%"]) { s in self.readBook(s) }
    }

    func volumes(bookId: Int) -> [Volume] {
        all("SELECT id,book_id,seq,title,char_count,page_start,page_count FROM volumes WHERE book_id=? ORDER BY seq", [bookId]) { s in
            Volume(id: self.num(s, 0), bookId: self.num(s, 1), seq: self.num(s, 2), title: self.txt(s, 3),
                   charCount: self.num(s, 4), pageStart: self.num(s, 5), pageCount: self.num(s, 6))
        }
    }

    func volume(id: Int) -> Volume? {
        all("SELECT id,book_id,seq,title,char_count,page_start,page_count FROM volumes WHERE id=?", [id]) { s in
            Volume(id: self.num(s, 0), bookId: self.num(s, 1), seq: self.num(s, 2), title: self.txt(s, 3),
                   charCount: self.num(s, 4), pageStart: self.num(s, 5), pageCount: self.num(s, 6))
        }.first
    }

    // MARK: - 页面 / 解读

    func pageMeta(id: Int) -> PageMeta? {
        all("SELECT id,book_id,volume_id,vseq,pseq,gseq,chars FROM pages WHERE id=?", [id]) { s in
            PageMeta(id: self.num(s, 0), bookId: self.num(s, 1), volumeId: self.num(s, 2),
                     vseq: self.num(s, 3), pseq: self.num(s, 4), gseq: self.num(s, 5), chars: self.num(s, 6))
        }.first
    }

    func pageContent(id: Int) -> String? {
        let rows = all("SELECT z FROM pages WHERE id=?", [id]) { s in self.dat(s, 0) }
        guard let d = rows.first, let raw = zlibInflate(d) else { return nil }
        return String(data: raw, encoding: .utf8)
    }

    func digest(skey: String) -> String? {
        let rows = all("SELECT z FROM ai_digests WHERE skey=?", [skey]) { s in self.dat(s, 0) }
        guard let d = rows.first, let raw = zlibInflate(d) else { return nil }
        return String(data: raw, encoding: .utf8)
    }

    // MARK: - 检索倒排

    /// table: "search_terms" | "search_uni"
    func termRow(table: String, term: String) -> (df: Int, blob: Data)? {
        let sql = "SELECT df, z FROM \(table) WHERE term=?"
        let rows = all(sql, [Data(term.utf8)]) { s in (self.num(s, 0), self.dat(s, 1)) }
        guard let r = rows.first else { return nil }
        return (r.0, r.1)
    }
}