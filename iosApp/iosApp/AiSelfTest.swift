#if DEBUG
import Foundation
import ComposeApp

/// Debug-only smoke test of the hybrid engine. Run with the launch argument `-aiSelfTest`:
///   xcrun simctl launch --console-pty booted com.remeodev.homecareapp -aiSelfTest
/// It sends one ONLY_ON_DEVICE diagnosis and prints the source, latency and JSON.
enum AiSelfTest {
    static func runIfRequested(engine: SwiftAiEngine) {
        guard ProcessInfo.processInfo.arguments.contains("-aiSelfTest") else { return }
        engine.onDeviceStatus { status in
            print("[AiSelfTest] on-device status: \(status)")
        }
        let request = IosAiRequest(
            task: "DIAGNOSIS",
            system: "You are Home Care, a careful home-maintenance assistant. Identify the object, assess its condition, "
                + "and decide ONE action: monitor, clean, repair, replace, or call_pro. Answer only with JSON.",
            prompt: "No photo. Description from the user: \"The AC drips water and smells musty.\"\n"
                + "JSON shape: {\"item\":string,\"condition\":string,\"severity\":\"low|medium|high|urgent\","
                + "\"action\":\"monitor|clean|repair|replace|call_pro\",\"urgency_days\":int,\"steps\":[string],\"summary\":string}",
            image: nil,
            mode: "ONLY_ON_DEVICE",
            temperature: 0.2,
            cloudModel: SwiftAiEngine.defaultCloudModel
        )
        engine.generate(request: request) { response in
            if let code = response.errorCode {
                print("[AiSelfTest] error \(code): \(response.errorMessage ?? "")")
            } else {
                print("[AiSelfTest] source=\(response.onDevice ? "ON_DEVICE" : "CLOUD") latency=\(response.latencyMs)ms")
                print("[AiSelfTest] \(response.text ?? "")")
            }
        }
    }
}
#endif
