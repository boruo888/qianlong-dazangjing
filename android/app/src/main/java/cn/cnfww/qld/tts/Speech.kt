package cn.cnfww.qld.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cn.cnfww.qld.AppPrefs
import java.util.Locale

/// 直接调用手机系统自带的「文字转语音（TTS）」引擎 —— App 不内置任何语音包。
/// Android 11+ 必须在 AndroidManifest 声明 <queries> TTS_SERVICE，否则 bindService 绑不到第三方 TTS 引擎。
///
/// 行为对齐网页移动端 tts-bar：
///   按句朗读（正在朗读/已暂停 + n / N 句 + 进度条）、⏸/▶ 暂停继续、语速 8 档循环、
///   声音选择、连读（读完本页自动翻下一页继续）、✕ 停止。
///
/// 流畅性关键：不是读完一句再 speak 下一句（IPC 往返会让每句之间顿一下），
/// 而是一次性把本页所有句子用 QUEUE_ADD 排进引擎队列，引擎自己无缝衔接播放（同网页 speechSynthesis 的排队）。
/// onStart(id) 只用来更新「第几句」，onDone(id) 只在最后一句时触发翻页/结束。
object Speech {
    /// 与网页 TTS_RATES 一致
    val RATES = listOf(0.8f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)

    private enum class Mode { NONE, READER, ONCE }

    private var tts: TextToSpeech? = null
    private var started = false
    private var appCtx: Context? = null
    private var mode = Mode.NONE

    /// 每次「重新排队」自增；旧排队的 onStart/onDone/onError 回调一律忽略
    private var epoch = 0

    var ready by mutableStateOf(false)
        private set
    var statusText by mutableStateOf("正在连接系统语音引擎…")
        private set
    var lastError by mutableStateOf("")
        private set

    // ── 朗读会话状态（对应网页底部 tts-bar）──
    var active by mutableStateOf(false)      // 朗读条显示中
        private set
    var playing by mutableStateOf(false)     // 正在朗读 / 已暂停
        private set
    var readingOne by mutableStateOf(false)  // AI 解读弹窗的「朗读」
        private set
    var idx by mutableStateOf(0)             // 当前句下标
        private set
    var total by mutableStateOf(0)           // 本页句数
        private set

    private var sents: List<String> = emptyList()
    private var loadNext: (() -> List<String>?)? = null

    private val autoNext: Boolean get() = AppPrefs.ttsAutoNext

    fun init(ctx: Context) {
        if (started) return
        started = true
        appCtx = ctx.applicationContext
        connect()
    }

    /// 失败提示 / 设置页里点「重新检测」
    fun reinit() {
        val ctx = appCtx ?: return
        stopAll()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
        lastError = ""
        statusText = "正在重新连接系统语音引擎…"
        connect()
    }

    private fun connect() {
        val ctx = appCtx ?: return
        tts = TextToSpeech(ctx) { status -> onInit(status) }
    }

    private fun parseId(id: String?): Pair<Int, Int>? {
        if (id == null) return null
        val parts = id.split('|')
        if (parts.size != 3 || parts[0] != "qld") return null
        val ep = parts[1].toIntOrNull() ?: return null
        val i = parts[2].toIntOrNull() ?: return null
        return ep to i
    }

    private fun onInit(status: Int) {
        val t = tts ?: return
        if (status != TextToSpeech.SUCCESS) {
            ready = false
            lastError = "系统文字转语音初始化失败（status=$status）"
            statusText = "未连上系统语音引擎 —— 手机可能没启用「文字转语音」，或没装语音引擎"
            return
        }
        val engine = try {
            t.defaultEngine ?: ""
        } catch (_: Exception) {
            ""
        }
        val lang = try {
            t.setLanguage(Locale.SIMPLIFIED_CHINESE)
        } catch (_: Exception) {
            TextToSpeech.LANG_NOT_SUPPORTED
        }
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val p = parseId(utteranceId) ?: return
                if (p.first != epoch) return
                idx = p.second
            }

            override fun onDone(utteranceId: String?) {
                val p = parseId(utteranceId) ?: return
                if (p.first != epoch) return
                if (mode == Mode.NONE || !playing) return
                if (p.second >= sents.size - 1) onPageFinished()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onSpeakError()
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                onSpeakError()
            }
        })
        val langOk = lang != TextToSpeech.LANG_MISSING_DATA && lang != TextToSpeech.LANG_NOT_SUPPORTED
        val n = try {
            zhVoices().size
        } catch (_: Exception) {
            0
        }
        ready = true
        statusText = "引擎：${engine.ifEmpty { "系统默认" }} · 中文：" + (if (langOk) "支持" else "缺数据/不支持") + " · 中文音色 $n 个"
        if (!langOk) {
            lastError = "当前语音引擎不支持中文（或缺少中文语音数据），请在系统设置里换一个支持中文的引擎"
        }
    }

    private fun onSpeakError() {
        stopAll()
        lastError = "语音引擎报错，朗读中断"
    }

    /// 中文音色（系统里装的中文 TTS 音色）
    fun zhVoices(): List<Voice> {
        val t = tts ?: return emptyList()
        val vs = try {
            t.voices
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        return vs.filter { it.locale != null && it.locale.language == "zh" }
            .sortedBy { it.locale.toLanguageTag() + it.name }
    }

    // ══════════════ 阅读页朗读会话 ══════════════

    fun startReader(list: List<String>, loader: (() -> List<String>?)?) {
        if (!ready || list.isEmpty()) return
        epoch++
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        sents = list
        idx = 0
        total = list.size
        loadNext = loader
        mode = Mode.READER
        active = true
        playing = true
        readingOne = false
        lastError = ""
        enqueueFrom(0)
    }

    /// ⏸ / ▶ ：暂停（记住当前句）或从当前句继续
    fun togglePlay() {
        if (mode != Mode.READER) return
        if (playing) {
            playing = false
            epoch++
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
        } else {
            playing = true
            enqueueFrom(idx.coerceIn(0, maxOf(0, sents.size - 1)))
        }
    }

    /// ✕ 关闭朗读条
    fun stopReader() {
        stopAll()
    }

    /// 语速按网页 8 档循环：0.8 / 1 / 1.25 / 1.5 / 1.75 / 2 / 2.5 / 3
    fun cycleRate() {
        val cur = AppPrefs.speechRate
        var i = RATES.indexOfLast { it <= cur + 0.001f }
        if (i < 0) i = RATES.size - 1
        AppPrefs.saveSpeechRate(RATES[(i + 1) % RATES.size])
        if (mode == Mode.READER && playing) restartFrom(idx)
    }

    fun toggleAutoNext() {
        AppPrefs.saveAutoNext(!AppPrefs.ttsAutoNext)
    }

    fun selectVoice(name: String) {
        AppPrefs.saveVoiceName(name)
        if (mode == Mode.READER && playing) restartFrom(idx)
    }

    // ══════════════ AI 解读弹窗的单段朗读 ══════════════

    fun speakOnce(text: String) {
        if (!ready) return
        if (readingOne) {
            stopAll()
            return
        }
        epoch++
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        sents = listOf(text)
        idx = 0
        total = 1
        loadNext = null
        mode = Mode.ONCE
        readingOne = true
        playing = true
        active = false
        lastError = ""
        enqueueFrom(0)
    }

    fun stopAll() {
        epoch++
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        mode = Mode.NONE
        active = false
        playing = false
        readingOne = false
        sents = emptyList()
        idx = 0
        total = 0
        loadNext = null
    }

    // ══════════════ 内部驱动 ══════════════

    /// 语速/音色切换：作废旧队列，从当前句重新排队
    private fun restartFrom(i: Int) {
        epoch++
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        if (playing) enqueueFrom(i.coerceIn(0, maxOf(0, sents.size - 1)))
    }

    /// 把 sents[start..] 一次性排进引擎队列（第一条 FLUSH，其余 ADD）→ 引擎连续播放，句间无停顿
    private fun enqueueFrom(start: Int) {
        if (mode == Mode.NONE || !playing) return
        val engine = tts ?: return
        val ep = ++epoch
        try {
            val vn = AppPrefs.voiceName
            if (vn.isNotEmpty()) {
                val v = engine.voices?.firstOrNull { it.name == vn }
                if (v != null) engine.voice = v
            }
            engine.setSpeechRate(AppPrefs.speechRate)
        } catch (_: Exception) {
        }
        var queued = 0
        var i = start
        while (i < sents.size) {
            val t = sents[i]
            if (t.isNotEmpty()) {
                val qm = if (queued == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val r = try {
                    engine.speak(t, qm, null, "qld|$ep|$i")
                } catch (_: Exception) {
                    -1
                }
                if (r != TextToSpeech.SUCCESS) {
                    lastError = "语音引擎拒绝朗读（返回 $r）"
                    stopAll()
                    return
                }
                queued++
            }
            i++
        }
        if (queued == 0) onPageFinished()
    }

    /// 本页最后一句读完：连读 → 翻下一页继续排队；否则结束
    private fun onPageFinished() {
        if (mode == Mode.READER && autoNext) {
            val nxt = loadNext?.invoke()
            if (nxt != null && nxt.isNotEmpty()) {
                sents = nxt
                idx = 0
                total = nxt.size
                enqueueFrom(0)
                return
            }
        }
        stopAll()
    }

    fun fmtRate(r: Float): String {
        val v = Math.round(r * 100f) / 100f
        return if (v == v.toInt().toFloat()) "${v.toInt()}×" else "$v×"
    }

    // ══════════════ 断句（移植网页 ttsSplit）══════════════

    private const val ENDERS = "。！？!?…；"
    private const val TRAIL = "。！？!?…”’」』）)》\"；"
    private const val COMMAS = "，、：,;:"

    /// 按段落 -> 句末标点断句 -> 过长（>80）再按逗号切块，与网页一致
    fun splitSentences(text: String): List<String> {
        val chunks = ArrayList<String>()
        for (line in text.split("\n")) {
            val t = line.trim()
            if (t.isEmpty()) continue
            val sents = ArrayList<String>()
            val sb = StringBuilder()
            var i = 0
            val n = t.length
            while (i < n) {
                val ch = t[i]
                sb.append(ch)
                if (ENDERS.indexOf(ch) >= 0) {
                    while (i + 1 < n && TRAIL.indexOf(t[i + 1]) >= 0) {
                        i += 1
                        sb.append(t[i])
                    }
                    val s = sb.toString().trim()
                    if (s.isNotEmpty()) sents.add(s)
                    sb.setLength(0)
                }
                i += 1
            }
            val rest = sb.toString().trim()
            if (rest.isNotEmpty()) sents.add(rest)

            for (seg in sents) {
                var s = seg
                while (s.length > 80) {
                    var cut = -1
                    val lim = minOf(s.length, 70)
                    for (k in 19 until lim) {
                        if (COMMAS.indexOf(s[k]) >= 0) cut = k
                    }
                    if (cut < 0) cut = 59
                    chunks.add(s.substring(0, cut + 1))
                    s = s.substring(cut + 1)
                }
                if (s.trim().isNotEmpty()) chunks.add(s)
            }
        }
        return chunks
    }
}