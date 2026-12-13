import Foundation
import Testing
@testable import maimaid

@MainActor
struct OtogameSheetMatcherTests {
    private func song(_ id: String, _ title: String) -> Song {
        Song(songIdentifier: id, category: "maimai", title: title, artist: "", imageName: "",
             sortOrder: 0, isNew: false, isLocked: false)
    }

    private func sheet(_ id: String, _ type: String, _ difficulty: String) -> Sheet {
        let chart = Sheet(songIdentifier: id, type: type, difficulty: difficulty, level: "14")
        chart.regionJp = true
        return chart
    }

    @Test func ratingRequiresOneEligibleChartAfterNormalization() throws {
        let songs = [song("a", "Ａ!"), song("b", "a")]
        let target = sheet("a", "std", "Master")
        let other = sheet("b", "standard", "master")
        other.regionJp = false
        let charts = [target, other, sheet("a", "dx", "master"), sheet("b", "std", "expert")]
        let entry = try JSONDecoder().decode(OtogameRatingEntry.self, from: Data("""
        {"music":{"name":"A"},"level_info":{"difficulty":3,"level":22},"achievement":1000000,"combo_status":0}
        """.utf8))
        let matcher = OtogameSheetMatcher(songs: songs, sheets: charts)
        #expect(matcher.match(entry) === target)

        other.regionJp = true
        let ambiguous = OtogameSheetMatcher(songs: songs, sheets: charts)
        #expect(ambiguous.match(entry) == nil)
    }

    @Test func utageUsesRelatedTitleAndKanji() throws {
        let related = song("a", "Song!")
        let cooperative = sheet("a", "utage", "【協】")
        let endurance = sheet("a", "utage", "【耐】")
        cooperative.song = related
        endurance.song = related
        let matcher = OtogameSheetMatcher(songs: [], sheets: [cooperative, endurance])
        let log = try JSONDecoder().decode(OtogamePlaylog.self, from: Data("""
        {"music":{"name":"[協]Ｓｏｎｇ","utage_kanji_name":"協"},"difficulty":10}
        """.utf8))
        #expect(matcher.match(log) === cooperative)
    }

    @Test func batch() throws {
        let songs = (0..<2000).map { song(String($0), "テスト Song! \($0)") }
        let charts = songs.flatMap { song in
            ["basic", "advanced", "expert", "master"].map { sheet(song.songIdentifier, "dx", $0) }
        }
        let logs = try (0..<200).map { index in
            try JSONDecoder().decode(OtogamePlaylog.self, from: Data("""
            {"music":{"name":"テスト Song \(index * 9)","is_deluxe":true},"difficulty":3}
            """.utf8))
        }
        for _ in 0..<3 {
            let start = ContinuousClock.now
            let matcher = OtogameSheetMatcher(songs: songs, sheets: charts)
            let results = logs.compactMap { matcher.match($0)?.songIdentifier }
            print("MATCHTIME", start.duration(to: .now))
            #expect(results == (0..<200).map { String($0 * 9) })
        }
    }
}
