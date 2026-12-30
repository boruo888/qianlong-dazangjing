package cn.cnfww.qld.ui

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import cn.cnfww.qld.AppPrefs
import cn.cnfww.qld.Screen
import cn.cnfww.qld.data.Book
import cn.cnfww.qld.data.ContentDB
import cn.cnfww.qld.data.Note
import cn.cnfww.qld.data.PageMeta
import cn.cnfww.qld.data.UserDB
import cn.cnfww.qld.data.Volume
import cn.cnfww.qld.data.volLabel
import cn.cnfww.qld.tts.Speech

private const val CREAM = 0xFFFFF7EA

private data class BmTab(val pageId: Int, val label: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderScreen(
    p: Palette,
    pageId0: Int,
    push: (Screen) -> Unit,
    goRoot: (Screen) -> Unit
) {
    val lastPage = remember { ContentDB.maxPageId() }
    var pageId by remember { mutableStateOf(pageId0) }
    var meta by remember { mutableStateOf<PageMeta?>(null) }
    var content by remember { mutableStateOf("") }
    var book by remember { mutableStateOf<Book?>(null) }
    var vol by remember { mutableStateOf<Volume?>(null) }
    var catName by remember { mutableStateOf("") }
    var bookmarks by remember { mutableStateOf<List<BmTab>>(emptyList()) }
    var marked by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<Note?>(null) }
    var showNote by remember { mutableStateOf(false) }
    var showDigest by remember { mutableStateOf(false) }
    var showVoices by remember { mutableStateOf(false) }
    var showTtsHelp by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    var dragAcc by remember { mutableStateOf(0f) }
    var prefetched by remember { mutableStateOf<Pair<Int, List<String>>?>(null) }
    val ctx = LocalContext.current

    LaunchedEffect(pageId, tick) {
        val m = ContentDB.pageMeta(pageId) ?: return@LaunchedEffect
        meta = m
        content = ContentDB.pageContent(pageId) ?: ""
        val bk = ContentDB.book(m.bookId)
        book = bk
        vol = ContentDB.volume(m.volumeId)
        catName = bk?.let { b -> ContentDB.categories().firstOrNull { it.id == b.categoryId }?.name ?: "" } ?: ""
        bookmarks = UserDB.bookmarksOfBook(m.bookId, 4).mapNotNull { bm ->
            val pm = ContentDB.pageMeta(bm.pageId) ?: return@mapNotNull null
            val vt = ContentDB.volume(pm.volumeId)?.title ?: ""
            BmTab(bm.pageId, "${volLabel(vt, pm.vseq)} 第 ${pm.pseq} 页")
        }
        marked = UserDB.isBookmarked(pageId)
        note = UserDB.noteForPage(pageId)
        UserDB.setProgress(m.bookId, pageId)
    }

    // 朗读出错（引擎拒绝/报错/不支持中文）→ 弹提示
    LaunchedEffect(Speech.lastError) {
        if (Speech.lastError.isNotEmpty() && !Speech.playing && !Speech.readingOne) showTtsHelp = true
    }

    // 朗读接近页末（最后 3 句）时提前备好下一页句子 —— 对齐网页 ttsPrefetchNext，翻页续读更无缝
    LaunchedEffect(Speech.active, Speech.idx) {
        val m = meta
        if (m == null || !Speech.active || Speech.total <= 0) return@LaunchedEffect
        if (Speech.idx < Speech.total - 3) return@LaunchedEffect
        val nxt = pageId + 1
        if (prefetched?.first == nxt) return@LaunchedEffect
        val m2 = ContentDB.pageMeta(nxt)
        if (m2 != null && m2.bookId == m.bookId) {
            prefetched = nxt to Speech.splitSentences(ContentDB.pageContent(nxt) ?: "")
        }
    }

    // 阅读时保持屏幕常亮
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            Speech.stopAll()
        }
    }

    fun goto(id: Int) {
        val n = id.coerceIn(1, lastPage)
        if (n != pageId) pageId = n
    }

    fun toggleSpeech() {
        if (Speech.active) {
            Speech.togglePlay()
            return
        }
        if (!Speech.ready) {
            showTtsHelp = true
            return
        }
        val m = meta ?: return
        val list = Speech.splitSentences(content)
        if (list.isEmpty()) return
        val bid = m.bookId
        var curPage = pageId
        Speech.startReader(list) {
            val nxt = curPage + 1
            val m2 = ContentDB.pageMeta(nxt)
            if (m2 != null && m2.bookId == bid) {
                val pre = prefetched
                val next = if (pre != null && pre.first == nxt) pre.second
                else Speech.splitSentences(ContentDB.pageContent(nxt) ?: "")
                curPage = nxt
                prefetched = null
                Handler(Looper.getMainLooper()).post {
                    if (pageId != nxt) pageId = nxt
                }
                next
            } else {
                null
            }
        }
    }

    val pseq = meta?.pseq ?: 0
    val vseq = meta?.vseq ?: 1
    val vlabel = volLabel(vol?.title ?: "", vseq)
    val volPages = vol?.pageCount ?: 0
    val bookPages = book?.pageCount ?: 0
    val gseq = meta?.gseq ?: 0
    val bookId = meta?.bookId ?: 0
    val catId = book?.categoryId ?: 0

    Box(Modifier.fillMaxSize().background(p.paper)) {
        Column(Modifier.fillMaxSize()) {
            // ═══ reader-top：‹ 书名 + 5 个工具（🔖✎🔊✦☰）+ 卷标·第 X / Y 页 ═══
            Column(Modifier.fillMaxWidth().background(p.card)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.weight(1f).clickable { if (bookId > 0) push(Screen.Book(bookId)) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("‹", fontSize = 22.sp, color = p.ink2)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            book?.title ?: "", fontFamily = FontFamily.Serif, fontSize = 16.sp,
                            color = p.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    ToolIcon("🔖", marked, p) {
                        if (bookId > 0) {
                            if (marked) UserDB.removeBookmark(pageId) else UserDB.addBookmark(pageId, bookId)
                            tick++
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    ToolIcon("✎", note != null, p) { showNote = true }
                    Spacer(Modifier.width(6.dp))
                    ToolIcon("🔊", Speech.active, p) { toggleSpeech() }
                    Spacer(Modifier.width(6.dp))
                    ToolIcon("✦", false, p) { showDigest = true }
                    Spacer(Modifier.width(6.dp))
                    ToolIcon("☰", false, p) { if (bookId > 0) push(Screen.Book(bookId)) }
                }
                Text(
                    "$vlabel · 第 $pseq / $volPages 页",
                    fontSize = 12.sp, color = p.ink3,
                    modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
                )
            }

            // ═══ 可滚动正文区（点击左右两侧 / 左右滑动翻页）═══
            Box(
                Modifier.weight(1f).fillMaxWidth()
                    .pointerInput(pageId) {
                        detectTapGestures { off ->
                            val w = size.width
                            when {
                                off.x < w * 0.34f -> goto(pageId - 1)
                                off.x > w * 0.66f -> goto(pageId + 1)
                            }
                        }
                    }
                    .pointerInput(pageId) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAcc = 0f },
                            onDragEnd = {
                                if (dragAcc < -80f) goto(pageId + 1) else if (dragAcc > 80f) goto(pageId - 1)
                            }
                        ) { _, amount -> dragAcc += amount }
                    }
            ) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp)
                ) {
                    // 面包屑
                    FlowRow(
                        Modifier.fillMaxWidth().padding(start = 2.dp, top = 4.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CrumbText("首页", p) { goRoot(Screen.Home) }
                        CrumbSep(p)
                        CrumbText(catName, p) { if (catId > 0) push(Screen.Category(catId)) }
                        CrumbSep(p)
                        CrumbText(book?.title ?: "", p) { if (bookId > 0) push(Screen.Book(bookId)) }
                        CrumbSep(p)
                        Text("$vlabel · 第 $pseq 页", fontSize = 12.5.sp, color = p.ink2)
                    }

                    // 页首书签条（第 1 条为「跳回」）
                    if (bookmarks.isNotEmpty()) {
                        FlowRow(
                            Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            bookmarks.forEachIndexed { i, bm ->
                                val main = i == 0
                                Text(
                                    "⚑ 书签 · ${bm.label}" + if (main) "  跳回 →" else "",
                                    fontSize = 12.5.sp,
                                    color = if (main) Color(CREAM) else p.ink2,
                                    modifier = Modifier
                                        .background(if (main) p.accent else p.card, RoundedCornerShape(12.dp))
                                        .border(1.dp, if (main) p.accent else p.line, RoundedCornerShape(12.dp))
                                        .clickable { goto(bm.pageId) }
                                        .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
                                )
                            }
                            Text(
                                "全部书签 →", fontSize = 12.sp, color = p.ink3,
                                modifier = Modifier.clickable { push(Screen.Bookmarks) }.padding(4.dp)
                            )
                        }
                    }

                    // ═══ 卷轴卡片 article.sheet ═══
                    Box(
                        Modifier.fillMaxWidth().padding(bottom = 4.dp)
                            .background(p.card, RoundedCornerShape(16.dp))
                            .border(1.dp, p.line, RoundedCornerShape(16.dp))
                    ) {
                        // 内框（::before inset）
                        Box(
                            Modifier.matchParentSize().padding(7.dp)
                                .border(1.dp, p.line2, RoundedCornerShape(10.dp))
                        )
                        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 18.dp)) {
                            if (pseq == 1) {
                                // 卷首：书名（小字）+ 卷题（大字）+ 卐
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        book?.title ?: "", fontSize = 12.5.sp, color = p.ink3,
                                        letterSpacing = 3.sp
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        vol?.title ?: "", fontFamily = FontFamily.Serif, fontSize = 24.sp,
                                        fontWeight = FontWeight.SemiBold, color = p.ink,
                                        letterSpacing = 2.sp, textAlign = TextAlign.Center, lineHeight = 36.sp
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text("卐", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.gold, letterSpacing = 4.sp)
                                }
                                Spacer(Modifier.height(26.dp))
                            } else {
                                Text(
                                    "${book?.title ?: ""} · $vlabel",
                                    fontSize = 12.sp, color = p.ink3, letterSpacing = 1.sp,
                                    modifier = Modifier.padding(bottom = 16.dp)
                                )
                            }

                            // 正文：宋体衬线、常规字重、两端对齐、首行缩进 2em、行距 2.15
                            val fs = 17f * AppPrefs.fontScale
                            val paras = remember(content) {
                                content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                            }
                            paras.forEach { para ->
                                Text(
                                    para,
                                    style = TextStyle(textIndent = TextIndent(firstLine = (fs * 2f).sp)),
                                    fontSize = fs.sp,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Normal,
                                    color = p.readInk,
                                    lineHeight = (fs * 2.15f).sp,
                                    textAlign = TextAlign.Justify,
                                    modifier = Modifier.padding(bottom = (fs * 0.72f).dp)
                                )
                            }

                            // sheet-foot：本卷第 X / Y 页  [A- A A+]  ……  全书第 X / Y 页
                            Spacer(Modifier.height(14.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(p.line2))
                            Row(
                                Modifier.fillMaxWidth().padding(top = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("本卷第 $pseq / $volPages 页", fontSize = 11.5.sp, color = p.ink3, maxLines = 1)
                                Spacer(Modifier.width(8.dp))
                                FontBtn("A-", p) { AppPrefs.saveFontScale(AppPrefs.fontScale - 0.1f) }
                                Spacer(Modifier.width(5.dp))
                                FontBtn("A", p) { AppPrefs.saveFontScale(1.0f) }
                                Spacer(Modifier.width(5.dp))
                                FontBtn("A+", p) { AppPrefs.saveFontScale(AppPrefs.fontScale + 0.1f) }
                                Spacer(Modifier.weight(1f))
                                Text("全书第 $gseq / $bookPages 页", fontSize = 11.5.sp, color = p.ink3, maxLines = 1)
                            }
                        }
                    }

                    // ═══ 我的笔记卡（本页有笔记时显示）═══
                    val nt = note
                    if (nt != null) {
                        Box(
                            Modifier.padding(top = 12.dp).fillMaxWidth()
                                .background(p.card2, RoundedCornerShape(12.dp))
                                .border(1.dp, p.line, RoundedCornerShape(12.dp))
                                .drawBehind {
                                    drawRect(color = p.gold, topLeft = Offset.Zero, size = Size(4.dp.toPx(), size.height))
                                }
                        ) {
                            Column(Modifier.padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("✎ 我的笔记", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.gold, letterSpacing = 1.sp)
                                    Spacer(Modifier.weight(1f))
                                    Text(nt.createdAt, fontSize = 11.sp, color = p.ink3)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(nt.text, fontSize = 15.sp, color = p.ink, lineHeight = 24.sp)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Text(
                                        "编辑", fontSize = 13.sp, color = p.accent,
                                        modifier = Modifier.clickable { showNote = true }.padding(6.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "删除", fontSize = 13.sp, color = Color(0xFFB3402C),
                                        modifier = Modifier.clickable {
                                            UserDB.deleteNote(nt.id)
                                            tick++
                                        }.padding(6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // ═══ 翻页器 pager ═══
                    Row(
                        Modifier.fillMaxWidth().padding(top = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val hasPrev = pageId > 1
                        val hasNext = pageId < lastPage
                        val prevVol = pseq == 1
                        val nextVol = volPages > 0 && pseq == volPages
                        PagerBtn(if (prevVol) "‹ 上一卷" else "‹ 上一页", hasPrev, p) { goto(pageId - 1) }
                        Column(
                            Modifier.weight(1f).padding(horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("第 $pseq / $volPages 页", fontSize = 12.5.sp, color = p.ink2)
                            Spacer(Modifier.height(5.dp))
                            Box(
                                Modifier.width(110.dp).height(4.dp)
                                    .background(p.line2, RoundedCornerShape(4.dp))
                            ) {
                                val frac = if (bookPages > 0) (gseq.toFloat() / bookPages).coerceIn(0f, 1f) else 0f
                                Box(
                                    Modifier.fillMaxWidth(frac).fillMaxHeight()
                                        .background(Brush.horizontalGradient(listOf(p.gold, p.accent)), RoundedCornerShape(4.dp))
                                )
                            }
                        }
                        PagerBtn(if (nextVol) "下一卷 ›" else "下一页 ›", hasNext, p) { goto(pageId + 1) }
                    }

                    // ═══ 提示 ═══
                    Text(
                        "点击屏幕两侧翻页 · 键盘← → 翻页 · 左右滑动翻页",
                        fontSize = 12.sp, color = p.ink3,
                        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 12.dp),
                        textAlign = TextAlign.Center
                    )
                    // 给底部朗读条留位置
                    Spacer(Modifier.height(if (Speech.active) 76.dp else 12.dp))
                }
            }
        }

        // ═══ 底部悬浮朗读条 tts-bar（对齐网页）═══
        if (Speech.active) {
            Row(
                Modifier.align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .background(p.card, RoundedCornerShape(22.dp))
                    .border(1.dp, p.line, RoundedCornerShape(22.dp))
                    .padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(36.dp).background(p.accent, CircleShape)
                        .clickable { Speech.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (Speech.playing) "⏸" else "▶", fontSize = 13.sp, color = Color(CREAM))
                }
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            if (Speech.playing) "正在朗读" else "已暂停",
                            fontFamily = FontFamily.Serif, fontSize = 12.sp, color = p.ink2, letterSpacing = 1.sp
                        )
                        Spacer(Modifier.weight(1f))
                        val cur = if (Speech.total > 0) minOf(Speech.idx + 1, Speech.total) else 0
                        Text("$cur / ${Speech.total} 句", fontSize = 11.sp, color = p.ink3)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.fillMaxWidth().height(3.dp)
                            .background(p.line2, RoundedCornerShape(3.dp))
                    ) {
                        val fr = if (Speech.total > 0) (Speech.idx.toFloat() / Speech.total).coerceIn(0f, 1f) else 0f
                        Box(
                            Modifier.fillMaxWidth(fr).fillMaxHeight()
                                .background(Brush.horizontalGradient(listOf(p.gold, p.accent)), RoundedCornerShape(3.dp))
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                TtsChip(Speech.fmtRate(AppPrefs.speechRate), false, p) { Speech.cycleRate() }
                Spacer(Modifier.width(5.dp))
                TtsChip("声音", false, p) { showVoices = !showVoices }
                Spacer(Modifier.width(5.dp))
                TtsChip("连读", AppPrefs.ttsAutoNext, p) { Speech.toggleAutoNext() }
                Spacer(Modifier.width(2.dp))
                Box(
                    Modifier.size(26.dp).clickable { Speech.stopReader() },
                    contentAlignment = Alignment.Center
                ) { Text("✕", fontSize = 14.sp, color = p.ink3) }
            }
        }
    }

    // ═══ 声音选择弹层（tts-voices）═══
    if (showVoices) {
        val voices = remember(Speech.ready) { Speech.zhVoices() }
        Dialog(onDismissRequest = { showVoices = false }) {
            Surface(shape = RoundedCornerShape(18.dp), color = p.card) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text("选择声音", fontFamily = FontFamily.Serif, fontSize = 14.sp, color = p.ink2, letterSpacing = 2.sp)
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                        VoiceItem("系统默认", "", AppPrefs.voiceName == "", p) {
                            Speech.selectVoice("")
                            showVoices = false
                        }
                        voices.forEach { v ->
                            val tag = v.locale?.toLanguageTag() ?: ""
                            VoiceItem(v.name, tag, AppPrefs.voiceName == v.name, p) {
                                Speech.selectVoice(v.name)
                                showVoices = false
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (voices.isEmpty()) "未检测到中文语音，将使用系统默认声音。可在系统「文字转语音」设置里添加中文语音。"
                        else if (voices.size > 1) "共检测到 ${voices.size} 个中文声音（来自手机系统 TTS 引擎），点选即切换。"
                        else "本机目前只提供这 1 个中文声音。可在系统「文字转语音」设置里添加更多。",
                        fontSize = 11.5.sp, color = p.ink3, lineHeight = 18.sp
                    )
                }
            }
        }
    }

    // ═══ 笔记对话框 ═══
    if (showNote) {
        var noteText by remember(note?.id, showNote) { mutableStateOf(note?.text ?: "") }
        AlertDialog(
            onDismissRequest = { showNote = false },
            title = { Text("✎ 阅读笔记", fontFamily = FontFamily.Serif) },
            text = {
                Column {
                    Text("《${book?.title ?: ""}》· $vlabel · 第 $pseq 页", fontSize = 12.5.sp, color = p.ink3)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        placeholder = { Text("写下这一页的感悟…") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (noteText.isNotBlank()) {
                        UserDB.addNote(pageId, noteText.trim())
                        tick++
                        showNote = false
                    }
                }) { Text("保存笔记") }
            },
            dismissButton = { TextButton(onClick = { showNote = false }) { Text("取消") } }
        )
    }

    if (showDigest) {
        val m = meta
        if (m != null) DigestDialog(p, m.bookId, m.volumeId) { showDigest = false }
    }

    if (showTtsHelp) {
        val msg = buildString {
            append(Speech.statusText)
            if (Speech.lastError.isNotEmpty()) {
                append("\n\n")
                append(Speech.lastError)
            }
            append("\n\n本 App 直接调用手机系统自带的「文字转语音」（不内置语音包）。请到 系统设置 → 无障碍/更多设置 → 文字转语音 中启用或选择支持中文的引擎（如手机自带语音引擎、Google 文字转语音、讯飞语音引擎等），再点「重新检测」。")
        }
        AlertDialog(
            onDismissRequest = { showTtsHelp = false },
            title = { Text("系统朗读不可用") },
            text = { Text(msg, fontSize = 14.sp, lineHeight = 21.sp) },
            confirmButton = {
                TextButton(onClick = {
                    showTtsHelp = false
                    openTtsSettings(ctx)
                }) { Text("去系统语音设置") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showTtsHelp = false
                    Speech.reinit()
                }) { Text("重新检测") }
            }
        )
    }
}

// ══════════════ 小组件 ══════════════

@Composable
private fun CrumbText(text: String, p: Palette, onClick: () -> Unit) {
    Text(
        text, fontSize = 12.5.sp, color = p.ink3,
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun CrumbSep(p: Palette) {
    Text("›", fontSize = 12.5.sp, color = p.ink3)
}

@Composable
private fun ToolIcon(icon: String, on: Boolean, p: Palette, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp)
            .background(if (on) p.accent else p.card, RoundedCornerShape(50))
            .border(1.dp, if (on) p.accent else p.line, RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(icon, fontSize = 14.sp, color = if (on) Color(CREAM) else p.ink2) }
}

@Composable
private fun FontBtn(t: String, p: Palette, onClick: () -> Unit) {
    Box(
        Modifier.height(24.dp)
            .background(p.card, RoundedCornerShape(50))
            .border(1.dp, p.line, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) { Text(t, fontSize = 11.5.sp, color = p.ink2) }
}

@Composable
private fun PagerBtn(label: String, enabled: Boolean, p: Palette, onClick: () -> Unit) {
    val c = if (enabled) p.ink else p.ink.copy(alpha = 0.38f)
    Box(
        Modifier
            .background(p.card, RoundedCornerShape(12.dp))
            .border(1.dp, p.line, RoundedCornerShape(12.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontFamily = FontFamily.Serif, fontSize = 14.5.sp, color = c, maxLines = 1)
    }
}

@Composable
private fun TtsChip(text: String, on: Boolean, p: Palette, onClick: () -> Unit) {
    Box(
        Modifier.height(30.dp)
            .background(if (on) p.accentSoft else p.card2, RoundedCornerShape(50))
            .border(1.dp, if (on) p.accent else p.line, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = 11.5.sp, color = if (on) p.accent else p.ink2, maxLines = 1) }
}

@Composable
private fun VoiceItem(name: String, tag: String, on: Boolean, p: Palette, onClick: () -> Unit) {
    Row(
        Modifier.padding(bottom = 6.dp).fillMaxWidth()
            .background(if (on) p.accentSoft else p.card2, RoundedCornerShape(10.dp))
            .border(1.dp, if (on) p.accent else p.line2, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            name + if (tag.isNotEmpty()) "（$tag）" else "",
            fontSize = 13.sp, color = if (on) p.accent else p.ink,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (on) Text("✓", fontSize = 13.sp, color = p.accent)
    }
}

/// 打开系统「文字转语音」设置页（失败则退到系统设置首页）
fun openTtsSettings(ctx: android.content.Context) {
    try {
        ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }
}