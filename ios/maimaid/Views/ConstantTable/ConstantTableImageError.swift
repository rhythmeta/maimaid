import Foundation

nonisolated enum ConstantTableImageError: LocalizedError {
    case encodingFailed

    var errorDescription: String? {
        String(localized: .ConstantTablePage.constantTableImageEncodingFailed)
    }
}
