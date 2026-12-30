package cn.cnfww.qld.data

import java.text.NumberFormat
import java.util.Locale

data class Category(
    val id: Int, val name: String, val sort: Int, val isFeatured: Boolean,
    val bookCount: Int, val volumeCount: Int, val charCount: Int, val pageCount: Int
)

data class Book(
    val id: Int, val categoryId: Int, val bookNo: String, val title: String, val translator: String,
    val volumeCount: Int, val pageCount: Int, val charCount: Int, val pageStart: Int, val pageEnd: Int
)

data class Volume(
    val id: Int, val bookId: Int, val seq: Int, val title: String,
    val charCount: Int, val pageStart: Int, val pageCount: Int
)

data class FamousBook(
    val bookId: Int, val sort: Int, val shortName: String, val title: String,
    val pageStart: Int, val volumeCount: Int
)

data class PageMeta(
    val id: Int, val bookId: Int, val volumeId: Int,
    val vseq: Int, val pseq: Int, val gseq: Int, val chars: Int
)

data class Note(val id: Int, val pageId: Int, val text: String, val createdAt: String)

data class BookmarkRow(val pageId: Int, val bookId: Int, val createdAt: String)

/** 卷标题 → 「卷第五」「卷上」这类简称（仿网站 vol_label） */
fun volLabel(title: String, seq: Int): String {
    val t = title.trim()
    if (t == "卷首") return "卷首"
    val re = Regex("卷\\s*(?:第)?(?:[0-9〇零一二三四五六七八九十百千两]+|[上中下])(?:\\s*[\\(（][^\\)）]{1,8}[\\)）])?")
    val m = re.find(t)
    if (m != null) return m.value.replace(" ", "").replace("\t", "")
    return "第 $seq 卷"
}

/** 千分位整数 */
fun fmtInt(n: Int): String = NumberFormat.getNumberInstance(Locale.US).format(n)