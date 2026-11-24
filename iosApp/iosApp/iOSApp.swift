import SwiftUI
import FirebaseCore
import FirebaseAppCheck

/// App Check must be configured BEFORE FirebaseApp.configure().
/// Debug builds use the debug provider (the token is printed to the Xcode console:
/// "[AppCheckCore][I-GAC004001] App Check debug token: '...'" — register it in
/// Firebase console > Security > App Check > Apps > ⋮ > Manage debug tokens).
/// Release builds use App Attest.
class HomeCareAppCheckProviderFactory: NSObject, AppCheckProviderFactory {
    func createProvider(with app: FirebaseApp) -> AppCheckProvider? {
        return AppAttestProvider(app: app)
    }
}

class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey : Any]? = nil) -> Bool {
        #if DEBUG
        AppCheck.setAppCheckProviderFactory(AppCheckDebugProviderFactory())
        #else
        AppCheck.setAppCheckProviderFactory(HomeCareAppCheckProviderFactory())
        #endif
        FirebaseApp.configure()
        return true
    }
}


@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var delegate
    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
