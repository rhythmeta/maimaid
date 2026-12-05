import Foundation

struct ScoreImportPayload {
  let scores: [ImportedScore]
  let fetchedCount: Int
  var rating: Int?
  var name: String?
  var plate: String?
  /// True when the provider could not see the combo/sync badges (the user-id
  /// only quick import). Existing badges are then kept instead of cleared.
  var keepUnknownJudgements = false

  static func decode(
    _ data: Data, provider: ScoreImportProvider, keepUnknownJudgements: Bool = false
  ) throws -> Self {
    if provider == .sgwcmaid {
      var payload = try decodeSgwcmaid(data)
      payload.keepUnknownJudgements = keepUnknownJudgements
      return payload
    }
    guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
      throw ScoreImportError(code: "invalid_response")
    }
    if provider == .lxns, root["success"] as? Bool != true {
      throw ScoreImportError(code: "invalid_response")
    }
    guard let rows = root[provider == .lxns ? "data" : "records"] as? [[String: Any]] else {
      throw ScoreImportError(code: "invalid_response")
    }
    let scores = rows.compactMap { row -> ImportedScore? in
      guard let achievement = (row["achievements"] as? NSNumber)?.doubleValue,
        achievement.isFinite, (0...101).contains(achievement),
        let rawType = row["type"] as? String,
        let level = row["level_index"] as? Int
      else { return nil }
      let type = chartType(rawType)
      guard ["standard", "dx", "utage"].contains(type), (0...4).contains(level) || type == "utage"
      else { return nil }
      let rawID = (row[provider == .lxns ? "id" : "song_id"] as? Int) ?? 0
      let songID =
        provider == .lxns && type == "dx" && rawID > 0 && rawID < 10000 ? rawID + 10000 : rawID
      let dx = row["dx_score"] as? Int ?? row["dxScore"] as? Int ?? 0
      guard dx >= 0 else { return nil }
      var playedAt: Date?
      if provider == .lxns, let rawDate = row["play_time"] as? String {
        playedAt =
          (try? Date(rawDate, strategy: .iso8601))
          ?? (try? Date(
            rawDate,
            strategy: .iso8601.year().month().day().time(includingFractionalSeconds: true).timeZone(
              separator: .colon)))
        if let date = playedAt, date.timeIntervalSince1970 <= 0 { playedAt = nil }
      }
      return ImportedScore(
        songID: songID,
        title: row[provider == .lxns ? "song_name" : "title"] as? String ?? "",
        type: type, levelIndex: level, achievement: achievement, dxScore: dx,
        fc: ThemeUtils.canonicalFC(row["fc"] as? String), fs: canonicalFS(row["fs"] as? String),
        playedAt: playedAt, playCount: nil)
    }
    return Self(
      scores: scores, fetchedCount: rows.count, rating: root["rating"] as? Int,
      name: root["nickname"] as? String, plate: root["plate"] as? String)
  }

  static func chartType(_ type: String) -> String {
    switch type.lowercased() {
    case "sd", "std": "standard"
    default: type.lowercased()
    }
  }

  /// Decodes the `music.json` array returned by the chime exchange.
  ///
  /// Every entry holds a `userMusicDetailList` whose `musicId` is the provider
  /// song ID and whose charts are split by ID range: below 10000 is a standard
  /// chart and the rest are DX charts. Rows that fail validation are dropped
  /// individually, but still count towards the fetched total, matching Android.
  private static func decodeSgwcmaid(_ data: Data) throws -> Self {
    guard let rows = try JSONSerialization.jsonObject(with: data) as? [[String: Any]] else {
      throw ScoreImportError(code: "invalid_response")
    }
    var scores: [ImportedScore] = []
    var fetchedCount = 0
    for row in rows {
      guard let details = row["userMusicDetailList"] as? [[String: Any]] else { continue }
      fetchedCount += details.count
      for detail in details {
        guard let songID = SgwcmaidJSON.int(detail["musicId"]),
          let level = SgwcmaidJSON.int(detail["level"]), (0...4).contains(level),
          let achievement = SgwcmaidJSON.double(detail["achievement"]),
          achievement.isFinite, (0.0...1_010_000.0).contains(achievement),
          let dxScore = SgwcmaidJSON.int(detail["deluxscoreMax"]), dxScore >= 0
        else { continue }
        scores.append(
          ImportedScore(
            songID: songID,
            title: "",
            type: songID < 10_000 ? "standard" : "dx",
            levelIndex: level,
            achievement: achievement / 10_000,
            dxScore: dxScore,
            fc: sgwcmaidFC(SgwcmaidJSON.int(detail["comboStatus"])),
            fs: sgwcmaidFS(SgwcmaidJSON.int(detail["syncStatus"])),
            playedAt: nil,
            playCount: playCount(detail)))
      }
    }
    return Self(
      scores: scores, fetchedCount: fetchedCount, rating: nil, name: nil, plate: nil)
  }

  /// The cabinet's per-chart play count. Only `GetUserMusicApi` reports it;
  /// the rival quick import omits the field, so it decodes to nil.
  private static func playCount(_ detail: [String: Any]) -> Int? {
    guard let count = SgwcmaidJSON.int(detail["playCount"]), count > 0 else { return nil }
    return count
  }

  private static func sgwcmaidFC(_ value: Int?) -> String? {
    switch value {
    case 1: return "fc"
    case 2: return "fcp"
    case 3: return "ap"
    case 4: return "app"
    default: return nil
    }
  }

  private static func sgwcmaidFS(_ value: Int?) -> String? {
    switch value {
    case 1, 5: return "sync"
    case 2: return "fsp"
    case 3: return "fsd"
    case 4: return "fsdp"
    default: return nil
    }
  }

  private static func canonicalFS(_ value: String?) -> String? {
    switch value?.lowercased() {
    case nil, "": nil
    case "s": "sync"
    case "fs+": "fsp"
    case "fdx": "fsd"
    case "fdx+": "fsdp"
    default: value?.lowercased()
    }
  }
}
