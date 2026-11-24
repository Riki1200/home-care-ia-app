import UIKit
import SwiftUI
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
    /// Swift AI engine (Firebase AI Logic hybrid + Apple Vision) injected into shared Kotlin code.
    private static let aiEngine = SwiftAiEngine()

    func makeUIViewController(context: Context) -> UIViewController {
        #if DEBUG
        AiSelfTest.runIfRequested(engine: Self.aiEngine)
        #endif
        return MainViewControllerKt.mainViewController(aiBridge: Self.aiEngine)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
        .ignoresSafeArea(edges: .all) // edge to edge display
        .ignoresSafeArea(.keyboard) // Compose has own keyboard handler
    }
}



