package cn.cnfww.qld.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Inflater

/// 只读内容库 content.db（放 assets，首次启动拷到 filesDir 再只读打开）
object ContentDB {
    private const val BOOK_COLS =
        "id,category_id,book_no,title,translator,volume_count,page_count,char_count,page_start,page_end"

    private var db: SQLiteDatabase? = null

    fun init(ctx: Context) {
        if (db != null) return
        val f = File(ctx.filesDir, "content.db")
        if (!f.exists() || f.length() < 1024) {
            val tmp = File(ctx.filesDir, "content.db.tmp")
            ctx.assets.open("content.db").use { input ->
                tmp.outputStream().use { out -> input.copyTo(out, 1 shl 16) }
            }
            tmp.renameTo(f)
        }
        db = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    /// zlib 容器（2 字节头 + deflate + adler32）解压 —— content.db 里正文/解读/倒排都是 zlib.compress 压的
    fun zlibInflate(data: ByteArray): ByteArray {
        val inf = Inflater()
        inf.setInput(data)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16384)
        try {
            while (!inf.finished()) {
                val n = inf.inflate(buf)
                if (n > 0) out.write(buf, 0, n)
                else if (inf.needsInput() || inf.needsDictionary()) break
            }
        } catch (_: Exception) {
            // ignore
        } finally {
            inf.end()
        }
        return out.toByteArray()
    }

    private fun <T> query(sql: String, args: Array<String>? = null, map: (Cursor) -> T): List<T> {
        val d = db ?: return emptyList()
        val list = ArrayList<T>()
        d.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) list.add(map(c))
        }
        return list
    }

    // MARK: - 分类 / 常读经典 / 书 / 卷

    fun categories(): List<Category> = query(
        "SELECT id,name,sort,is_featured,book_count,volume_count,char_count,page_count FROM categories ORDER BY sort,id"
    ) { c ->
        Category(c.getInt(0), c.getString(1) ?: "", c.getInt(2), c.getInt(3) == 1,
            c.getInt(4), c.getInt(5), c.getInt(6), c.getInt(7))
    }

    fun famous(): List<FamousBook> = query(
        "SELECT f.book_id,f.sort,f.short_name,b.title,b.page_start,b.volume_count FROM famous_books f JOIN books b ON b.id=f.book_id ORDER BY f.sort"
    ) { c ->
        FamousBook(c.getInt(0), c.getInt(1), c.getString(2) ?: "", c.getString(3) ?: "",
            c.getInt(4), c.getInt(5))
    }

    private fun readBook(c: Cursor): Book = Book(
        c.getInt(0), c.getInt(1), c.getString(2) ?: "", c.getString(3) ?: "", c.getString(4) ?: "",
        c.getInt(5), c.getInt(6), c.getInt(7), c.getInt(8), c.getInt(9)
    )

    fun books(categoryId: Int): List<Book> =
        query("SELECT $BOOK_COLS FROM books WHERE category_id=? ORDER BY id", arrayOf(categoryId.toString())) { readBook(it) }

    fun book(id: Int): Book? =
        query("SELECT $BOOK_COLS FROM books WHERE id=?", arrayOf(id.toString())) { readBook(it) }.firstOrNull()

    fun booksLike(q: String): List<Book> =
        query("SELECT $BOOK_COLS FROM books WHERE title LIKE ? ORDER BY id LIMIT 8", arrayOf("%$q%")) { readBook(it) }

    /// 类目页「预览」：该类的头几部经名（对应网页 cat-peek）
    fun bookTitlesOf(categoryId: Int, limit: Int = 3): List<String> =
        query(
            "SELECT title FROM books WHERE category_id=? ORDER BY id LIMIT ?",
            arrayOf(categoryId.toString(), limit.toString())
        ) { it.getString(0) ?: "" }

    fun volumes(bookId: Int): List<Volume> = query(
        "SELECT id,book_id,seq,title,char_count,page_start,page_count FROM volumes WHERE book_id=? ORDER BY seq",
        arrayOf(bookId.toString())
    ) { c ->
        Volume(c.getInt(0), c.getInt(1), c.getInt(2), c.getString(3) ?: "", c.getInt(4), c.getInt(5), c.getInt(6))
    }

    fun volume(id: Int): Volume? = query(
        "SELECT id,book_id,seq,title,char_count,page_start,page_count FROM volumes WHERE id=?",
        arrayOf(id.toString())
    ) { c ->
        Volume(c.getInt(0), c.getInt(1), c.getInt(2), c.getString(3) ?: "", c.getInt(4), c.getInt(5), c.getInt(6))
    }.firstOrNull()

    // MARK: - 页面 / 解读

    fun pageMeta(id: Int): PageMeta? = query(
        "SELECT id,book_id,volume_id,vseq,pseq,gseq,chars FROM pages WHERE id=?",
        arrayOf(id.toString())
    ) { c ->
        PageMeta(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getInt(4), c.getInt(5), c.getInt(6))
    }.firstOrNull()

    fun maxPageId(): Int =
        query("SELECT MAX(id) FROM pages") { it.getInt(0) }.firstOrNull() ?: 1

    fun pageContent(id: Int): String? {
        val rows = query("SELECT z FROM pages WHERE id=?", arrayOf(id.toString())) { it.getBlob(0) }
        val b = rows.firstOrNull() ?: return null
        return String(zlibInflate(b), Charsets.UTF_8)
    }

    /// 批量取多页的压缩正文（检索回原文校验用；一次 IN 查询，避免逐页 round-trip）
    fun pagesByIds(ids: List<Int>): List<Pair<Int, ByteArray>> {
        if (ids.isEmpty()) return emptyList()
        val inClause = ids.joinToString(",")
        return query("SELECT id, z FROM pages WHERE id IN ($inClause)") { c -> c.getInt(0) to c.getBlob(1) }
    }

    fun digest(skey: String): String? {
        val rows = query("SELECT z FROM ai_digests WHERE skey=?", arrayOf(skey)) { it.getBlob(0) }
        val b = rows.firstOrNull() ?: return null
        return String(zlibInflate(b), Charsets.UTF_8)
    }

    // MARK: - 检索倒排（table: "search_terms" | "search_uni"）

    fun termRow(table: String, term: String): Pair<Int, ByteArray>? {
        val hex = term.toByteArray(Charsets.UTF_8).joinToString("") { b ->
            val v = b.toInt() and 0xFF
            v.toString(16).padStart(2, '0')
        }
        val sql = "SELECT df, z FROM $table WHERE term = X'$hex'"
        return query(sql) { c -> c.getInt(0) to c.getBlob(1) }.firstOrNull()
    }
}