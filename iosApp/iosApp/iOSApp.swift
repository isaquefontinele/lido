import SwiftUI
import UIKit
import ComposeApp

@main
struct iOSApp: App {
    init() {
        Koin_iosKt.doInitKoin()
        // Fires at launch and whenever the app returns to the foreground,
        // picking up links saved through the Share Extension in the meantime.
        NotificationCenter.default.addObserver(
            forName: UIApplication.didBecomeActiveNotification,
            object: nil,
            queue: .main
        ) { _ in
            if let inbox = ShareInboxLocation.directory {
                Koin_iosKt.drainShareInbox(directory: inbox.path)
            }
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
