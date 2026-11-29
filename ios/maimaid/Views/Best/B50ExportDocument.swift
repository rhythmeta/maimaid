import Foundation
import CoreGraphics

/// An immutable snapshot of the selected scores and their export metadata.
struct B50ExportDocument {
    let b35: [RatingUtils.RatingEntry]
    let b15: [RatingUtils.RatingEntry]
    let totalRating: Int
    let labels: B50ExportLabels
    let date: Date
    let filterSummary: B50ExportFilterLayout?

    var entries: [RatingUtils.RatingEntry] { b15 + b35 }
    var sectionTop: CGFloat {
        filterSummary.map { $0.backgroundBottom + 24 }
            ?? (B50ExportLayout.headerHeight + (entries.isEmpty ? 0 : 24))
    }
    var height: CGFloat {
        sectionTop + B50ExportLayout.sectionHeight(b15.count) + B50ExportLayout.sectionHeight(b35.count)
            + (entries.isEmpty ? 240 : 0) + B50ExportLayout.footerHeight
    }

    init(
        b35: [RatingUtils.RatingEntry], b15: [RatingUtils.RatingEntry], totalRating: Int,
        userName: String?, currentVersion: String?, constantMode: Best50ConstantMode,
        server: String, filters: BestTableFilterSettings = BestTableFilterSettings(), theoretical: Bool = false,
        locale: Locale = .current, date: Date = .now
    ) {
        self.b35 = b35
        self.b15 = b15
        self.totalRating = totalRating
        let effectiveMode: Best50ConstantMode = theoretical ? .version : constantMode
        let labels = B50ExportLabels(
            userName: userName, version: currentVersion, constantMode: effectiveMode,
            server: server, locale: locale
        )
        self.labels = labels
        var typography = B50ExportTypography()
        filterSummary = B50ExportFilterSummary.layout(
            filters: filters, theoretical: theoretical, constantMode: effectiveMode, labels: labels,
            measure: { typography.measure($0, size: $1, weight: $2) }
        )
        self.date = date
    }
}
