package cn.cnfww.qld.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import cn.cnfww.qld.data.ContentDB
import cn.cnfww.qld.data.volLabel
import cn.cnfww.qld.tts.Speech

private const val CREAM_AI = 0xFFFFF7EA

/// 显示文案映射（与网站 app.js aiRender 一致）：一句话主旨→概览、痛点→主旨
fun prettyDigest(s: String): String =
    s.replace("【一句话主旨】", "【概览】").replace("【痛点】", "【主旨】")

/// 朗读用（同网页 aiTextForRead）：标签 -> 「xx，」、去掉 "- • · " 前缀与 **
fun cleanForRead(s: String): String {
    var t = prettyDigest(s)
    t = Regex("【([^】]{1,24})】").replace(t) { m -> m.groupValues[1] + "，" }
    t = Regex("^\\s*[-•·]\\s*", RegexOption.MULTILINE).replace(t, "")
    t = t.replace("**", "")
    return t.trim()
}

private data class AiSec(val title: String, val lines: List<String>)

private val HEAD_RE = Regex("^【(.{1,24}?)】\\s*(.*)$")
private val BULLET_RE = Regex("^\\s*[-•·]\\s+")

/// 把 AI 解读原文解析成「【标题】+ 段落/条目」（同网页 aiRender）
private fun parseAi(raw: String): List<AiSec> {
    val secs = ArrayList<AiSec>()
    var title: String? = null
    var lines = ArrayList<String>()
    fun flush() {
        if (title != null || lines.isNotEmpty()) {
            secs.add(AiSec(title ?: "", lines.toList()))
            lines = ArrayList()
            title = null
        }
    }
    for (ln0 in raw.split("\n")) {
        val ln = ln0.trimEnd()
        val m = HEAD_RE.find(ln)
        if (m != null) {
            flush()
            title = m.groupValues[1]
            val rest = m.groupValues[2]
            if (rest.isNotEmpty()) lines.add(rest)
            continue
        }
        lines.add(ln)
    }
    flush()
    return secs
}

/// 每节拆成块：(文本, 是否条目)。连续普通行拼成一段；`- ` 开头为条目；空行断段
private fun sectionBlocks(sec: AiSec): List<Pair<String, Boolean>> {
    val out = ArrayList<Pair<String, Boolean>>()
    val buf = StringBuilder()
    fun flush() {
        val s = buf.toString()
        buf.setLength(0)
        if (s.isNotBlank()) out.add(s to false)
    }
    for (l in sec.lines) {
        if (BULLET_RE.containsMatchIn(l)) {
            flush()
            out.add(BULLET_RE.replace(l, "") to true)
        } else if (l.isBlank()) {
            flush()
        } else {
            buf.append(l)
        }
    }
    flush()
    return out
}

/// **加粗** 解析（同网页 aiFmt）
private fun fmtBold(s: String): AnnotatedString {
    val b = buildAnnotatedString {
        var i = 0
        while (i < s.length) {
            val k = s.indexOf("**", i)
            if (k < 0) {
                append(s.substring(i))
                break
            }
            append(s.substring(i, k))
            val e = s.indexOf("**", k + 2)
            if (e < 0) {
                append(s.substring(k))
                break
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(s.substring(k + 2, e)) }
            i = e + 2
        }
    }
    return b
}

@Composable
fun DigestDialog(p: Palette, bookId: Int, volId: Int?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(if (volId == null) 1 else 0) }
    val volText = remember(volId) { if (volId != null) ContentDB.digest("vol:$volId") ?: "（本卷暂无解读）" else "" }
    val bookText = remember(bookId) { ContentDB.digest("book:$bookId") ?: "（全经暂无速览）" }
    val cur = if (tab == 0 && volId != null) volText else bookText

    val bt = remember(bookId) { ContentDB.book(bookId)?.title ?: "" }
    val vl = remember(volId) {
        if (volId == null) "" else ContentDB.volume(volId)?.let { volLabel(it.title, it.seq) } ?: ""
    }
    val ctxLine = if (tab == 0 && volId != null) {
        "《$bt》" + (if (vl.isNotEmpty()) " · $vl" else "")
    } else {
        "《$bt》· 全经"
    }

    val secs = remember(cur) { parseAi(prettyDigest(cur)) }

    fun close() {
        if (Speech.readingOne) Speech.stopAll()
        onClose()
    }

    fun copyText() {
        if (cur.isBlank()) {
            Toast.makeText(ctx, "暂无内容可复制", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("ai-digest", cur))
            Toast.makeText(ctx, "已复制解读内容", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(ctx, "复制失败", Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(onDismissRequest = { close() }) {
        Surface(shape = RoundedCornerShape(18.dp), color = p.card) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 640.dp)
                    .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 16.dp)
            ) {
                // ── 头部：✦ AI 解读 …… 🔊 朗读 ──
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("✦ AI 解读", fontFamily = FontFamily.Serif, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.ink)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (Speech.readingOne) "⏹ 停止朗读" else "🔊 朗读",
                        fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        color = if (Speech.readingOne) p.accent else p.ink,
                        modifier = Modifier
                            .background(p.card, RoundedCornerShape(50))
                            .border(1.dp, if (Speech.readingOne) p.accent else p.line, RoundedCornerShape(50))
                            .clickable {
                                if (Speech.readingOne) Speech.stopAll() else Speech.speakOnce(cleanForRead(cur))
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(ctxLine, fontSize = 12.5.sp, color = p.ink3)

                // ── 两个胶囊 tab：本卷解读 / 全经速览 ──
                if (volId != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TabPill("本卷解读", tab == 0, p, Modifier.weight(1f)) { tab = 0 }
                        TabPill("全经速览", tab == 1, p, Modifier.weight(1f)) { tab = 1 }
                    }
                }

                // ── 正文（按【节】渲染）──
                Spacer(Modifier.height(10.dp))
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    secs.forEach { sec ->
                        Column(Modifier.padding(bottom = 14.dp)) {
                            if (sec.title.isNotEmpty()) {
                                Text(
                                    sec.title, fontFamily = FontFamily.Serif, fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold, color = p.accent, letterSpacing = 1.sp,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                            sectionBlocks(sec).forEach { (txt, isBullet) ->
                                if (isBullet) {
                                    Row(Modifier.padding(bottom = 4.dp)) {
                                        Text("·", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.accent, modifier = Modifier.width(12.dp))
                                        Text(fmtBold(txt), fontSize = 15.sp, color = p.ink, lineHeight = 26.sp)
                                    }
                                } else {
                                    Text(
                                        fmtBold(txt), fontSize = 15.sp, color = p.ink, lineHeight = 26.sp,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // ── 小字提示 + 底部按钮：复制 / 关闭 ──
                Spacer(Modifier.height(2.dp))
                Text("AI 解读仅供参考，请以经文原意为准", fontSize = 11.5.sp, color = p.ink3)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                    WebBtn("复制", primary = false, p) { copyText() }
                    WebBtn("关闭", primary = true, p) { close() }
                }
            }
        }
    }
}

@Composable
private fun TabPill(text: String, on: Boolean, p: Palette, modifier: Modifier = Modifier, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier.height(36.dp)
            .background(if (on) p.accent else p.card2, RoundedCornerShape(50))
            .border(1.dp, if (on) p.accent else p.line, RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.5.sp, color = if (on) Color(CREAM_AI) else p.ink2, letterSpacing = 0.5.sp)
    }
}

@Composable
private fun WebBtn(text: String, primary: Boolean, p: Palette, onClick: () -> Unit) {
    Text(
        text, fontSize = 14.5.sp,
        color = if (primary) Color(CREAM_AI) else p.ink,
        modifier = Modifier
            .background(if (primary) p.accent else p.card, RoundedCornerShape(50))
            .border(1.dp, if (primary) p.accent else p.line, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 10.dp)
    )
}