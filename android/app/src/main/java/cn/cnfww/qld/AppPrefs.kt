package cn.cnfww.qld

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/// 设置项（主题 / 字号 / 朗读音色 / 语速 / 连读），持久化到 SharedPreferences("qld")
object AppPrefs {
    private lateinit var sp: SharedPreferences

    var theme by mutableStateOf("system")     // system | light | dark
    var fontScale by mutableStateOf(1.0f)      // 0.5 .. 3.0
    var speechRate by mutableStateOf(1.0f)     // 0.5 .. 3.0
    var voiceName by mutableStateOf("")        // TTS voice.name，"" = 默认
    var ttsAutoNext by mutableStateOf(true)    // 连读：读完本页自动翻下一页继续

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("qld", Context.MODE_PRIVATE)
        theme = sp.getString("theme", "system") ?: "system"
        fontScale = sp.getFloat("fontScale", 1f)
        speechRate = sp.getFloat("speechRate", 1f)
        voiceName = sp.getString("voiceName", "") ?: ""
        ttsAutoNext = sp.getBoolean("ttsAutoNext", true)
    }

    fun saveTheme(v: String) {
        theme = v
        sp.edit().putString("theme", v).apply()
    }

    fun saveFontScale(v: Float) {
        fontScale = v.coerceIn(0.5f, 3.0f)
        sp.edit().putFloat("fontScale", fontScale).apply()
    }

    fun saveSpeechRate(v: Float) {
        speechRate = v.coerceIn(0.5f, 3.0f)
        sp.edit().putFloat("speechRate", speechRate).apply()
    }

    fun saveVoiceName(v: String) {
        voiceName = v
        sp.edit().putString("voiceName", v).apply()
    }

    fun saveAutoNext(v: Boolean) {
        ttsAutoNext = v
        sp.edit().putBoolean("ttsAutoNext", v).apply()
    }
}