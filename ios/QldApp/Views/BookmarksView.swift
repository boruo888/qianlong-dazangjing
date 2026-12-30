import SwiftUI

struct BookmarksView: View {
    @Environment(\.colorScheme) private var scheme
    @State private var rows: [BookmarkRow] = []

    var body: some View {
        let p = Palette.of(scheme)
        NavigationStack {
            List {
                if rows.isEmpty {
                    Text("还没有书签。在阅读页点「收藏本页」，页首会生成标签，一键跳回。")
                        .font(.system(size: 13))
                        .foregroundColor(p.ink3)
                }
                ForEach(rows) { b in
                    NavigationLink(destination: ReaderView(pageId: b.pageId)) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(ContentDB.shared.book(id: b.bookId)?.title ?? "第 \(b.pageId) 页")
                                .font(.system(size: 15, weight: .medium))
                                .foregroundColor(p.ink)
                            Text("第 \(b.pageId) 页 · \(b.createdAt)")
                                .font(.system(size: 11))
                                .foregroundColor(p.ink3)
                        }
                    }
                }
                .onDelete { idx in
                    for i in idx { UserDB.shared.removeBookmark(pageId: rows[i].pageId) }
                    rows = UserDB.shared.allBookmarks()
                }
            }
            .scrollContentBackground(.hidden)
            .background(p.paper)
            .navigationTitle("我的书签")
            .navigationBarTitleDisplayMode(.inline)
            .onAppear { rows = UserDB.shared.allBookmarks() }
        }
    }
}

struct NotesView: View {
    @Environment(\.colorScheme) private var scheme
    @State private var notes: [Note] = []

    var body: some View {
        let p = Palette.of(scheme)
        NavigationStack {
            List {
                if notes.isEmpty {
                    Text("还没有笔记。在阅读页点「笔记」写下感悟。")
                        .font(.system(size: 13))
                        .foregroundColor(p.ink3)
                }
                ForEach(notes) { n in
                    NavigationLink(destination: ReaderView(pageId: n.pageId)) {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(n.text)
                                .font(.system(size: 15))
                                .foregroundColor(p.ink)
                                .lineLimit(4)
                            Text("第 \(n.pageId) 页 · \(n.createdAt)")
                                .font(.system(size: 11))
                                .foregroundColor(p.ink3)
                        }
                    }
                }
                .onDelete { idx in
                    for i in idx { UserDB.shared.deleteNote(id: notes[i].id) }
                    notes = UserDB.shared.allNotes()
                }
            }
            .scrollContentBackground(.hidden)
            .background(p.paper)
            .navigationTitle("我的笔记")
            .navigationBarTitleDisplayMode(.inline)
            .onAppear { notes = UserDB.shared.allNotes() }
        }
    }
}