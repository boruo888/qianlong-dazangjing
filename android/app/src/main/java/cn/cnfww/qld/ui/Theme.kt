package cn.cnfww.qld.ui

import androidx.compose.ui.graphics.Color

/** 网站 style.css 的配色（宣纸 / 墨 / 朱印），浅色 + 夜间两套 */
data class Palette(
    val paper: Color, val paper2: Color, val card: Color, val card2: Color,
    val ink: Color, val ink2: Color, val ink3: Color,
    val line: Color, val line2: Color,
    val accent: Color, val accent2: Color, val accentSoft: Color,
    val gold: Color, val famous: Color, val famousSoft: Color,
    val mark: Color, val readInk: Color
)

fun palette(dark: Boolean): Palette = if (dark) {
    Palette(
        paper = Color(0xFF181915), paper2 = Color(0xFF1D1E19),
        card = Color(0xFF22231D), card2 = Color(0xFF262720),
        ink = Color(0xFFDED7C6), ink2 = Color(0xFFB3AB97), ink3 = Color(0xFF857E6C),
        line = Color(0xFF3A3A30), line2 = Color(0xFF30312A),
        accent = Color(0xFFD08055), accent2 = Color(0xFFE09A70), accentSoft = Color(0xFF3A2C22),
        gold = Color(0xFFC7A06A), famous = Color(0xFFE08A78), famousSoft = Color(0xFF33241F),
        mark = Color(0xFF5A4A1C), readInk = Color(0xFFDED7C6)
    )
} else {
    Palette(
        paper = Color(0xFFF5F0E4), paper2 = Color(0xFFEFE8D8),
        card = Color(0xFFFFFDF8), card2 = Color(0xFFFBF7EC),
        ink = Color(0xFF2C2822), ink2 = Color(0xFF5B5346), ink3 = Color(0xFF8B8271),
        line = Color(0xFFE3D9C4), line2 = Color(0xFFECE4D2),
        accent = Color(0xFF9A4B2D), accent2 = Color(0xFF7D3A21), accentSoft = Color(0xFFF3E6DC),
        gold = Color(0xFFB08D57), famous = Color(0xFFB23B2E), famousSoft = Color(0xFFFBF0EA),
        mark = Color(0xFFF6E2A4), readInk = Color(0xFF3B3128)
    )
}