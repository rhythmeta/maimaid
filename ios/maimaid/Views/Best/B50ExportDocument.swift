import Foundation
import CoreGraphics

/// An immutable snapshot of the selected scores and their export metadata.
struct B50ExportDocument {
    let b35: [RatingUtils.RatingEntry]
    let b15: [RatingUtils.RatingEntry]
    let totalRating: Int
    let labels: B50ExportLabels
    let date: Date

    var entries: [RatingUtils.RatingEntry] { b15 + b35 }
    var height: CGFloat { B50ExportLayout.height(newCount: b15.count, oldCount: b35.count) }

    init(
        b35: [RatingUtils.RatingEntry], b15: [RatingUtils.RatingEntry], totalRating: Int,
        userName: String?, currentVersion: String?, constantMode: Best50ConstantMode,
        server: String, locale: Locale = .current, date: Date = .now
    ) {
        self.b35 = b35
        self.b15 = b15
        self.totalRating = totalRating
        self.labels = B50ExportLabels(
            userName: userName, version: currentVersion, constantMode: constantMode,
            server: server, locale: locale
        )
        self.date = date
    }
}
