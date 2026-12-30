import Foundation

struct Category: Identifiable, Hashable {
    let id: Int
    let name: String
    let sort: Int
    let isFeatured: Bool
    let bookCount: Int
    let volumeCount: Int
    let charCount: Int
    let pageCount: Int
}

struct Book: Identifiable, Hashable {
    let id: Int
    let categoryId: Int
    let bookNo: String
    let title: String
    let translator: String
    let volumeCount: Int
    let pageCount: Int
    let charCount: Int
    let pageStart: Int
    let pageEnd: Int
}

struct Volume: Identifiable, Hashable {
    let id: Int
    let bookId: Int
    let seq: Int
    let title: String
    let charCount: Int
    let pageStart: Int
    let pageCount: Int
}

struct FamousBook: Identifiable, Hashable {
    let bookId: Int
    let sort: Int
    let shortName: String
    let title: String
    let pageStart: Int
    let volumeCount: Int
    var id: Int { bookId }
}

struct PageMeta: Hashable {
    let id: Int
    let bookId: Int
    let volumeId: Int
    let vseq: Int
    let pseq: Int
    let gseq: Int
    let chars: Int
}

struct Note: Identifiable {
    let id: Int
    let pageId: Int
    let text: String
    let createdAt: String
}

struct BookmarkRow: Identifiable {
    let pageId: Int
    let bookId: Int
    let createdAt: String
    var id: Int { pageId }
}

/// 卷标题 → 「卷第五」「卷上」这类简称（仿网站 vol_label）
func volLabel(_ title: String, seq: Int) -> String {
    let t = title.trimmingCharacters(in: .whitespacesAndNewlines)
    if t == "卷首" { return "卷首" }
    let pat = "卷\\s*(?:第)?(?:[0-9〇零一二三四五六七八九十百千两]+|[上中下])(?:\\s*[\\(（][^\\)）]{1,8}[\\)）])?"
    if let re = try? NSRegularExpression(pattern: pat) {
        let ns = t as NSString
        if let m = re.firstMatch(in: t, range: NSRange(location: 0, length: ns.length)) {
            return ns.substring(with: m.range)
                .replacingOccurrences(of: " ", with: "")
                .replacingOccurrences(of: "\t", with: "")
        }
    }
    return "第 \(seq) 卷"
}

/// 千分位整数
func fmtInt(_ n: Int) -> String {
    let f = NumberFormatter()
    f.numberStyle = .decimal
    return f.string(from: NSNumber(value: n)) ?? "\(n)"
}