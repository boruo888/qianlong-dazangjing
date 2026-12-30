import SwiftUI

struct SettingsView: View {
    @AppStorage("theme") private var theme = "system"
    @AppStorage("fontScale") private var fontScale = 1.0
    @AppStorage("voiceId") private var voiceId = ""
    @AppStorage("speechRate") private var speechRate = 1.0

    private let voices = SpeechService.zhVoices()

    var body: some View {
        NavigationStack {
            Form {
                Section("外观") {
                    Picker("主题", selection: $theme) {
                        Text("跟随系统").tag("system")
                        Text("浅色").tag("light")
                        Text("深色").tag("dark")
                    }
                    .pickerStyle(.segmented)
                }

                Section("阅读字号") {
                    HStack {
                        Text("A-")
                        Slider(value: $fontScale, in: 0.5...3.0, step: 0.05)
                        Text("A+")
                    }
                    Text(String(format: "当前字号：%.2f×（阅读页底部 A- / A / A+ 也可调）", fontScale))
                        .font(.system(size: 12)).foregroundColor(.secondary)
                }

                Section("朗读") {
                    Picker("音色", selection: $voiceId) {
                        Text("默认（系统中文）").tag("")
                        ForEach(voices, id: \.identifier) { v in
                            Text("\(v.name)（\(v.language)）").tag(v.identifier)
                        }
                    }
                    HStack {
                        Text("语速")
                        Slider(value: $speechRate, in: 0.5...3.0, step: 0.1)
                        Text(String(format: "%.1f×", speechRate))
                            .frame(width: 44, alignment: .trailing)
                    }
                    Text("注：系统朗读引擎语速上限约 2×，再往上（3×）为封顶值。")
                        .font(.system(size: 12)).foregroundColor(.secondary)
                }

                Section("关于") {
                    Text("乾隆大藏经 · 离线版")
                    Text("内容：全藏 1,594 部 · 6,920 卷 · 85,527 页 · 约 5,705 万字；AI 解读 8,514 条（本卷 6,920 + 全经 1,594）。全部内置，完全离线，不联网。")
                        .font(.system(size: 13))
                    Text("全藏共分正藏和续藏两类  正藏共485函")
                        .font(.system(size: 12)).foregroundColor(.secondary)
                    Text("欢迎提出宝贵意见 ❖ 运维微信：WZJJKFQ")
                        .font(.system(size: 13, weight: .bold))
                }
            }
            .navigationTitle("设置")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}