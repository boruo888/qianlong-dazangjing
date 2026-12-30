import SwiftUI

struct DigestSheet: View {
    let bookId: Int
    let volId: Int?

    @Environment(\.colorScheme) private var scheme
    @Environment(\.dismiss) private var dismiss
    @ObservedObject private var speech = SpeechService.shared
    @State private var tab = 0
    @State private var volText = ""
    @State private var bookText = ""

    private var current: String {
        if volId == nil { return bookText }
        return tab == 0 ? volText : bookText
    }

    var body: some View {
        let p = Palette.of(scheme)
        VStack(spacing: 0) {
            HStack(spacing: 12) {
                Text("✦ AI 解读")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundColor(p.ink)
                Spacer()
                Button {
                    if speech.speaking { SpeechService.shared.stop() }
                    else { SpeechService.shared.speakOnce(cleanForRead(current)) }
                } label: {
                    Text(speech.speaking ? "⏹ 停止" : "🔊 朗读")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(p.accent)
                }
                Button("关闭") { dismiss() }
                    .font(.system(size: 13))
                    .foregroundColor(p.ink3)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)

            if volId != nil {
                Picker("", selection: $tab) {
                    Text("本卷解读").tag(0)
                    Text("全经速览").tag(1)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)
                .padding(.bottom, 8)
            }

            ScrollView {
                Text(pretty(current))
                    .font(.system(size: 15))
                    .foregroundColor(p.ink)
                    .lineSpacing(8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(16)
            }
        }
        .background(p.paper.ignoresSafeArea())
        .onAppear(perform: load)
    }

    private func load() {
        if let v = volId, volText.isEmpty {
            volText = ContentDB.shared.digest(skey: "vol:\(v)") ?? "（本卷暂无解读）"
        }
        if bookText.isEmpty {
            bookText = ContentDB.shared.digest(skey: "book:\(bookId)") ?? "（全经暂无速览）"
        }
    }

    /// 显示用：一句话主旨 → 概览；痛点 → 主旨（与网页一致）
    private func pretty(_ s: String) -> String {
        s.replacingOccurrences(of: "【一句话主旨】", with: "【概览】")
            .replacingOccurrences(of: "【痛点】", with: "【主旨】")
    }

    /// 朗读用：去【】、去项目符号
    private func cleanForRead(_ s: String) -> String {
        var t = pretty(s)
        if let re = try? NSRegularExpression(pattern: "【([^】]{1,24})】") {
            let ns = t as NSString
            t = re.stringByReplacingMatches(in: t, range: NSRange(location: 0, length: ns.length), withTemplate: "$1，")
        }
        t = t.components(separatedBy: "\n")
            .map { $0.hasPrefix("- ") ? String($0.dropFirst(2)) : $0 }
            .joined(separator: "\n")
        return t
    }
}