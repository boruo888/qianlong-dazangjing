package cn.cnfww.qld.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.cnfww.qld.Screen
import cn.cnfww.qld.data.ContentDB
import cn.cnfww.qld.data.Note
import cn.cnfww.qld.data.UserDB

@Composable
fun BookmarksScreen(p: Palette, push: (Screen) -> Unit) {
    var rows by remember { mutableStateOf(UserDB.allBookmarks()) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) { rows = UserDB.allBookmarks() }

    LazyColumn(Modifier.fillMaxSize().background(p.paper)) {
        item {
            Text("书签", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(16.dp))
        }
        if (rows.isEmpty()) {
            item {
                Text(
                    "还没有书签。阅读时点「☆ 收藏本页」即可按页收藏，读页顶部出现标签可一键跳回，跨会话保存。",
                    fontSize = 13.sp, color = p.ink3, modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
        items(rows, key = { it.pageId }) { b ->
            val meta = remember(b.pageId) { ContentDB.pageMeta(b.pageId) }
            val title = remember(b.pageId) { ContentDB.book(b.bookId)?.title ?: "" }
            Row(
                Modifier.fillMaxWidth().clickable { push(Screen.Reader(b.pageId)) }
                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 15.sp, color = p.ink)
                    Text("第 ${meta?.pseq ?: 0} 页 · ${b.createdAt}", fontSize = 11.sp, color = p.ink3)
                }
                Text(
                    "删除", fontSize = 12.sp, color = p.ink3,
                    modifier = Modifier.clickable {
                        UserDB.removeBookmark(b.pageId)
                        tick++
                    }.padding(8.dp)
                )
            }
        }
    }
}

@Composable
fun NotesScreen(p: Palette, push: (Screen) -> Unit) {
    var rows by remember { mutableStateOf<List<Note>>(UserDB.allNotes()) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) { rows = UserDB.allNotes() }

    LazyColumn(Modifier.fillMaxSize().background(p.paper)) {
        item {
            Text("阅读笔记", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(16.dp))
        }
        if (rows.isEmpty()) {
            item {
                Text(
                    "还没有笔记。阅读时点「✎ 笔记」按页记下感悟。",
                    fontSize = 13.sp, color = p.ink3, modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
        items(rows, key = { it.id }) { n ->
            val title = remember(n.pageId) { ContentDB.book(ContentDB.pageMeta(n.pageId)?.bookId ?: 0)?.title ?: "" }
            val meta = remember(n.pageId) { ContentDB.pageMeta(n.pageId) }
            Column(
                Modifier.fillMaxWidth().clickable { push(Screen.Reader(n.pageId)) }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$title · 第 ${meta?.pseq ?: 0} 页",
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.accent,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "删除", fontSize = 12.sp, color = p.ink3,
                        modifier = Modifier.clickable {
                            UserDB.deleteNote(n.id)
                            tick++
                        }.padding(6.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(n.text, fontSize = 14.sp, color = p.ink, lineHeight = 21.sp)
                Spacer(Modifier.height(2.dp))
                Text(n.createdAt, fontSize = 11.sp, color = p.ink3)
            }
        }
    }
}