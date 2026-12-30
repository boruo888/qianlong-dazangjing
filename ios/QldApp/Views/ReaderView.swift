import SwiftUI
import UIKit

struct ReaderView: View {
    @Environment(\.colorScheme) private var scheme
    @ObservedObject private var speech = SpeechService.shared

    @State private var pageId: Int
    @State private var meta: PageMeta? = nil
    @State private var content: String = ""
    @State private var bookTitle: String = ""
    @State private var volTitle: String = ""
    @State private var bookmarks: [Int] = []
    @State private var showNoteEditor = false
    @State private var noteText = ""
    @State private var showDigest = false
    @AppStorage("fontScale") private var fontScale: Double = 1.0

    init(pageId: Int) {
        _pageId = State(initialValue: pageId)
    }

    var body: some View {
        let p = Palette.of(scheme)
        GeometryReader { geo in
            ZStack {
                p.paper.ignoresSafeArea()

                VStack(spacing: 0) {
                    topBar(p)
                    ScrollView {
                        VStack(alignment: .leading, spacing: 10) {
                            if let m = meta, m.pseq == 1 {
                                Text("卐")
                                    .font(.system(size: 20, weight: .bold))
                                    .foregroundColor(p.gold)
                            }
                            Text(content)
                                .font(.system(size: CGFloat(19 * fontScale), design: .serif))
                                .foregroundColor(p.readInk)
                                .lineSpacing(12)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        .padding(.horizontal, 20)
                        .padding(.vertical, 14)
                    }
                    bottomBar(p)
                }
                .simultaneousGesture(
                    SpatialTapGesture().onEnded { v in
                        let w = geo.size.width
                        if v.location.x < w * 0.34 { prevPage() }
                        else if v.location.x > w * 0.66 { nextPage() }
                    }
                )
                .simultaneousGesture(
                    DragGesture(minimumDistance: 40).onEnded { v in
                        if v.translation.width < -60 { nextPage() }
                        else if v.translation.width > 60 { prevPage() }
                    }
                )
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            load()
            UIApplication.shared.isIdleTimerDisabled = true
        }
        .onDisappear {
            UIApplication.shared.isIdleTimerDisabled = false
            SpeechService.shared.stop()
        }
        .sheet(isPresented: $showNoteEditor) { noteEditor(p) }
        .sheet(isPresented: $showDigest) {
            if let m = meta { DigestSheet(bookId: m.bookId, volId: m.volumeId) }
        }
    }

    // MARK: - 顶部

    private func topBar(_ p: Palette) -> some View {
        VStack(spacing: 6) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(bookTitle).font(.system(size: 15, weight: .semibold)).foregroundColor(p.ink)
                    Text(volLabel(volTitle, seq: meta?.vseq ?? 1)).font(.system(size: 12)).foregroundColor(p.ink3)
                }
                Spacer()
                Button { showDigest = true } label: {
                    Text("✦ AI 解读").font(.system(size: 13, weight: .semibold)).foregroundColor(p.accent)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 6)

            HStack(spacing: 16) {
                Button { toggleBookmark() } label: {
                    Label(isBookmarked ? "已收藏" : "收藏本页", systemImage: isBookmarked ? "bookmark.fill" : "bookmark")
                }
                Button { noteText = ""; showNoteEditor = true } label: {
                    Label("笔记", systemImage: "square.and.pencil")
                }
                Button { speechToggle() } label: {
                    Label(speech.speaking ? "停止" : "朗读", systemImage: "speaker.wave.2")
                }
                Spacer()
            }
            .font(.system(size: 13))
            .foregroundColor(p.accent)
            .padding(.horizontal, 16)

            if !bookmarks.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(bookmarks, id: \.self) { bid in
                            Button { jump(to: bid) } label: {
                                Text("书签 \(ContentDB.shared.pageMeta(id: bid)?.pseq ?? bid)")
                                    .font(.system(size: 12))
                                    .padding(.horizontal, 8).padding(.vertical, 3)
                                    .background(p.accentSoft)
                                    .foregroundColor(p.accent)
                                    .clipShape(Capsule())
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                }
            }
        }
        .padding(.bottom, 6)
        .background(p.card)
    }

    // MARK: - 底部

    private func bottomBar(_ p: Palette) -> some View {
        VStack(spacing: 6) {
            HStack(spacing: 18) {
                Text("本卷第 \(meta?.pseq ?? 0) 页").font(.system(size: 12)).foregroundColor(p.ink3)
                Spacer()
                Button("A-") { fontScale = max(0.5, fontScale - 0.1) }
                Button("A") { fontScale = 1.0 }
                Button("A+") { fontScale = min(3.0, fontScale + 0.1) }
            }
            .font(.system(size: 14, weight: .semibold))
            .foregroundColor(p.accent)
            .padding(.horizontal, 16)

            Text("点击屏幕两侧翻页 · 键盘← → 翻页 · 左右滑动翻页")
                .font(.system(size: 11))
                .foregroundColor(p.ink3)
        }
        .padding(.top, 6)
        .padding(.bottom, 6)
        .background(p.paper2)
    }

    // MARK: - 逻辑

    private var isBookmarked: Bool { bookmarks.contains(pageId) }

    private func load() {
        guard let m = ContentDB.shared.pageMeta(id: pageId) else { return }
        meta = m
        content = ContentDB.shared.pageContent(id: pageId) ?? ""
        bookTitle = ContentDB.shared.book(id: m.bookId)?.title ?? ""
        volTitle = ContentDB.shared.volume(id: m.volumeId)?.title ?? ""
        bookmarks = UserDB.shared.bookmarkPages(bookId: m.bookId)
        UserDB.shared.setProgress(bookId: m.bookId, pageId: pageId)
    }

    private func prevPage() { if pageId > 1 { pageId -= 1; load() } }
    private func nextPage() { if pageId < 85527 { pageId += 1; load() } }
    private func jump(to id: Int) { pageId = id; load() }

    private func toggleBookmark() {
        guard let m = meta else { return }
        if isBookmarked { UserDB.shared.removeBookmark(pageId: pageId) }
        else { UserDB.shared.addBookmark(pageId: pageId, bookId: m.bookId) }
        bookmarks = UserDB.shared.bookmarkPages(bookId: m.bookId)
    }

    /// 朗读：读完一页自动续下一页（同一部经内）
    private func speechToggle() {
        if speech.speaking { SpeechService.shared.stop(); return }
        var cur = pageId
        var first = true
        let bid = meta?.bookId ?? 0
        SpeechService.shared.start {
            if first {
                first = false
                return ContentDB.shared.pageContent(id: cur)
            }
            let nxt = cur + 1
            if let m2 = ContentDB.shared.pageMeta(id: nxt), m2.bookId == bid {
                cur = nxt
                return ContentDB.shared.pageContent(id: nxt)
            }
            return nil
        }
    }

    private func noteEditor(_ p: Palette) -> some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 12) {
                Text("第 \(meta?.pseq ?? 0) 页 · 我的笔记")
                    .font(.system(size: 13)).foregroundColor(p.ink3)
                TextEditor(text: $noteText)
                    .frame(minHeight: 180)
                    .padding(6)
                    .background(p.card)
                Button("保存") {
                    let t = noteText.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !t.isEmpty {
                        UserDB.shared.addNote(pageId: pageId, text: t)
                        showNoteEditor = false
                    }
                }
                .font(.system(size: 16, weight: .semibold))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 12)
                .background(p.accent)
                .foregroundColor(.white)
                .clipShape(RoundedRectangle(cornerRadius: 12))
            }
            .padding(16)
            .background(p.paper.ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("取消") { showNoteEditor = false } }
            }
        }
    }
}