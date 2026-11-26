import Foundation
import FirebaseAILogic
import UIKit
import Vision
import ComposeApp

/// Firebase AI Logic hybrid engine for iOS, injected into shared Kotlin code as `IosAiBridge`.
///
/// - On-device: Apple Foundation Models (`.systemModel()`), requires Apple Intelligence.
/// - Cloud: Gemini via the Gemini Developer API backend.
/// - Photos: Foundation Models is text-only, so photos are turned into a text description with
///   Apple Vision (text recognition + image classification) ON DEVICE. The photo itself is never
///   uploaded on iOS, not even when "photos to cloud" is enabled.
final class SwiftAiEngine: NSObject, IosAiBridge {

    /// Default cloud model; overridable through Remote Config (later milestone).
    static let defaultCloudModel = "gemini-3.5-flash-lite"
    private static let onDeviceModelVersion = "apple-foundation-models-system-language-model"

    private let cloudModelName: String
    private lazy var ai = FirebaseAI.firebaseAI(backend: .googleAI())

    init(cloudModelName: String = SwiftAiEngine.defaultCloudModel) {
        self.cloudModelName = cloudModelName
    }

    // MARK: - IosAiBridge

    func onDeviceStatus(completion: @escaping (String) -> Void) {
        completion(Self.currentStatus())
    }

    func generate(request: IosAiRequest, completion: @escaping (IosAiResponse) -> Void) {
        Task {
            completion(await self.run(request))
        }
    }

    // MARK: - Implementation

    private static func currentStatus() -> String {
        switch FirebaseAI.SystemLanguageModel.systemModel().availability {
        case .available:
            return "AVAILABLE"
        case .unavailable(.modelNotReady):
            return "DOWNLOADING"
        default:
            return "UNAVAILABLE"
        }
    }

    private func run(_ request: IosAiRequest) async -> IosAiResponse {
        let first = await runOnce(request)
        // The first on-device request after launch can fail while the system model warms up.
        guard first.errorCode == "FAILURE" else { return first }
        try? await Task.sleep(nanoseconds: 700_000_000)
        return await runOnce(request)
    }

    private func runOnce(_ request: IosAiRequest) async -> IosAiResponse {
        let onDeviceAvailable = Self.currentStatus() == "AVAILABLE"
        if request.mode == "ONLY_ON_DEVICE" && !onDeviceAvailable {
            return Self.error("ON_DEVICE_UNAVAILABLE", "On-device model unavailable")
        }

        var prompt = request.prompt
        if let image = request.image {
            prompt = "\(await Self.describePhoto(image))\n\n\(prompt)"
        }

        // Default guardrails on devices. The simulator's guardrail classifier fails
        // (SensitiveContentAnalysisML error 15), so the simulator uses the permissive setting.
        #if targetEnvironment(simulator)
        let system: any LanguageModelProvider = .systemModel(guardrails: .permissiveContentTransformations)
        #else
        let system: any LanguageModelProvider = .systemModel()
        #endif
        let cloud: any LanguageModelProvider = .geminiModel(name: cloudModelName)
        let model: any LanguageModelProvider
        switch request.mode {
        case "ONLY_ON_DEVICE": model = system
        case "ONLY_IN_CLOUD": model = cloud
        case "PREFER_IN_CLOUD": model = .hybridModel(primary: cloud, secondary: system)
        default: model = .hybridModel(primary: system, secondary: cloud) // PREFER_ON_DEVICE
        }

        // A new session per request: on-device inference is single-turn.
        let session = ai.generativeModelSession(model: model, instructions: request.system)
        let options = ResponseGenerationOptions.hybrid(
            gemini: GenerationConfig(temperature: request.temperature, responseMIMEType: "application/json"),
            foundationModels: FirebaseAI.GenerationOptions(temperature: Double(request.temperature))
        )
        let started = Date()
        do {
            let response = try await session.respond(to: prompt, options: options)
            let latency = Int64(Date().timeIntervalSince(started) * 1000)
            let onDevice = response.rawResponse.modelVersion == Self.onDeviceModelVersion
            return IosAiResponse(
                text: response.content,
                onDevice: onDevice,
                latencyMs: latency,
                errorCode: nil,
                errorMessage: nil
            )
        } catch {
            print("[SwiftAiEngine] \(request.task) \(request.mode) failed: \(error)")
            return Self.error("FAILURE", String(describing: error))
        }
    }

    private static func error(_ code: String, _ message: String) -> IosAiResponse {
        IosAiResponse(text: nil, onDevice: false, latencyMs: 0, errorCode: code, errorMessage: message)
    }

    /// Apple Vision, fully on device: top image labels + recognized text (e.g. appliance nameplates).
    private static func describePhoto(_ data: Data) async -> String {
        guard let cgImage = UIImage(data: data)?.cgImage else {
            return "Photo could not be read."
        }
        let textRequest = VNRecognizeTextRequest()
        textRequest.recognitionLevel = .accurate
        let classifyRequest = VNClassifyImageRequest()
        let handler = VNImageRequestHandler(cgImage: cgImage, options: [:])
        do {
            try handler.perform([textRequest, classifyRequest])
        } catch {
            return "Photo could not be analyzed on this device."
        }
        let labels = (classifyRequest.results ?? [])
            .filter { $0.confidence > 0.15 }
            .prefix(8)
            .map { "\($0.identifier.replacingOccurrences(of: "_", with: " ")) (\(Int($0.confidence * 100))%)" }
        let text = (textRequest.results ?? [])
            .compactMap { $0.topCandidates(1).first?.string }
            .prefix(30)
            .joined(separator: " | ")
        return """
        The photo was analyzed on this device with Apple Vision (the photo itself is not shared).
        Detected objects: \(labels.isEmpty ? "none" : labels.joined(separator: ", ")).
        Visible text: \(text.isEmpty ? "none" : text).
        """
    }
}
