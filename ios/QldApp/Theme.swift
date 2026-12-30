import SwiftUI

extension Color {
    init(hex: UInt, alpha: Double = 1.0) {
        self.init(.sRGB,
                  red: Double((hex >> 16) & 0xff) / 255.0,
                  green: Double((hex >> 8) & 0xff) / 255.0,
                  blue: Double(hex & 0xff) / 255.0,
                  opacity: alpha)
    }
}

/// 网站 style.css 的配色（宣纸 / 墨 / 朱印），浅色 + 夜间两套
struct Palette {
    let paper: Color
    let paper2: Color
    let card: Color
    let card2: Color
    let ink: Color
    let ink2: Color
    let ink3: Color
    let line: Color
    let line2: Color
    let accent: Color
    let accent2: Color
    let accentSoft: Color
    let gold: Color
    let famous: Color
    let famousSoft: Color
    let mark: Color
    let readInk: Color

    static func of(_ scheme: ColorScheme) -> Palette {
        if scheme == .dark {
            return Palette(
                paper: Color(hex: 0x181915), paper2: Color(hex: 0x1d1e19),
                card: Color(hex: 0x22231d), card2: Color(hex: 0x262720),
                ink: Color(hex: 0xded7c6), ink2: Color(hex: 0xb3ab97), ink3: Color(hex: 0x857e6c),
                line: Color(hex: 0x3a3a30), line2: Color(hex: 0x30312a),
                accent: Color(hex: 0xd08055), accent2: Color(hex: 0xe09a70), accentSoft: Color(hex: 0x3a2c22),
                gold: Color(hex: 0xc7a06a), famous: Color(hex: 0xe08a78), famousSoft: Color(hex: 0x33241f),
                mark: Color(hex: 0x5a4a1c), readInk: Color(hex: 0xded7c6))
        }
        return Palette(
            paper: Color(hex: 0xf5f0e4), paper2: Color(hex: 0xefe8d8),
            card: Color(hex: 0xfffdf8), card2: Color(hex: 0xfbf7ec),
            ink: Color(hex: 0x2c2822), ink2: Color(hex: 0x5b5346), ink3: Color(hex: 0x8b8271),
            line: Color(hex: 0xe3d9c4), line2: Color(hex: 0xece4d2),
            accent: Color(hex: 0x9a4b2d), accent2: Color(hex: 0x7d3a21), accentSoft: Color(hex: 0xf3e6dc),
            gold: Color(hex: 0xb08d57), famous: Color(hex: 0xb23b2e), famousSoft: Color(hex: 0xfbf0ea),
            mark: Color(hex: 0xf6e2a4), readInk: Color(hex: 0x3b3128))
    }
}