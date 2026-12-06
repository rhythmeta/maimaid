import SwiftUI

extension RatingUtils {
    nonisolated static func colorForRank(_ rank: String) -> Color {
        colorForRank(rank, highContrastOnLight: false)
    }

    nonisolated static func colorForRank(_ rank: String, highContrastOnLight: Bool) -> Color {
        switch rank {
        case "SSS+", "SSS":
            return highContrastOnLight
                ? Color(red: 0.55, green: 0.33, blue: 0.0)
                : Color(red: 1.0, green: 0.85, blue: 0.0)
        case "SS+", "SS":
            return highContrastOnLight
                ? Color(red: 0.59, green: 0.31, blue: 0.0)
                : Color(red: 1.0, green: 0.75, blue: 0.0)
        case "S+", "S":
            return highContrastOnLight
                ? Color(red: 0.63, green: 0.27, blue: 0.0)
                : Color(red: 1.0, green: 0.6, blue: 0.0)
        case "AAA":
            return highContrastOnLight
                ? Color(red: 0.44, green: 0.20, blue: 0.68)
                : Color(red: 0.8, green: 0.6, blue: 1.0)
        case "AA":
            return highContrastOnLight
                ? Color(red: 0.13, green: 0.36, blue: 0.62)
                : Color(red: 0.6, green: 0.8, blue: 1.0)
        case "A":
            return highContrastOnLight
                ? Color(red: 0.10, green: 0.41, blue: 0.22)
                : Color(red: 0.5, green: 0.9, blue: 0.5)
        default:
            return .secondary
        }
    }
}
