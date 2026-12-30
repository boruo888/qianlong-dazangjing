package cn.cnfww.qld.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.cnfww.qld.Screen
import cn.cnfww.qld.SearchBus
import cn.cnfww.qld.data.SearchEngine
import cn.cnfww.qld.data.SearchResult
import cn.cnfww.qld.data.fmtInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SearchScreen(p: Palette, push: (Screen) -> Unit) {
    var q by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<SearchResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(1) }
    val scope = rememberCoroutineScope()

    fun run(pg: Int) {
        val query = q.trim()
        if (query.isEmpty()) return
        busy = true
        page = pg
        scope.launch {
            val r = withContext(Dispatchers.IO) { SearchEngine.search(query, pg) }
            result = r
            busy = false
        }
    }

    // 首页搜索条 / 试搜热词进来时：带词并自动检索
    LaunchedEffect(Unit) {
        val pend = SearchBus.pending
        if (pend != null) {
            SearchBus.pending = null
            q = pend
            run(1)
        }
    }

    Column(Modifier.fillMaxSize().background(p.paper)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("全藏 5,701 万字中检索…", fontSize = 14.sp) },
                singleLine = true
            )
            Spacer(Modifier.width(4.dp))
            TextButton(onClick = { run(1) }) { Text("检索") }
        }

        if (busy) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val r = result
            if (r == null) {
                Column(Modifier.padding(24.dp)) {
                    Text("输入关键词开始检索 · 单字、词语、整句均可", fontSize = 13.sp, color = p.ink3)
                }
            } else {
                LazyColumn(Modifier.weight(1f)) {
                    if (r.titleHits.isNotEmpty()) {
                        item(key = "th") {
                            Text(
                                "经名匹配",
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.ink3,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        items(r.titleHits, key = { "b" + it.id }) { b ->
                            Text(
                                b.title,
                                fontSize = 15.sp, color = p.accent,
                                modifier = Modifier.fillMaxWidth().clickable { push(Screen.Book(b.id)) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                    item(key = "sum") {
                        Text(
                            if (r.total > 0) "共找到 ${fmtInt(r.total)} 页含有「${r.q}」 · 用时 ${"%.2f".format(r.elapsed)} 秒"
                            else "未找到含有「${r.q}」的页面",
                            fontSize = 12.sp, color = p.ink3,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(r.hits, key = { it.id }) { h ->
                        Column(
                            Modifier.fillMaxWidth().clickable { push(Screen.Reader(h.id)) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text("${h.title} · ${h.vol}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.accent)
                            Spacer(Modifier.height(3.dp))
                            Text(h.snippet, fontSize = 14.sp, color = p.ink, lineHeight = 21.sp)
                        }
                    }
                    if (r.total > 20) {
                        item(key = "pager") {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { run(page - 1) }, enabled = page > 1) { Text("上一页") }
                                Text("第 $page / ${(r.total + 19) / 20} 页", fontSize = 12.sp, color = p.ink3)
                                TextButton(onClick = { run(page + 1) }, enabled = page * 20 < r.total) { Text("下一页") }
                            }
                        }
                    }
                }
            }
        }
    }
}