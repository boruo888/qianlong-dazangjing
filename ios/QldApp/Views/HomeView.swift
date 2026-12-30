import SwiftUI

struct HomeView: View {
    @Environment(\.colorScheme) private var scheme
    @State private var cats: [Category] = []
    @State private var famous: [FamousBook] = []

    private var mainCats: [Category] { cats.filter { !$0.isFeatured } }
    private var nBooks: Int { mainCats.reduce(0) { $0 + $1.bookCount } }
    private var nVols: Int { mainCats.reduce(0) { $0 + $1.volumeCount } }
    private var nChars: Int { mainCats.reduce(0) { $0 + $1.charCount } }

    var body: some View {
        let p = Palette.of(scheme)
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    // Hero
                    VStack(alignment: .leading, spacing: 6) {
                        Text("乾隆大藏经")
                            .font(.system(size: 34, weight: .bold, design: .serif))
                            .foregroundColor(p.ink)
                        Text("雍正十一年至乾隆三年敕修 · 又称《清藏》或《龙藏》")
                            .font(.system(size: 13))
                            .foregroundColor(p.ink3)
                        Text("共收录 \(fmtInt(nBooks)) 部 · \(fmtInt(nVols)) 卷 · \(fmtInt(nChars)) 字")
                            .font(.system(size: 13))
                            .foregroundColor(p.ink2)
                    }
                    .padding(.top, 10)

                    // 常读经典
                    if !famous.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("常读经典")
                                .font(.system(size: 18, weight: .semibold))
                                .foregroundColor(p.famous)
                            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 4), spacing: 8) {
                                ForEach(famous) { f in
                                    Group {
                                        if f.volumeCount > 1 {
                                            NavigationLink(destination: BookView(bookId: f.bookId)) { famousCell(f, p) }
                                        } else {
                                            NavigationLink(destination: ReaderView(pageId: f.pageStart)) { famousCell(f, p) }
                                        }
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                        .padding(12)
                        .background(p.famousSoft)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                    }

                    // 十七大类目
                    VStack(alignment: .leading, spacing: 10) {
                        Text("经藏目录")
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundColor(p.ink)
                        LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                            ForEach(mainCats) { c in
                                NavigationLink(destination: CategoryView(category: c)) {
                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(c.name)
                                            .font(.system(size: 16, weight: .semibold))
                                            .foregroundColor(p.ink)
                                        Text("\(c.bookCount) 部 · \(fmtInt(c.charCount)) 字")
                                            .font(.system(size: 11))
                                            .foregroundColor(p.ink3)
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .padding(12)
                                    .background(p.card)
                                    .clipShape(RoundedRectangle(cornerRadius: 12))
                                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(p.line, lineWidth: 1))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    // 页脚
                    VStack(spacing: 4) {
                        Text("全藏共分正藏和续藏两类  正藏共485函")
                            .font(.system(size: 12))
                            .foregroundColor(p.ink3)
                        Text("欢迎提出宝贵意见 ❖ 运维微信：WZJJKFQ")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundColor(p.ink2)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.top, 10)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 24)
            }
            .background(p.paper.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
            .onAppear(perform: load)
        }
    }

    private func famousCell(_ f: FamousBook, _ p: Palette) -> some View {
        VStack(spacing: 4) {
            Text(f.shortName)
                .font(.system(size: 15, weight: .semibold))
                .foregroundColor(p.famous)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            if f.volumeCount > 1 {
                Text("\(f.volumeCount) 卷")
                    .font(.system(size: 10))
                    .foregroundColor(p.ink3)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 10)
        .background(p.card)
        .clipShape(RoundedRectangle(cornerRadius: 10))
    }

    private func load() {
        if cats.isEmpty { cats = ContentDB.shared.categories() }
        if famous.isEmpty { famous = ContentDB.shared.famous() }
    }
}