import Foundation

enum StaticAssetURL {
    nonisolated private static let legacyCoverBaseURL = URL(
        string: "https://dp4p6x0xfi5o9.cloudfront.net/maimai/img/cover/")
    nonisolated private static let coverBaseURLKey = "static.assets.coverBaseURL"
    nonisolated private static let coverFallbackBaseURLKey = "static.assets.coverFallbackBaseURL"

    nonisolated static func update(_ configuration: StaticAssetConfiguration?) {
        update(configuration?.coverBaseUrl, for: coverBaseURLKey)
        update(configuration?.coverFallbackBaseUrl, for: coverFallbackBaseURLKey)
    }

    nonisolated static func coverURL(for imageName: String) -> URL? {
        coverURLs(for: imageName).first
    }

    nonisolated static func coverURLs(for imageName: String) -> [URL] {
        candidateURLs(
            name: imageName,
            primaryKey: coverBaseURLKey,
            fallbackKey: coverFallbackBaseURLKey,
            legacyBaseURL: legacyCoverBaseURL
        )
    }

    nonisolated static func presetAvatarPath(for id: Int) -> String {
        "icon/\(id).png"
    }

    nonisolated static func presetAvatarURL(for id: Int) -> URL? {
        CollectibleAssets.url(for: presetAvatarPath(for: id))
    }

    /// Normalize previously saved URLs on read, including Cloudflare transforms and backup restores.
    nonisolated static func presetAvatarID(from avatarURL: String?) -> Int? {
        guard let avatarURL, let url = URL(string: avatarURL), url.scheme == "https",
              let host = url.host(), let match = url.path().firstMatch(of: /\/([0-9]+)\.png$/),
              let id = Int(match.1), id > 0 else { return nil }
        let directory = url.path().dropLast(match.0.count)
        let isLXNS = host == "assets2.lxns.net" && directory == "/maimai/icon"
        let isLegacyWorker = directory.hasSuffix("/lxns-icons")
        let isCurrentWorker = host == presetAvatarURL(for: id)?.host() && directory.hasSuffix("/collections/icon")
        return isLXNS || isLegacyWorker || isCurrentWorker ? id : nil
    }

    nonisolated private static func candidateURLs(
        name: String,
        primaryKey: String,
        fallbackKey: String,
        legacyBaseURL: URL?
    ) -> [URL] {
        let bases = [configuredURL(for: primaryKey), configuredURL(for: fallbackKey), legacyBaseURL]
        var seen = Set<URL>()
        return bases.compactMap { baseURL in
            guard let baseURL else { return nil }
            let url = baseURL.appending(path: name)
            return seen.insert(url).inserted ? url : nil
        }
    }

    nonisolated private static func configuredURL(for key: String) -> URL? {
        guard let value = UserDefaults.standard.string(forKey: key) else { return nil }
        return URL(string: normalizedImageTransformation(value))
    }

    nonisolated private static func update(_ value: String?, for key: String) {
        if let value {
            UserDefaults.standard.set(normalizedImageTransformation(value), forKey: key)
        } else {
            UserDefaults.standard.removeObject(forKey: key)
        }
    }

    nonisolated private static func normalizedImageTransformation(_ value: String) -> String {
        value
            .replacing("/cdn-cgi/image/format=avif/", with: "/cdn-cgi/image/format=png/")
            .replacing("/cdn-cgi/image/f=avif/", with: "/cdn-cgi/image/format=png/")
            .replacing("/cdn-cgi/image/format=auto/", with: "/cdn-cgi/image/format=png/")
            .replacing("/cdn-cgi/image/f=auto/", with: "/cdn-cgi/image/format=png/")
            .replacing("/cdn-cgi/image/format=webp/", with: "/cdn-cgi/image/format=png/")
            .replacing("/cdn-cgi/image/f=webp/", with: "/cdn-cgi/image/format=png/")
    }
}
