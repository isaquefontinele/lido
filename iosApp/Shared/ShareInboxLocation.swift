import Foundation

/// Where the Share Extension leaves shares for the app: `ShareInbox/` in the App Group container.
/// The group id comes from the `LidoAppGroup` Info.plist key (set from APP_GROUP_ID in project.yml).
enum ShareInboxLocation {
    static var directory: URL? {
        guard
            let group = Bundle.main.object(forInfoDictionaryKey: "LidoAppGroup") as? String,
            let container = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group)
        else { return nil }
        return container.appendingPathComponent("ShareInbox", isDirectory: true)
    }
}
