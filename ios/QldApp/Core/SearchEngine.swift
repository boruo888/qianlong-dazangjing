import Foundation

struct SearchHit: Identifiable {
    let id: Int
    let bookId: Int
    let title: String
    let vol: String
    let snippet: String
    let count: Int
}

struct SearchResult {
    let q: String
    let total: Int
    let hits: [SearchHit]
    let titleHits: [Book]
    let elapsed: Double
}

/// 全藏检索：与网站 search.php 同一套语义（单字→search_uni；二元组交集；≥3 字回原文校验并按出现次数排序）
enum SearchEngine {
    /// 去标点/空白（等价原正则 [\s\u3000\u00a0]+|[。！？…]）
    /// 不用 NSRegularExpression：它每页 0.1ms+，几千候选页就是几十秒；手写扫描快 5–10 倍
    private static let dropScalars: Set<Unicode.Scalar> = {
        var s = Set<Unicode.Scalar>()
        for ch in "。！？；，：、（）()《》【】「」『』“”‘’…—-·,.!?;:'\"[]{}<>~`@#$%^&*_+=|\\/" {
            s.insert(ch.unicodeScalars.first!)
        }
        for ch in " \t\n\r\u{0B}\u{0C}\u{3000}\u{00A0}" {
            s.insert(ch.unicodeScalars.first!)
        }
        return s
    }()

    static func norm(_ s: String) -> String {
        var out = String.UnicodeScalarView()
        out.reserveCapacity(s.unicodeScalars.count)
        for u in s.unicodeScalars where !dropScalars.contains(u) { out.append(u) }
        return String(out)
    }

    static func decodePostings(_ blob: Data) -> [Int] {
        guard let raw = zlibInflate(blob) else { return [] }
        let b = [UInt8](raw)
        var out: [Int] = []
        var cur = 0
        var i = 0
        while i < b.count {
            var shift = 0
            var v = 0
            while i < b.count {
                let x = Int(b[i]); i += 1
                v |= (x & 0x7f) << shift
                shift += 7
                if x & 0x80 == 0 { break }
            }
            cur += v
            out.append(cur)
        }
        return out
    }

    static func search(_ raw: String, page: Int = 1, per: Int = 20) -> SearchResult {
        let t0 = Date()
        let q = norm(raw)
        var total = 0
        var ids: [Int] = []
        var counts: [Int: Int] = [:]

        if !q.isEmpty {
            let chs = Array(q)
            if chs.count == 1 {
                if let row = ContentDB.shared.termRow(table: "search_uni", term: q) {
                    ids = decodePostings(row.blob)
                    total = ids.count
                }
            } else {
                var bigrams: [String] = []
                var seen = Set<String>()
                for i in 0..<(chs.count - 1) {
                    let bg = String(chs[i...i + 1])
                    if seen.insert(bg).inserted { bigrams.append(bg) }
                }
                var rows: [(df: Int, blob: Data)] = []
                var ok = true
                for bg in bigrams {
                    if let r = ContentDB.shared.termRow(table: "search_terms", term: bg) {
                        rows.append(r)
                    } else { ok = false; break }
                }
                if ok && !rows.isEmpty {
                    rows.sort { $0.df < $1.df }
                    var cand = decodePostings(rows[0].blob)
                    for r in rows.dropFirst() where !cand.isEmpty {
                        let arr = Set(decodePostings(r.blob))
                        cand = cand.filter { arr.contains($0) }
                    }
                    if chs.count == 2 {
                        ids = cand
                        total = ids.count
                    } else if !cand.isEmpty {
                        for pid in cand.prefix(12000) {
                            if let content = ContentDB.shared.pageContent(id: pid) {
                                let t = norm(content)
                                var c = 0
                                var idx = t.startIndex
                                while let r = t.range(of: q, range: idx..<t.endIndex) {
                                    c += 1
                                    idx = r.upperBound
                                }
                                if c > 0 { counts[pid] = c }
                            }
                        }
                        ids = counts.keys.sorted { a, b in
                            let ca = counts[a] ?? 0, cb = counts[b] ?? 0
                            return ca != cb ? ca > cb : a < b
                        }
                        total = ids.count
                    }
                }
            }
        }

        // 经名匹配
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        let titleHits = trimmed.isEmpty ? [] : ContentDB.shared.books(titleLike: trimmed)

        // 分页
        let pages = max(1, (total + per - 1) / per)
        let p = min(max(1, page), pages)
        let slice = Array(ids.dropFirst((p - 1) * per).prefix(per))
        var hits: [SearchHit] = []
        for pid in slice {
            guard let meta = ContentDB.shared.pageMeta(id: pid) else { continue }
            let bt = ContentDB.shared.book(id: meta.bookId)?.title ?? ""
            let vt = ContentDB.shared.volume(id: meta.volumeId)?.title ?? ""
            let vl = volLabel(vt, seq: meta.vseq)
            let content = ContentDB.shared.pageContent(id: pid) ?? ""
            hits.append(SearchHit(id: pid, bookId: meta.bookId, title: bt,
                                  vol: "\(vl) · 第 \(meta.pseq) 页",
                                  snippet: snippet(content, q), count: counts[pid] ?? 1))
        }
        return SearchResult(q: q, total: total, hits: hits, titleHits: titleHits, elapsed: Date().timeIntervalSince(t0))
    }

    private static func snippet(_ content: String, _ q: String) -> String {
        let s = content.replacingOccurrences(of: "\n", with: " ")
        if let r = s.range(of: q) {
            let start = s.index(r.lowerBound, offsetBy: -42, limitedBy: s.startIndex) ?? s.startIndex
            let end = s.index(r.upperBound, offsetBy: 70, limitedBy: s.endIndex) ?? s.endIndex
            return (start > s.startIndex ? "…" : "") + String(s[start..<end]) + (end < s.endIndex ? "…" : "")
        }
        return String(s.prefix(90))
    }
}