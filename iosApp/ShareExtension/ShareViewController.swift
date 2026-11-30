import UIKit
import UniformTypeIdentifiers

/// Same JSON shape as `SharedEntry` in the shared Kotlin module.
private struct SharedEntry: Encodable {
    let text: String
    let title: String?
}

/// Saves the shared link to the App Group inbox, confirms briefly and closes.
/// The app imports the inbox the next time it becomes active.
@objc(ShareViewController)
final class ShareViewController: UIViewController {
    private let label = UILabel()

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .clear
        label.font = .preferredFont(forTextStyle: .headline)
        label.adjustsFontForContentSizeCategory = true
        label.textAlignment = .center
        label.backgroundColor = .secondarySystemBackground
        label.layer.cornerRadius = 12
        label.layer.masksToBounds = true
        label.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(label)
        NSLayoutConstraint.activate([
            label.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            label.centerYAnchor.constraint(equalTo: view.centerYAnchor),
            label.widthAnchor.constraint(equalToConstant: 240),
            label.heightAnchor.constraint(equalToConstant: 64),
        ])

        Task { await handleShare() }
    }

    private func handleShare() async {
        let items = extensionContext?.inputItems as? [NSExtensionItem] ?? []
        let saved: Bool
        if let text = await sharedText(in: items) {
            let title = items.lazy.compactMap { $0.attributedContentText?.string }.first { !$0.isEmpty }
            saved = write(SharedEntry(text: text, title: title))
        } else {
            saved = false
        }

        label.text = saved
            ? NSLocalizedString("share.saved", comment: "Shown after a link was saved")
            : NSLocalizedString("share.no_url", comment: "Shown when nothing could be saved")
        try? await Task.sleep(nanoseconds: 700_000_000)
        extensionContext?.completeRequest(returningItems: nil)
    }

    /// A web URL if one was shared, otherwise plain text (which may contain a URL).
    private func sharedText(in items: [NSExtensionItem]) async -> String? {
        let providers = items.flatMap { $0.attachments ?? [] }
        for provider in providers where provider.hasItemConformingToTypeIdentifier(UTType.url.identifier) {
            if let url = await load(UTType.url, from: provider) as? URL, !url.isFileURL {
                return url.absoluteString
            }
        }
        for provider in providers where provider.hasItemConformingToTypeIdentifier(UTType.plainText.identifier) {
            if let text = await load(UTType.plainText, from: provider) as? String {
                return text
            }
        }
        return nil
    }

    private func load(_ type: UTType, from provider: NSItemProvider) async -> NSSecureCoding? {
        await withCheckedContinuation { continuation in
            provider.loadItem(forTypeIdentifier: type.identifier, options: nil) { item, _ in
                continuation.resume(returning: item)
            }
        }
    }

    private func write(_ entry: SharedEntry) -> Bool {
        guard let directory = ShareInboxLocation.directory else { return false }
        do {
            try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
            // Millisecond prefix keeps the app's name-ordered import in sharing order.
            let name = "\(Int64(Date().timeIntervalSince1970 * 1000))-\(UUID().uuidString).json"
            try JSONEncoder().encode(entry).write(to: directory.appendingPathComponent(name), options: .atomic)
            return true
        } catch {
            return false
        }
    }
}
