import Foundation

struct ConstantTableExportLabels {
    let title: String
    let version: String
    let charts: String
    let groups: String
    let songs: String
    let generated: String
    let played: String
    let types: String
    let ranks: String
    let combo: String
    let sync: String
    let filters: String
    let favorite: String
    let unplayed: String
    let empty: String
    let utage: String

    init(server: String, version: String?, played: Int, total: Int, locale: Locale, utageOnly: Bool = false) {
        func localized(_ resource: LocalizedStringResource) -> String {
            var resource = resource
            resource.locale = locale
            return String(localized: resource)
        }
        title = localized(utageOnly ? .ConstantTableExport.constantTableExportUtageTitle
                                   : .ConstantTableExport.constantTableExportTitle)
        utage = localized(.ConstantTableExport.constantTableExportUtageCharts)
        charts = localized(.ConstantTableExport.constantTableExportCharts)
        groups = localized(.ConstantTableExport.constantTableExportGroups)
        songs = localized(.ConstantTableExport.constantTableExportSongs)
        generated = localized(.ConstantTableExport.constantTableExportGenerated)
        self.played = localized(.ConstantTableExport.constantTableExportPlayed) + " \(played) / \(total)"
        types = localized(.ConstantTableExport.constantTableExportTypes)
        ranks = localized(.ConstantTableExport.constantTableExportRanks)
        combo = localized(.ConstantTableExport.constantTableExportCombo)
        sync = localized(.ConstantTableExport.constantTableExportSync)
        filters = localized(.ConstantTableExport.constantTableExportFilters)
        favorite = localized(.ConstantTableExport.constantTableExportFavorite)
        unplayed = localized(.ConstantTableExport.constantTableExportUnplayed)
        empty = localized(.ConstantTableExport.constantTableExportEmpty)
        self.version = B50ExportLabels(
            userName: nil, version: version, constantMode: .server, server: server, locale: locale
        ).version
    }

    func sectionCount(_ count: Int) -> String { "\(count) \(charts)" }
}
