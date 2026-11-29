import Foundation

struct B50ExportLabels {
    let player: String
    let version: String
    let newTitle: String
    let oldTitle: String
    let ranks: String
    let stars: String
    let noData: String
    let noScores: String
    let emptyDescription: String
    let filterTitle: String
    let configurationTitle: String
    let theoreticalTitle: String
    let defaultConstant: String
    let fittedConstant: String
    let versionConstant: String
    let filterGroupLabels: [String: String]

    init(userName: String?, version: String?, constantMode: Best50ConstantMode, server: String, locale: Locale) {
        // Legacy .strings use the bundle's language; locale alone changes formatting, not lookup.
        let language = Bundle.preferredLocalizations(
            from: Bundle.main.localizations, forPreferences: [locale.identifier.replacing("_", with: "-")]
        ).first
        let languageBundle = language.flatMap { Bundle.main.url(forResource: $0, withExtension: "lproj") }
            .flatMap(Bundle.init(url:)) ?? .main
        func localized(_ resource: LocalizedStringResource) -> String {
            var resource = resource
            resource.locale = locale
            return String(localized: resource)
        }
        let name = userName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        player = name.isEmpty
            ? String(localized: "userProfile.defaultName", bundle: languageBundle, locale: locale)
            : name
        let serverName = switch server.lowercased() {
        case "cn": String(localized: "server.cn", bundle: languageBundle, locale: locale)
        case "intl", "us", "usa": String(localized: "server.intl", bundle: languageBundle, locale: locale)
        default: String(localized: "server.jp", bundle: languageBundle, locale: locale)
        }
        let mode: String? = switch constantMode {
        case .server: nil
        case .fitted: String(localized: "bestTable.export.fitDiff", bundle: languageBundle, locale: locale)
        case .version: String(localized: "bestTable.export.versionConstant", bundle: languageBundle, locale: locale)
        }
        let cleanVersion = version?.trimmingCharacters(in: .whitespacesAndNewlines)
        self.version = [cleanVersion, serverName, mode]
            .compactMap { $0?.isEmpty == false ? $0 : nil }
            .joined(separator: " · ")
        newTitle = localized(.Best50Export.best50ExportNewTitle)
        oldTitle = localized(.Best50Export.best50ExportOldTitle)
        ranks = localized(.Best50Export.best50ExportRankDistribution)
        stars = localized(.Best50Export.best50ExportDXStarDistribution)
        noData = String(localized: "bestTable.empty", bundle: languageBundle, locale: locale)
        noScores = localized(.Best50Export.best50ExportNoScores)
        emptyDescription = localized(.Best50Export.best50ExportEmptyDescription)
        filterTitle = localized(.Best50Export.best50ExportFilterTitle)
        configurationTitle = localized(.Best50Export.best50ExportConfigurationTitle)
        theoreticalTitle = localized(.Best50Export.best50ExportTheoreticalTitle)
        defaultConstant = localized(.Best50Export.best50ExportConstantDefault)
        fittedConstant = localized(.Best50Export.best50ExportConstantFitted)
        versionConstant = localized(.Best50Export.best50ExportConstantVersion)
        filterGroupLabels = Self.groupLabels(localized: localized)
    }

    private static func groupLabels(localized: (LocalizedStringResource) -> String) -> [String: String] {
        [
            "difficulty": localized(.Best50Export.best50ExportFilterDifficulty),
            "level": localized(.Best50Export.best50ExportFilterLevel),
            "genre": localized(.Best50Export.best50ExportFilterCategory),
            "type": localized(.Best50Export.best50ExportFilterType),
            "rank": localized(.Best50Export.best50ExportFilterRank),
            "stars": localized(.Best50Export.best50ExportFilterDXStars),
            "fc": localized(.Best50Export.best50ExportFilterFC),
            "fs": localized(.Best50Export.best50ExportFilterFS)
        ]
    }
}
