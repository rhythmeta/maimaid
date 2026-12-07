import Foundation
import SwiftData

private struct LxnsScoreUploadRecord: Encodable {
    let id: Int
    let songName: String
    let levelIndex: Int
    let type: String
    let achievements: Double
    let dxScore: Int
    let fc: String?
    let fs: String?

    private enum CodingKeys: String, CodingKey {
        case id
        case songName = "song_name"
        case levelIndex = "level_index"
        case type
        case achievements
        case dxScore = "dx_score"
        case fc
        case fs
    }
}

private struct LxnsScoreUploadRequest: Encodable {
    let scores: [LxnsScoreUploadRecord]
}

@MainActor
class SyncManager {
    static let shared = SyncManager()

    private init() {}

    private func sheetTitle(_ sheet: Sheet) -> String {
        sheet.song?.title ?? String(localized: "common.unknown")
    }

    /// Uploads a saved score to third-party services when enabled.
    func syncAfterScoreSave(sheet: Sheet, score: Score, context: ModelContext) async {
        await uploadToThirdPartiesIfNeeded(sheet: sheet, score: score, context: context)
    }

    private func uploadToThirdPartiesIfNeeded(
        sheet: Sheet,
        score: Score,
        context: ModelContext
    ) async {
        let thirdPartySyncEnabled = loadThirdPartySyncEnabled(context: context)
        guard thirdPartySyncEnabled else {
            return
        }

        guard let activeProfile = resolveActiveProfile(context: context),
              activeProfile.server == GameServer.cn.rawValue else {
            print("SyncManager: [ThirdParty] 跳过上送，当前激活档案属于其他服务器。")
            return
        }
        guard score.userProfileId == activeProfile.id else {
            print("SyncManager: [ThirdParty] 跳过上送，成绩不属于当前国服档案。")
            return
        }
        guard sheet.regionCn else {
            print("SyncManager: [ThirdParty] 跳过上送，谱面不在国服可玩范围。")
            return
        }

        let credentials = ProfileCredentialStore.shared.credentials(for: activeProfile.id)
        await uploadToDivingFishIfPossible(
            sheet: sheet,
            score: score,
            profile: activeProfile
        )
        await uploadToLxnsIfPossible(
            sheet: sheet,
            score: score,
            profile: activeProfile,
            lxnsRefreshToken: credentials.lxnsRefreshToken
        )
    }

    private func loadThirdPartySyncEnabled(context: ModelContext) -> Bool {
        let descriptor = FetchDescriptor<SyncConfig>()
        return (try? context.fetch(descriptor))?.first?.isAutoUploadEnabled ?? false
    }

    private func uploadToDivingFishIfPossible(
        sheet: Sheet,
        score: Score,
        profile: UserProfile
    ) async {
        let normalizedType = normalizeChartType(sheet.type)
        guard normalizedType != "utage" else {
            print("SyncManager: [Diving Fish] 跳过上送，DF 不支持宴谱。")
            return
        }

        do {
            try await BackendImportService.syncDivingFishScore(
                profileId: profile.id.uuidString.lowercased(),
                record: DivingFishScoreSyncRecord(
                    title: sheet.song?.title ?? "",
                    chartType: normalizedType == "dx" ? "dx" : "standard",
                    levelIndex: ThemeUtils.mapDifficultyToIndex(sheet.difficulty),
                    achievements: score.rate,
                    dxScore: score.dxScore,
                    fc: score.fc,
                    fs: score.fs
                )
            )
            print("SyncManager: [Diving Fish] 「\(sheetTitle(sheet))」上送成功。")
        } catch {
            print("SyncManager: [Diving Fish] 上送出错：\(error.localizedDescription)")
        }
    }

    private func uploadToLxnsIfPossible(
        sheet: Sheet,
        score: Score,
        profile: UserProfile,
        lxnsRefreshToken: String
    ) async {
        guard !lxnsRefreshToken.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            print("SyncManager: [LXNS] 跳过上送，缺少 Refresh Token。")
            return
        }
        guard let songId = resolveProviderSongId(for: sheet) else {
            print("SyncManager: [LXNS] 跳过上送，缺少可用歌曲 ID。")
            return
        }
        let accessToken = try? await ScoreImportAPI.shared.accessToken(provider: .lxns, profileID: profile.id)
        guard let accessToken else {
            print("SyncManager: [LXNS] 跳过上送，无法获取 Access Token。")
            return
        }
        guard let url = URL(string: "https://maimai.lxns.net/api/v0/user/maimai/player/scores") else {
            return
        }

        let payload = LxnsScoreUploadRequest(
            scores: [
                LxnsScoreUploadRecord(
                    id: songId,
                    songName: sheet.song?.title ?? "",
                    levelIndex: ThemeUtils.mapDifficultyToIndex(sheet.difficulty),
                    type: lxnsChartType(for: sheet.type),
                    achievements: score.rate,
                    dxScore: score.dxScore,
                    fc: score.fc,
                    fs: score.fs
                )
            ]
        )

        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue("Bearer \(accessToken)", forHTTPHeaderField: "Authorization")

        do {
            request.httpBody = try JSONEncoder().encode(payload)
            let (data, response) = try await URLSession.shared.data(for: request)
            guard let httpResponse = response as? HTTPURLResponse else {
                print("SyncManager: [LXNS] 上送失败，未收到有效响应。")
                return
            }

            if (200...299).contains(httpResponse.statusCode) {
                print("SyncManager: [LXNS] 「\(sheetTitle(sheet))」上送成功。")
            } else {
                let responseBody = String(data: data, encoding: .utf8) ?? "无响应内容"
                print("SyncManager: [LXNS] 上送失败，状态码 \(httpResponse.statusCode)，响应：\(responseBody)")
            }
        } catch {
            print("SyncManager: [LXNS] 上送出错：\(error.localizedDescription)")
        }
    }

    private func resolveProviderSongId(for sheet: Sheet) -> Int? {
        if sheet.songId > 0 {
            return sheet.songId
        }
        let fallbackSongId = sheet.song?.songId ?? 0
        return fallbackSongId > 0 ? fallbackSongId : nil
    }

    private func normalizeChartType(_ rawType: String) -> String {
        let normalized = rawType.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        switch normalized {
        case "sd", "std", "standard":
            return "std"
        case "dx":
            return "dx"
        case "utage":
            return "utage"
        default:
            return normalized
        }
    }

    private func lxnsChartType(for rawType: String) -> String {
        switch normalizeChartType(rawType) {
        case "dx":
            return "dx"
        case "utage":
            return "utage"
        default:
            return "standard"
        }
    }

    private func resolveActiveProfile(context: ModelContext) -> UserProfile? {
        let descriptor = FetchDescriptor<UserProfile>(
            predicate: #Predicate<UserProfile> { $0.isActive == true }
        )
        return (try? context.fetch(descriptor))?.first
    }
}
