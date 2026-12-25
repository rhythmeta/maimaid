import Foundation
import Testing
@testable import maimaid

@MainActor
struct ChartFullscreenTests {
    @Test
    func mixedNotesSeekAndRewind() throws {
        let chart = try SimaiParser.parse("&title=test\n&inote_5=(120){4}1h[4:1],2/3b,A1,A2h[4:1],,\n", difficulty: 5)
        let progress = ChartProgress(notes: chart.notes)
        let release = try #require(chart.notes.first { $0.kind == .holdEnd }).timingMs
        #expect(progress.total == ChartProgressCounts(tap: 1, hold: 2, touch: 1, breaks: 1))
        #expect(progress.at(release) == ChartProgressCounts(tap: 1, hold: 1, breaks: 1))
        #expect(progress.at(release - 1).all == 0)
    }

    @Test
    func splitSlideHasOneHeadAndTwoPaths() throws {
        let chart = try SimaiParser.parse("&title=test\n&inote_5=(120){4}1-3[4:1]*-5[4:2],,,,\n", difficulty: 5)
        let progress = ChartProgress(notes: chart.notes)
        let head = try #require(chart.notes.first { $0.kind == .slide }).timingMs
        #expect(progress.at(head) == ChartProgressCounts(tap: 1))
        #expect(progress.total == ChartProgressCounts(tap: 1, slide: 2))
        #expect(progress.at(.greatestFiniteMagnitude) == progress.total)
    }

    @Test
    func ratesMatchAndroid() {
        let empty = ChartProgressCounts()
        let total = ChartProgressCounts(tap: 1, breaks: 1)
        #expect(empty.finale(total) == "0%")
        #expect(empty.deluxe(empty) == "0%")
        #expect(total.finale(total) == "103.33%")
        #expect(total.deluxe(total) == "101.0000%")
        #expect(ChartProgressCounts(tap: 1).deluxe(total) == "16.6666%")
        #expect(ChartProgressCounts(tap: 1).finale(ChartProgressCounts(tap: 200)) == "0.50%")
    }

    @Test(arguments: [false, true])
    func layoutAvoidsCutoutAndDisc(reversed: Bool) {
        let layout = ChartFullscreenLayout(size: CGSize(width: 400, height: 900), top: 60, bottom: 20,
                                           left: 0, right: 0, reversed: reversed)
        #expect(layout.rotation == (reversed ? -90 : 90))
        #expect(layout.side == 400)
        #expect(layout.leading == (reversed ? 32 : 72))
        let distance = layout.width / 2 - layout.trailing - layout.laneWidth(bottom: 54)
        #expect(abs(hypot(distance, 146) - 204) < 0.001)
    }

    @Test
    func nativeLandscapeIsNotRotatedAgain() {
        let layout = ChartFullscreenLayout(size: CGSize(width: 1024, height: 768), top: 0, bottom: 0,
                                           left: 0, right: 0, reversed: false)
        #expect(layout.rotation == 0)
        #expect(layout.side == 614.4)
    }

    @Test
    func scrubbingPreservesPauseAndStopsOnBackground() {
        let controller = ChartPlaybackController(durationMs: 1000, engine: ChartAudioEngine())
        controller.beginScrub()
        controller.scrub(to: 1100)
        controller.endScrub()
        #expect(!controller.isPlaying)
        #expect(controller.positionMs == 1000)
        controller.play()
        controller.beginScrub()
        controller.scrub(to: 400)
        controller.endScrub()
        #expect(controller.isPlaying)
        controller.beginScrub()
        controller.handleBackground()
        controller.endScrub()
        #expect(!controller.isPlaying && !controller.isScrubbing)
    }

    @Test
    func settingsMigrateAndRoundTrip() throws {
        var original = ChartPreviewSettings.default
        original.musicVolume = 0.25
        let legacy = try JSONEncoder().encode(original)
        var decoded = try JSONDecoder().decode(ChartPreviewSettings.self, from: legacy)
        #expect(!decoded.disableFullscreenGestures)
        decoded.disableFullscreenGestures = true
        let saved = try JSONEncoder().encode(decoded)
        let restored = try JSONDecoder().decode(ChartPreviewSettings.self, from: saved)
        #expect(restored.musicVolume == 0.25 && restored.disableFullscreenGestures)
    }
}
