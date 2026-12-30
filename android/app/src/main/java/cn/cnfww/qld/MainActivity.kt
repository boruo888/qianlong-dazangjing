package cn.cnfww.qld

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import cn.cnfww.qld.data.ContentDB
import cn.cnfww.qld.data.UserDB
import cn.cnfww.qld.tts.Speech
import cn.cnfww.qld.ui.BookScreen
import cn.cnfww.qld.ui.BookmarksScreen
import cn.cnfww.qld.ui.CategoryScreen
import cn.cnfww.qld.ui.HomeScreen
import cn.cnfww.qld.ui.NotesScreen
import cn.cnfww.qld.ui.ReaderScreen
import cn.cnfww.qld.ui.SearchScreen
import cn.cnfww.qld.ui.SettingsScreen
import cn.cnfww.qld.ui.palette

sealed interface Screen {
    object Home : Screen
    object Search : Screen
    object Bookmarks : Screen
    object Notes : Screen
    object Settings : Screen
    data class Category(val id: Int) : Screen
    data class Book(val id: Int) : Screen
    data class Reader(val pageId: Int) : Screen
}

/// 首页搜索条 / 热词 → 切到「搜索」Tab 并带词检索
object SearchBus {
    var pending by mutableStateOf<String?>(null)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContentDB.init(applicationContext)
        UserDB.init(applicationContext)
        AppPrefs.init(applicationContext)
        Speech.init(applicationContext)
        setContent { QldRoot() }
    }
}

@Composable
fun QldRoot() {
    val dark = when (AppPrefs.theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val p = palette(dark)
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val push: (Screen) -> Unit = { stack.add(it) }
    val pop: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    BackHandler(enabled = stack.size > 1) { pop() }

    val scheme = if (dark) darkColorScheme(
        primary = p.accent, background = p.paper, surface = p.card,
        onBackground = p.ink, onSurface = p.ink
    ) else lightColorScheme(
        primary = p.accent, background = p.paper, surface = p.card,
        onBackground = p.ink, onSurface = p.ink
    )

    MaterialTheme(colorScheme = scheme) {
        Scaffold(
            containerColor = p.paper,
            bottomBar = {
                if (stack.size == 1) {
                    NavigationBar(containerColor = p.card) {
                        val tabs = listOf<Triple<Screen, String, ImageVector>>(
                            Triple(Screen.Home, "首页", Icons.Filled.Home),
                            Triple(Screen.Search, "搜索", Icons.Filled.Search),
                            Triple(Screen.Bookmarks, "书签", Icons.Filled.Star),
                            Triple(Screen.Notes, "笔记", Icons.Filled.Edit),
                            Triple(Screen.Settings, "设置", Icons.Filled.Settings),
                        )
                        tabs.forEach { (sc, label, icon) ->
                            NavigationBarItem(
                                selected = stack.last() == sc,
                                onClick = {
                                    stack.clear()
                                    stack.add(sc)
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                when (val cur = stack.last()) {
                    is Screen.Home -> HomeScreen(p, push) { q ->
                        SearchBus.pending = q
                        stack.clear()
                        stack.add(Screen.Search)
                    }
                    is Screen.Category -> CategoryScreen(p, cur.id, push)
                    is Screen.Book -> BookScreen(p, cur.id, push)
                    is Screen.Reader -> ReaderScreen(p, cur.pageId, push) { sc ->
                        stack.clear()
                        stack.add(sc)
                    }
                    is Screen.Search -> SearchScreen(p, push)
                    is Screen.Bookmarks -> BookmarksScreen(p, push)
                    is Screen.Notes -> NotesScreen(p, push)
                    is Screen.Settings -> SettingsScreen(p)
                }
            }
        }
    }
}