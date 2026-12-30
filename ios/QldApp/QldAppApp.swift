import SwiftUI

@main
struct QldApp: App {
    @AppStorage("theme") private var theme: String = "system"

    var body: some Scene {
        WindowGroup {
            RootView()
                .preferredColorScheme(theme == "light" ? .light : (theme == "dark" ? .dark : nil))
        }
    }
}

struct RootView: View {
    var body: some View {
        TabView {
            HomeView()
                .tabItem { Label("首页", systemImage: "house") }
            SearchView()
                .tabItem { Label("搜索", systemImage: "magnifyingglass") }
            BookmarksView()
                .tabItem { Label("书签", systemImage: "bookmark") }
            NotesView()
                .tabItem { Label("笔记", systemImage: "square.and.pencil") }
            SettingsView()
                .tabItem { Label("设置", systemImage: "gearshape") }
        }
    }
}