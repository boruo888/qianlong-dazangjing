package cn.cnfww.qld.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class SearchHit(
    val id: Int, val bookId: Int, val title: String, val vol: String,
    val snippet: String, val count: Int
)

data class SearchResult(
    val q: String, val total: Int, val hits: List<SearchHit>,
    val titleHits: List<Book>, val elapsed: Double
)

/// 全藏检索：与网站 search.php / iOS 版同一套语义
object SearchEngine {
    /// 去标点/空白用的查找表（等价于原来的正则 [\s\u3000\u00a0]+|[。！？…]）
    /// 不用 Regex：java.util.regex 在长中文串上每页 0.11ms，手写循环 0.017ms（差 6.5 倍）
    private val DROP: BooleanArray = BooleanArray(65536).also { a ->
        for (c in "。！？；，：、（）()《》【】「」『』“”‘’…—-·,.!?;:'\"[]{}<>~`@#\$%^&*_+=|\\/".toCharArray()) {
            a[c.toInt()] = true
        }
        for (c in " \t\n\r\u000B\u000C\u3000\u00a0".toCharArray()) a[c.toInt()] = true
    }

    fun norm(s: String): String {
        // 绝大多数正文含标点，直接一趟过滤成新串
        val sb = StringBuilder(s.length)
        for (c in s) {
            if (!DROP[c.toInt()]) sb.append(c)
        }
        return sb.toString()
    }

    fun decodePostings(blob: ByteArray): IntArray {
        val raw = ContentDB.zlibInflate(blob)
        val out = ArrayList<Int>()
        var cur = 0
        var i = 0
        while (i < raw.size) {
            var shift = 0
            var v = 0
            while (i < raw.size) {
                val x = raw[i].toInt() and 0xFF
                i++
                v = v or ((x and 0x7F) shl shift)
                shift += 7
                if (x and 0x80 == 0) break
            }
            cur += v
            out.add(cur)
        }
        return out.toIntArray()
    }

    suspend fun search(raw: String, page: Int = 1, per: Int = 20): SearchResult {
        val t0 = System.currentTimeMillis()
        val q = norm(raw)
        var total = 0
        var ids: IntArray = IntArray(0)
        val counts = HashMap<Int, Int>()

        if (q.isNotEmpty()) {
            val chs = q.toCharArray()
            if (chs.size == 1) {
                val row = ContentDB.termRow("search_uni", q)
                if (row != null) {
                    ids = decodePostings(row.second)
                    total = ids.size
                }
            } else {
                val bigrams = LinkedHashSet<String>()
                for (i in 0 until chs.size - 1) {
                    bigrams.add(String(charArrayOf(chs[i], chs[i + 1])))
                }
                val rows = ArrayList<Pair<Int, ByteArray>>()
                var ok = true
                for (bg in bigrams) {
                    val r = ContentDB.termRow("search_terms", bg)
                    if (r == null) {
                        ok = false
                        break
                    }
                    rows.add(r)
                }
                if (ok && rows.isNotEmpty()) {
                    val sorted = rows.sortedBy { it.first }
                    var cand: IntArray = decodePostings(sorted[0].second)
                    for (k in 1 until sorted.size) {
                        if (cand.isEmpty()) break
                        val arr = decodePostings(sorted[k].second).toHashSet()
                        cand = cand.filter { arr.contains(it) }.toIntArray()
                    }
                    if (chs.size == 2) {
                        ids = cand
                        total = ids.size
                    } else if (cand.isNotEmpty()) {
                        // 回原文校验：候选页分批 IN 查询 + 4 路并发解压计数
                        val found = HashMap<Int, Int>()
                        val list = cand.take(12000).toList()
                        coroutineScope {
                            val jobs = list.chunked(400).map { ch ->
                                async(Dispatchers.Default) {
                                    val out = ArrayList<Pair<Int, Int>>()
                                    for ((pid, blob) in ContentDB.pagesByIds(ch)) {
                                        val text = String(ContentDB.zlibInflate(blob), Charsets.UTF_8)
                                        val c = countMatches(text, q)
                                        if (c > 0) out.add(pid to c)
                                    }
                                    out
                                }
                            }
                            for (j in jobs) {
                                for (p in j.await()) found[p.first] = p.second
                            }
                        }
                        ids = found.keys.sortedWith(
                            compareByDescending<Int> { found[it] ?: 0 }.thenBy { it }
                        ).toIntArray()
                        counts.putAll(found)
                        total = ids.size
                    }
                }
            }
        }

        val trimmed = raw.trim()
        val titleHits = if (trimmed.isEmpty()) emptyList() else ContentDB.booksLike(trimmed)

        val pages = maxOf(1, (total + per - 1) / per)
        val p = page.coerceIn(1, pages)
        val slice = ids.drop((p - 1) * per).take(per)
        val hits = ArrayList<SearchHit>()
        for (pid in slice) {
            val meta = ContentDB.pageMeta(pid) ?: continue
            val bt = ContentDB.book(meta.bookId)?.title ?: ""
            val vt = ContentDB.volume(meta.volumeId)?.title ?: ""
            val vl = volLabel(vt, meta.vseq)
            val content = ContentDB.pageContent(pid) ?: ""
            hits.add(SearchHit(pid, meta.bookId, bt, "$vl · 第 ${meta.pseq} 页", snippet(content, q), counts[pid] ?: 1))
        }
        val elapsed = (System.currentTimeMillis() - t0) / 1000.0
        return SearchResult(q, total, hits, titleHits, elapsed)
    }

    /// 去标点/空白后，数 q 在正文里出现的次数（不重叠，等价于 split(q).size-1，但不分配数组）
    private fun countMatches(content: String, q: String): Int {
        val t = norm(content)
        var c = 0
        var i = 0
        while (true) {
            val k = t.indexOf(q, i)
            if (k < 0) break
            c++
            i = k + q.length
        }
        return c
    }

    private fun snippet(content: String, q: String): String {
        val s = content.replace("\n", " ")
        val idx = s.indexOf(q)
        if (idx >= 0) {
            val start = maxOf(0, idx - 42)
            val end = minOf(s.length, idx + q.length + 70)
            val pre = if (start > 0) "…" else ""
            val post = if (end < s.length) "…" else ""
            return pre + s.substring(start, end) + post
        }
        return s.take(90)
    }
}