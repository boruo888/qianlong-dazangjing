package cn.cnfww.qld.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/// 用户数据（书签 / 笔记 / 阅读进度）：user.db
object UserDB {
    private var db: SQLiteDatabase? = null

    fun init(ctx: Context) {
        if (db != null) return
        val d = ctx.openOrCreateDatabase("user.db", Context.MODE_PRIVATE, null)
        d.execSQL("CREATE TABLE IF NOT EXISTS bookmarks(page_id INTEGER PRIMARY KEY, book_id INTEGER, created_at TEXT)")
        d.execSQL("CREATE TABLE IF NOT EXISTS notes(id INTEGER PRIMARY KEY AUTOINCREMENT, page_id INTEGER, text TEXT, created_at TEXT)")
        d.execSQL("CREATE TABLE IF NOT EXISTS progress(book_id INTEGER PRIMARY KEY, page_id INTEGER, updated_at TEXT)")
        db = d
    }

    private fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    // MARK: - 书签

    fun bookmarkPages(bookId: Int): List<Int> {
        val out = ArrayList<Int>()
        db?.rawQuery("SELECT page_id FROM bookmarks WHERE book_id=? ORDER BY page_id", arrayOf(bookId.toString()))?.use { c ->
            while (c.moveToNext()) out.add(c.getInt(0))
        }
        return out
    }

    fun isBookmarked(pageId: Int): Boolean {
        var found = false
        db?.rawQuery("SELECT 1 FROM bookmarks WHERE page_id=?", arrayOf(pageId.toString()))?.use { c ->
            found = c.moveToFirst()
        }
        return found
    }

    fun addBookmark(pageId: Int, bookId: Int) {
        val cv = ContentValues()
        cv.put("page_id", pageId)
        cv.put("book_id", bookId)
        cv.put("created_at", now())
        db?.insertWithOnConflict("bookmarks", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun removeBookmark(pageId: Int) {
        db?.delete("bookmarks", "page_id=?", arrayOf(pageId.toString()))
    }

    fun allBookmarks(): List<BookmarkRow> {
        val out = ArrayList<BookmarkRow>()
        db?.rawQuery("SELECT page_id,book_id,created_at FROM bookmarks ORDER BY rowid DESC", null)?.use { c ->
            while (c.moveToNext()) out.add(BookmarkRow(c.getInt(0), c.getInt(1), c.getString(2) ?: ""))
        }
        return out
    }

    /// 本书最近的书签（页首标签：第 1 条为「跳回」，对应网页 bm-bar 的 ORDER BY id DESC LIMIT 4）
    fun bookmarksOfBook(bookId: Int, limit: Int = 4): List<BookmarkRow> {
        val out = ArrayList<BookmarkRow>()
        db?.rawQuery(
            "SELECT page_id,book_id,created_at FROM bookmarks WHERE book_id=? ORDER BY rowid DESC LIMIT ?",
            arrayOf(bookId.toString(), limit.toString())
        )?.use { c ->
            while (c.moveToNext()) out.add(BookmarkRow(c.getInt(0), c.getInt(1), c.getString(2) ?: ""))
        }
        return out
    }

    /// 本页最近的一条笔记（对应网页 myNote 卡片）
    fun noteForPage(pageId: Int): Note? {
        db?.rawQuery(
            "SELECT id,page_id,text,created_at FROM notes WHERE page_id=? ORDER BY rowid DESC LIMIT 1",
            arrayOf(pageId.toString())
        )?.use { c ->
            if (c.moveToFirst()) {
                return Note(c.getInt(0), c.getInt(1), c.getString(2) ?: "", c.getString(3) ?: "")
            }
        }
        return null
    }

    // MARK: - 笔记

    fun addNote(pageId: Int, text: String) {
        val cv = ContentValues()
        cv.put("page_id", pageId)
        cv.put("text", text)
        cv.put("created_at", now())
        db?.insert("notes", null, cv)
    }

    fun deleteNote(id: Int) {
        db?.delete("notes", "id=?", arrayOf(id.toString()))
    }

    fun allNotes(): List<Note> {
        val out = ArrayList<Note>()
        db?.rawQuery("SELECT id,page_id,text,created_at FROM notes ORDER BY rowid DESC", null)?.use { c ->
            while (c.moveToNext()) out.add(Note(c.getInt(0), c.getInt(1), c.getString(2) ?: "", c.getString(3) ?: ""))
        }
        return out
    }

    // MARK: - 进度

    fun setProgress(bookId: Int, pageId: Int) {
        val cv = ContentValues()
        cv.put("book_id", bookId)
        cv.put("page_id", pageId)
        cv.put("updated_at", now())
        db?.insertWithOnConflict("progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun lastProgress(): Pair<Int, Int>? {
        db?.rawQuery("SELECT book_id,page_id FROM progress ORDER BY updated_at DESC LIMIT 1", null)?.use { c ->
            if (c.moveToFirst()) return c.getInt(0) to c.getInt(1)
        }
        return null
    }
}