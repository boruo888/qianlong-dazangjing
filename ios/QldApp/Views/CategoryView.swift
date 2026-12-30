import SwiftUI

struct CategoryView: View {
    let category: Category
    @Environment(\.colorScheme) private var scheme
    @State private var books: [Book] = []
    @State private var famous: [FamousBook] = []

    var body: some View {
        let p = Palette.of(scheme)
        List {
            Section {
                if category.isFeatured {
                    ForEach(famous) { f in
                        if f.volumeCount > 1 {
                            NavigationLink(destination: BookView(bookId: f.bookId)) { famousRow(f, p) }
                        } else {
                            NavigationLink(destination: ReaderView(pageId: f.pageStart)) { famousRow(f, p) }
                        }
                    }
                } else {
                    ForEach(books) { b in
                        NavigationLink(destination: BookView(bookId: b.id)) {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(b.title).font(.system(size: 16, weight: .medium)).foregroundColor(p.ink)
                                Text("\(b.translator.isEmpty ? "佚名" : b.translator) · \(b.volumeCount) 卷 · \(fmtInt(b.charCount)) 字")
                                    .font(.system(size: 12)).foregroundColor(p.ink3)
                            }
                        }
                    }
                }
            } header: {
                Text("\(category.name) · 共 \(category.bookCount) 部")
            }
        }
        .scrollContentBackground(.hidden)
        .background(p.paper)
        .navigationTitle(category.name)
        .navigationBarTitleDisplayMode(.inline)
        .onAppear(perform: load)
    }

    private func famousRow(_ f: FamousBook, _ p: Palette) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(f.title).font(.system(size: 16, weight: .medium)).foregroundColor(p.famous)
            Text(f.volumeCount > 1 ? "\(f.volumeCount) 卷 · 点击选卷" : "单卷 · 点击直接阅读")
                .font(.system(size: 12)).foregroundColor(p.ink3)
        }
    }

    private func load() {
        if category.isFeatured {
            if famous.isEmpty { famous = ContentDB.shared.famous() }
        } else if books.isEmpty {
            books = ContentDB.shared.books(categoryId: category.id)
        }
    }
}