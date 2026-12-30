package cn.cnfww.qld.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.cnfww.qld.AppPrefs
import cn.cnfww.qld.tts.Speech

@Composable
fun SettingsScreen(p: Palette) {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().background(p.paper).verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Text("设置", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink)
        Spacer(Modifier.height(14.dp))

        SectionTitle("外观", p)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("system" to "跟随系统", "light" to "日间", "dark" to "夜间").forEach { (v, label) ->
                val sel = AppPrefs.theme == v
                Text(
                    label, fontSize = 13.sp,
                    color = if (sel) Color.White else p.ink2,
                    modifier = Modifier
                        .background(if (sel) p.accent else p.card, RoundedCornerShape(10.dp))
                        .border(1.dp, if (sel) p.accent else p.line, RoundedCornerShape(10.dp))
                        .clickable { AppPrefs.saveTheme(v) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle("正文字号（${"%.1f".format(AppPrefs.fontScale)}×）", p)
        Slider(
            value = AppPrefs.fontScale,
            onValueChange = { AppPrefs.saveFontScale(it) },
            valueRange = 0.5f..3.0f,
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent)
        )
        Text(
            "天地玄黄，宇宙洪荒。日月盈昃，辰宿列张。",
            fontFamily = FontFamily.Serif,
            fontSize = (16f * AppPrefs.fontScale).sp,
            color = p.readInk,
            lineHeight = (16f * AppPrefs.fontScale * 1.6f).sp
        )

        Spacer(Modifier.height(16.dp))
        SectionTitle("朗读语速（${"%.1f".format(AppPrefs.speechRate)}×）", p)
        Slider(
            value = AppPrefs.speechRate,
            onValueChange = { AppPrefs.saveSpeechRate(it) },
            valueRange = 0.5f..3.0f,
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent)
        )

        Spacer(Modifier.height(16.dp))
        SectionTitle("语音引擎（调用手机系统自带 TTS，不内置语音包）", p)
        Text(Speech.statusText, fontSize = 12.sp, color = p.ink2, lineHeight = 18.sp)
        if (Speech.lastError.isNotEmpty()) {
            Spacer(Modifier.height(3.dp))
            Text(Speech.lastError, fontSize = 12.sp, color = p.famous, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "重新检测", fontSize = 13.sp, color = Color.White,
                modifier = Modifier
                    .background(p.accent, RoundedCornerShape(10.dp))
                    .clickable { Speech.reinit() }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
            Text(
                "去系统语音设置", fontSize = 13.sp, color = p.accent,
                modifier = Modifier
                    .background(p.accentSoft, RoundedCornerShape(10.dp))
                    .clickable { openTtsSettings(ctx) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle("朗读音色", p)
        val voices = remember(Speech.ready) { Speech.zhVoices() }
        VoiceRow("默认音色", AppPrefs.voiceName == "", p) { AppPrefs.saveVoiceName("") }
        voices.forEach { v ->
            VoiceRow(v.name, AppPrefs.voiceName == v.name, p) { AppPrefs.saveVoiceName(v.name) }
        }
        if (voices.isEmpty()) {
            Text(
                "未检测到中文 TTS 音色（请在系统设置 → 文字转语音 中安装中文语音包）",
                fontSize = 12.sp, color = p.ink3
            )
        }

        Spacer(Modifier.height(16.dp))
        SectionTitle("关于", p)
        Text(
            "乾隆大藏经 · 离线版 v1.0\n1,594 部 · 6,920 卷 · 85,527 页 · 约 5,705 万字 · 8,514 条 AI 解读\n全部内容内置于 App，不联网、无账号。",
            fontSize = 12.sp, color = p.ink3, lineHeight = 20.sp
        )
    }
}

@Composable
private fun SectionTitle(t: String, p: Palette) {
    Text(
        t, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.ink2,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun VoiceRow(label: String, sel: Boolean, p: Palette, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (sel) "◉" else "○", fontSize = 14.sp, color = if (sel) p.accent else p.ink3)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 14.sp, color = p.ink)
    }
}