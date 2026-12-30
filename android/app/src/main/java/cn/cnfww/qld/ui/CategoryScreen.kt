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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.cnfww.qld.Screen
import cn.cnfww.qld.data.ContentDB
import cn.cnfww.qld.data.fmtInt

@Composable
fun CategoryScreen(p: Palette, categoryId: Int, push: (Screen) -> Unit) {
    val cats = remember { ContentDB.categories() }
    val cat = cats.firstOrNull { it.id == categoryId }
    if (cat == null) {
        Text("类目不存在", color = p.ink3, modifier = Modifier.padding(24.dp))
        return
    }
    val books = remember(categoryId) { if (cat.isFeatured) emptyList() else ContentDB.books(categoryId) }
    val famous = remember(categoryId) { if (cat.isFeatured) ContentDB.famous() else emptyList() }

    LazyColumn(Modifier.fillMaxSize().background(p.paper)) {
        item {
            Column(Modifier.padding(16.dp)) {
                Text(cat.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink)
                Spacer(Modifier.height(2.dp))
                Text("共 ${cat.bookCount} 部 · ${fmtInt(cat.charCount)} 字", fontSize = 12.sp, color = p.ink3)
            }
        }
        if (cat.isFeatured) {
            items(famous, key = { it.bookId }) { f ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        push(if (f.volumeCount > 1) Screen.Book(f.bookId) else Screen.Reader(f.pageStart))
                    }.padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(f.shortName, fontSize = 16.sp, color = p.ink)
                        Text(f.title, fontSize = 12.sp, color = p.ink3)
                    }
                    Text("${f.volumeCount} 卷", fontSize = 12.sp, color = p.ink3)
                }
            }
        } else {
            items(books, key = { it.id }) { b ->
                Row(
                    Modifier.fillMaxWidth().clickable { push(Screen.Book(b.id)) }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(b.title, fontSize = 16.sp, color = p.ink)
                        Text(
                            "${b.translator} · ${b.volumeCount} 卷 · ${fmtInt(b.charCount)} 字",
                            fontSize = 12.sp, color = p.ink3
                        )
                    }
                }
            }
        }
    }
}