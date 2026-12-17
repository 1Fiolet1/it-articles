import ArticlesShared
import SwiftUI

@main
struct ArticlesApp: App {
    var body: some Scene {
        WindowGroup {
            ArticlesRoot()
                .ignoresSafeArea(.keyboard)
                .preferredColorScheme(.light)
        }
    }
}

private struct ArticlesRoot: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        #if DEBUG
        let host = Bundle.main.url(forResource: "BackendHost", withExtension: "txt")
            .flatMap { try? String(contentsOf: $0, encoding: .utf8) }
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
        #if targetEnvironment(simulator)
        let fallback = "http://127.0.0.1:8080"
        #else
        let fallback = host.flatMap { $0.isEmpty ? nil : "http://\($0).local:8080" } ?? ""
        #endif
        return MainViewControllerKt.MainViewController(
            defaultApiUrl: fallback,
            allowServerChanges: true
        )
        #else
        let url = Bundle.main.object(forInfoDictionaryKey: "ArticlesAPIURL") as? String ?? ""
        return MainViewControllerKt.MainViewController(
            defaultApiUrl: url,
            allowServerChanges: false
        )
        #endif
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
