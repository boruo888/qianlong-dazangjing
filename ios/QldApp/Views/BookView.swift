import SwiftUI

struct BookView: View {
    let bookId: Int
    @Environment(\.colorScheme) private var scheme
    @State private var book: Book?
    @State private var vols: [Volume] = []
    @State private var showDigest = false

    var body: some View {
        let p = Palette.of(scheme)
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                if let b = book {
                    Text(b.title)
                        .font(.system(size: 26, weight: .bold, design: .serif))
                        .foregroundColor(p.ink)
                    if !b.translator.isEmpty {
                        Text(b.translator).font(.system(size: 13)).foregroundColor(p.ink2)
                    }
                    Text("\(b.volumeCount) 卷 · \(fmtInt(b.charCount)) 字 · \(fmtInt(b.pageCount)) 页")
                        .font(.system(size: 12)).foregroundColor(p.ink3)

                    HStack(spacing: 12) {
                        NavigationLink(destination: ReaderView(pageId: b.pageStart)) {
                            Text("开始阅读")
                                .font(.system(size: 16, weight: .semibold))
                                .foregroundColor(.white)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(p.accent)
                                .clipShape(RoundedRectangle(cornerRadius: 12))
                        }
                        .buttonStyle(.plain)

                        Button {
                            showDigest = true
                        } label: {
                            Text("✦ 全经速览")
                                .font(.system(size: 16, weight: .semibold))
                                .foregroundColor(p.accent)
                                .padding(.vertical, 12)
                                .padding(.horizontal, 14)
                                .background(p.accentSoft)
                                .clipShape(RoundedRectangle(cornerRadius: 12))
                        }
                        .buttonStyle(.plain)
                    }

                    Divider().background(p.line)

                    Text("目录 · 共 \(vols.count) 卷")
                        .font(.system(size: 15, weight: .semibold)).foregroundColor(p.ink2)

                    ForEach(vols) { v in
                        NavigationLink(destination: ReaderView(pageId: v.pageStart)) {
                            HStack(alignment: .top) {
                                Text(v.title)
                                    .font(.system(size: 15))
                                    .foregroundColor(p.ink)
                                    .multilineTextAlignment(.leading)
                                Spacer()
                                Text("\(v.pageCount) 页")
                                    .font(.system(size: 12))
                                    .foregroundColor(p.ink3)
                            }
                            .padding(.vertical, 10)
                            .padding(.horizontal, 10)
                            .background(p.card)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 24)
        }
        .background(p.paper)
        .navigationBarTitleDisplayMode(.inline)
        .onAppear(perform: load)
        .sheet(isPresented: $showDigest) {
            DigestSheet(bookId: bookId, volId: nil)
        }
    }

    private func load() {
        if book == nil { book = ContentDB.shared.book(id: bookId) }
        if vols.isEmpty { vols = ContentDB.shared.volumes(bookId: bookId) }
    }
}