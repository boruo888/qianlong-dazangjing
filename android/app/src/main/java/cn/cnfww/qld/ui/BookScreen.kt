package cn.cnfww.qld.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.cnfww.qld.Screen
import cn.cnfww.qld.data.ContentDB
import cn.cnfww.qld.data.fmtInt

@Composable
fun BookScreen(p: Palette, bookId: Int, push: (Screen) -> Unit) {
    val book = remember(bookId) { ContentDB.book(bookId) }
    val vols = remember(bookId) { ContentDB.volumes(bookId) }
    var showDigest by remember { mutableStateOf(false) }

    if (book == null) {
        Text("书籍不存在", color = p.ink3, modifier = Modifier.padding(24.dp))
        return
    }

    LazyColumn(Modifier.fillMaxSize().background(p.paper)) {
        item {
            Column(Modifier.padding(16.dp)) {
                Text(book.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink)
                if (book.translator.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(book.translator, fontSize = 12.sp, color = p.ink3)
                }
                Spacer(Modifier.height(4.dp))
                Text("${book.bookNo} · ${book.volumeCount} 卷 · ${fmtInt(book.charCount)} 字", fontSize = 12.sp, color = p.ink3)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn("开始阅读", p, filled = true) { push(Screen.Reader(book.pageStart)) }
                    Btn("✦ 全经速览", p, filled = false) { showDigest = true }
                }
            }
        }
        items(vols, key = { it.id }) { v ->
            Row(
                Modifier.fillMaxWidth().clickable { push(Screen.Reader(v.pageStart)) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(v.title, fontSize = 15.sp, color = p.ink)
                    Text("${fmtInt(v.charCount)} 字 · ${v.pageCount} 页", fontSize = 11.sp, color = p.ink3)
                }
                Text("›", fontSize = 18.sp, color = p.ink3)
            }
        }
    }

    if (showDigest) DigestDialog(p, bookId, null) { showDigest = false }
}

@Composable
fun Btn(text: String, p: Palette, filled: Boolean, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (filled) Color.White else p.accent,
        modifier = Modifier
            .background(if (filled) p.accent else p.accentSoft, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    )
}