import Foundation

struct DivingFishScoreSyncRecord: Encodable {
    let title: String
    let chartType: String
    let levelIndex: Int
    let achievements: Double
    let dxScore: Int
    let fc: String?
    let fs: String?
}

private struct DivingFishScoreSyncRequest: Encodable {
    let profileId: String
    let records: [DivingFishScoreSyncRecord]
}

private struct DivingFishScoreSyncResponse: Decodable {
    let syncedCount: Int
}

enum BackendImportService {
    static func syncDivingFishScore(profileId: String, record: DivingFishScoreSyncRecord) async throws {
        let request = DivingFishScoreSyncRequest(profileId: profileId, records: [record])
        let _: DivingFishScoreSyncResponse = try await BackendAPIClient.request(
            path: "v1/imports:syncDivingFishScores",
            method: "POST",
            body: request,
            authentication: .required
        )
    }
}
