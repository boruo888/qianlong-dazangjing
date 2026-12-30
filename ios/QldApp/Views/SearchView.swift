import SwiftUI

struct SearchView: View {
    @Environment(\.colorScheme) private var scheme
    @State private var q = ""
    @State private var result: SearchResult?
    @State private var busy = false

    var body: some View {
        let p = Palette.of(scheme)
        NavigationStack {
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    TextField("输入关键词，全藏 5,701 万字中检索…", text: $q)
                        .textFieldStyle(.roundedBorder)
                        .autocorrectionDisabled()
                        .onSubmit(run)
                    Button("检索") { run() }
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(p.accent)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)

                if busy {
                    ProgressView("检索中…").padding(.top, 30)
                    Spacer()
                } else if let r = result {
                    List {
                        if !r.titleHits.isEmpty {
                            Section("经名匹配") {
                                ForEach(r.titleHits) { b in
                                    NavigationLink(destination: BookView(bookId: b.id)) {
                                        Text(b.title).foregroundColor(p.ink)
                                    }
                                }
                            }
                        }
                        Section {
                            Text(r.total > 0
                                 ? "共找到 \(fmtInt(r.total)) 页含有「\(r.q)」，用时 \(String(format: "%.2f", r.elapsed)) 秒"
                                 : "未找到含有「\(r.q)」的经文")
                                .font(.system(size: 12)).foregroundColor(p.ink3)
                        }
                        ForEach(r.hits) { h in
                            NavigationLink(destination: ReaderView(pageId: h.id)) {
                                VStack(alignment: .leading, spacing: 3) {
                                    Text("\(h.title) · \(h.vol)")
                                        .font(.system(size: 13, weight: .semibold))
                                        .foregroundColor(p.accent)
                                    Text(h.snippet)
                                        .font(.system(size: 14))
                                        .foregroundColor(p.ink)
                                        .lineLimit(3)
                                }
                            }
                        }
                    }
                    .scrollContentBackground(.hidden)
                    .background(p.paper)
                } else {
                    Spacer()
                    Text("全藏检索")
                        .font(.system(size: 22, weight: .semibold, design: .serif))
                        .foregroundColor(p.ink3)
                    Spacer()
                }
            }
            .background(p.paper.ignoresSafeArea())
            .navigationTitle("全藏检索")
            .navigationBarTitleDisplayMode(.inline)
        }
    }

    private func run() {
        let query = q.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !query.isEmpty else { return }
        busy = true
        result = nil
        DispatchQueue.global(qos: .userInitiated).async {
            let r = SearchEngine.search(query)
            DispatchQueue.main.async {
                result = r
                busy = false
            }
        }
    }
}