package cn.cnfww.qld.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.cnfww.qld.Screen
import cn.cnfww.qld.data.Category
import cn.cnfww.qld.data.ContentDB
import cn.cnfww.qld.data.UserDB
import cn.cnfww.qld.data.fmtInt

/// 类目简介（照网页 helpers.php cat_desc）
private val CAT_DESC = mapOf(
    "常读经典" to "常读名篇：心经、金刚经、地藏经、圆觉经等十九部",
    "大乘般若部" to "般若系经典，《大般若波罗蜜多经》等",
    "大乘宝积部" to "宝积系经典，《大宝积经》等",
    "大乘大集部" to "大集系经典，《大方等大集经》等",
    "大乘华严部" to "华严系经典，《大方广佛华严经》等",
    "大乘涅槃部" to "涅槃系经典，《大般涅槃经》等",
    "大乘五大部外重译经" to "五大部之外的重译大乘经",
    "大乘单译经" to "单译本大乘经",
    "大乘律" to "大乘律典",
    "大乘论" to "大乘论典",
    "宋元入藏诸大小乘经" to "宋元时期入藏的大小乘经",
    "宋元续入藏诸论" to "宋元续入藏的论典",
    "西土圣贤撰集" to "印度圣贤所撰集",
    "小乘阿含部" to "四阿含等小乘经",
    "小乘单译经" to "小乘单译经",
    "小乘律" to "小乘律典",
    "小乘论" to "小乘论典",
    "此土著述" to "中国本土撰述：注疏、史传、语录等",
)

private val HOT_TERMS = listOf("般若", "菩提心", "如是我闻", "观世音", "涅槃", "阿弥陀佛", "五蕴", "布施")

private const val CREAM = 0xFFFFF7EA

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(p: Palette, push: (Screen) -> Unit, openSearch: (String?) -> Unit) {
    val cats = remember { ContentDB.categories() }
    val famous = remember { ContentDB.famous() }
    val mainCats = cats.filter { !it.isFeatured }
    val nBooks = mainCats.sumOf { it.bookCount }
    val nVols = mainCats.sumOf { it.volumeCount }
    val nPages = mainCats.sumOf { it.pageCount }
    val nChars = mainCats.sumOf { it.charCount }
    val nWan = Math.round(nChars / 10000.0).toInt()

    var q by remember { mutableStateOf("") }
    val cont = remember { UserDB.lastProgress() }
    val famousPeek = remember { famous.take(3).joinToString(" · ") { it.shortName } }
    val previews = remember {
        cats.associate { c ->
            c.id to if (c.isFeatured) famousPeek else ContentDB.bookTitlesOf(c.id, 3).joinToString(" · ")
        }
    }

    LazyColumn(Modifier.fillMaxSize().background(p.paper)) {
        // ── hero ──
        item {
            Column(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 26.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("清 · 龙藏 · 全藏在线阅读", fontSize = 12.sp, color = p.gold, letterSpacing = 4.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "乾隆大藏经", fontFamily = FontFamily.Serif, fontSize = 38.sp,
                    fontWeight = FontWeight.Bold, color = p.ink, letterSpacing = 5.sp
                )
                Spacer(Modifier.height(10.dp))
                Text("雍正十一年至乾隆三年敕修 · 又称《清藏》或《龙藏》", fontSize = 13.sp, color = p.ink2)
                Spacer(Modifier.height(18.dp))

                // 搜索条（胶囊：🔍 + 输入 + 「开始检索」按钮）
                Box(
                    Modifier.fillMaxWidth().height(48.dp)
                        .background(p.card, RoundedCornerShape(50))
                        .border(1.dp, p.line, RoundedCornerShape(50))
                ) {
                    Row(
                        Modifier.fillMaxSize().padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = p.ink3, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (q.isEmpty()) {
                                Text("在全藏 ${fmtInt(nWan)} 万字中检索经文…", fontSize = 13.sp, color = p.ink3, maxLines = 1)
                            }
                            BasicTextField(
                                value = q,
                                onValueChange = { q = it },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 14.sp, color = p.ink),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "开始检索", fontSize = 13.sp, color = Color(CREAM),
                            modifier = Modifier
                                .background(p.accent, RoundedCornerShape(50))
                                .clickable { openSearch(q.trim().ifEmpty { null }) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                // 试搜热词
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("试搜：", fontSize = 12.5.sp, color = p.ink3, modifier = Modifier.padding(top = 4.dp))
                    HOT_TERMS.forEach { term ->
                        Text(
                            term, fontSize = 12.5.sp, color = p.ink2,
                            modifier = Modifier
                                .background(p.card, RoundedCornerShape(50))
                                .border(1.dp, p.line, RoundedCornerShape(50))
                                .clickable { openSearch(term) }
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        // ── 继续上次阅读 ──
        val c = cont
        if (c != null) {
            item {
                val title = remember(c.first) { ContentDB.book(c.first)?.title ?: "" }
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 4.dp).fillMaxWidth()
                        .background(p.card, RoundedCornerShape(14.dp))
                        .border(1.dp, p.line, RoundedCornerShape(14.dp))
                        .clickable { push(Screen.Reader(c.second)) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("❖", fontSize = 18.sp, color = p.accent)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("继续上次阅读", fontSize = 11.sp, color = p.ink3, letterSpacing = 2.sp)
                        Text(
                            title, fontFamily = FontFamily.Serif, fontSize = 16.sp, color = p.ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "接着读 →", fontSize = 12.5.sp, color = Color(CREAM),
                        modifier = Modifier.background(p.accent, RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // ── 四格统计 ──
        item {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 8.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCell(fmtInt(nBooks), "部经", p, Modifier.weight(1f))
                StatCell(fmtInt(nVols), "卷", p, Modifier.weight(1f))
                StatCell(fmtInt(nPages), "页", p, Modifier.weight(1f))
                StatCell(fmtInt(nWan), "万字", p, Modifier.weight(1f))
            }
        }

        // ── 全藏类目（标题 + 副标题 + 分隔线）──
        item {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 26.dp, bottom = 8.dp)) {
                Text(
                    "全藏类目", fontFamily = FontFamily.Serif, fontSize = 24.sp,
                    fontWeight = FontWeight.Bold, color = p.ink, letterSpacing = 3.sp
                )
                Spacer(Modifier.height(2.dp))
                Text("依原分类 17 部类 · 另设「常读经典」", fontSize = 12.5.sp, color = p.ink3)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
            }
        }

        // ── 类目卡（单列，常读经典在最上、朱红标注）──
        itemsIndexed(cats, key = { _, c -> c.id }) { i, cat ->
            CatCard(cat, i + 1, previews[cat.id] ?: "", p) { push(Screen.Category(cat.id)) }
        }

        // ── 页脚 ──
        item {
            Column(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 26.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                Spacer(Modifier.height(22.dp))
                Text("乾隆大藏经", fontFamily = FontFamily.Serif, fontSize = 15.sp, color = p.ink2, letterSpacing = 4.5.sp)
                Spacer(Modifier.height(6.dp))
                Text("全藏共分正藏和续藏两类  正藏共485函", fontSize = 12.5.sp, color = p.ink3)
                Spacer(Modifier.height(6.dp))
                Text("欢迎提出宝贵意见 ❖ 运维微信：WZJJKFQ", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.ink2)
            }
        }
    }
}

@Composable
private fun StatCell(num: String, label: String, p: Palette, modifier: Modifier = Modifier) {
    Column(
        modifier.background(p.card2, RoundedCornerShape(10.dp))
            .border(1.dp, p.line2, RoundedCornerShape(10.dp))
            .padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(num, fontFamily = FontFamily.Serif, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.ink)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = p.ink3, letterSpacing = 1.5.sp)
    }
}

@Composable
private fun CatCard(c: Category, idx: Int, peek: String, p: Palette, onClick: () -> Unit) {
    val famous = c.isFeatured
    val shape = RoundedCornerShape(16.dp)
    val bg = if (famous) Brush.linearGradient(listOf(p.card, p.famousSoft)) else Brush.linearGradient(listOf(p.card, p.card))
    val borderColor = if (famous) Color(0xFFDDB3A6) else p.line
    val wan = Math.round(c.charCount / 10000.0).toInt()

    Box(
        Modifier.padding(horizontal = 14.dp, vertical = 6.dp).fillMaxWidth()
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 14.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        c.name, fontFamily = FontFamily.Serif, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        color = if (famous) p.famous else p.ink, letterSpacing = 1.5.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(CAT_DESC[c.name] ?: "", fontSize = 12.5.sp, color = p.ink2)
                }
                Text(
                    idx.toString().padStart(2, '0'),
                    fontFamily = FontFamily.Serif, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                    color = if (famous) Color(0xFFE6C3B7) else p.line
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "${fmtInt(c.bookCount)} 部 · ${fmtInt(c.volumeCount)} 卷 · ${fmtInt(wan)} 万字",
                fontSize = 12.sp, color = p.ink3
            )
            if (peek.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Text(peek, fontSize = 11.5.sp, color = p.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}