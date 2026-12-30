import Foundation
import AVFoundation

/// 系统 TTS 朗读（AVSpeechSynthesizer，离线）
/// - 音色：UserDefaults "voiceId"（空 = 系统中文默认）
/// - 语速：UserDefaults "speechRate"（0.5 ~ 3.0 倍；AVSpeechUtterance.rate 上限 1.0）
/// - 自动续读：nextProvider 每次返回下一段文本（下一页正文），读完当前页自动读下一页
final class SpeechService: NSObject, ObservableObject, AVSpeechSynthesizerDelegate {
    static let shared = SpeechService()
    @Published var speaking = false

    private let synth = AVSpeechSynthesizer()
    private var nextProvider: (() -> String?)?

    override init() {
        super.init()
        synth.delegate = self
    }

    static func zhVoices() -> [AVSpeechSynthesisVoice] {
        AVSpeechSynthesisVoice.speechVoices().filter { $0.language.hasPrefix("zh") }
    }

    /// 连续朗读：nextProvider 依次返回文本，返回 nil 结束
    func start(next: @escaping () -> String?) {
        stop()
        nextProvider = next
        speaking = true
        playNext()
    }

    /// 只读一段（AI 解读用）
    func speakOnce(_ text: String) {
        var used = false
        start {
            if used { return nil }
            used = true
            return text
        }
    }

    func stop() {
        speaking = false
        nextProvider = nil
        if synth.isSpeaking { synth.stopSpeaking(at: .immediate) }
    }

    private func playNext() {
        guard speaking else { return }
        guard let t = nextProvider?(), !t.isEmpty else {
            speaking = false
            return
        }
        let u = AVSpeechUtterance(string: t)
        if let vid = UserDefaults.standard.string(forKey: "voiceId"), !vid.isEmpty,
           let v = AVSpeechSynthesisVoice(identifier: vid) {
            u.voice = v
        } else if let v = AVSpeechSynthesisVoice(language: "zh-CN") {
            u.voice = v
        }
        var mult = UserDefaults.standard.double(forKey: "speechRate")
        if mult <= 0 { mult = 1.0 }
        mult = max(0.5, min(3.0, mult))
        u.rate = Float(min(1.0, 0.5 * mult))
        synth.speak(u)
    }

    func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        if speaking { playNext() }
    }
}