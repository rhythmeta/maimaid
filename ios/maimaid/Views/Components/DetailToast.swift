import SwiftUI

@MainActor
@Observable
final class DetailToast {
    private(set) var message: String?
    private(set) var presentation = 0

    func copy(_ text: String, label: String) {
        UIPasteboard.general.string = text
        show(String(localized: "song.detail.copy.success \(label)"))
    }

    func show(_ text: String) {
        presentation += 1
        message = text
    }

    func dismiss() {
        message = nil
    }
}
