import Foundation
import CoreGraphics

extension B50ExportCanvas {
    mutating func drawSongCard(_ entry: RatingUtils.RatingEntry, left: CGFloat, top: CGFloat) {
        drawSongCardBody(entry, left: left, top: top)
        drawSongCardBadges(entry, left: left, top: top)
    }

    private mutating func drawSongCardBody(_ entry: RatingUtils.RatingEntry, left: CGFloat, top: CGFloat) {
        let difficulty = B50ExportPalette.difficulty(entry.diff)
        let cardRect = CGRect(x: left, y: top, width: B50ExportLayout.cardWidth, height: B50ExportLayout.cardHeight)
        roundedRect(cardRect, color: palette.card, radius: 12)
        context.setLineWidth(0.8)
        context.setStrokeColor(palette.line)
        context.addPath(CGPath(roundedRect: cardRect, cornerWidth: 12, cornerHeight: 12, transform: nil))
        context.strokePath()
        roundedRect(CGRect(x: left, y: top + 14, width: 3, height: B50ExportLayout.jacketSize),
                    color: difficulty, radius: 1.5)
        drawJacket(entry, left: left + 11, top: top + 14)
        let textLeft = left + 102
        text(entry.songTitle, x: textLeft, baseline: top + 24, size: 12, color: palette.primary,
             weight: 650, maxWidth: B50ExportLayout.cardWidth - 112)
        text(number(entry.achievement, decimals: 4) + "%", x: textLeft, baseline: top + 49,
             size: 20, color: palette.primary, weight: 750, tracking: -0.65)
        let levelWidth = badge(number(entry.level, decimals: 1), x: textLeft, baseline: top + 70,
                               foreground: difficulty, background: alpha(difficulty, 0.106))
        let centerY = top + 67
        let arrowBounds = inkBounds("→", size: 13, weight: 800)
        text("→", x: textLeft + levelWidth + 7, baseline: centerY + arrowBounds.midY,
             size: 13, color: palette.primary, weight: 800)
        let rating = String(entry.rating)
        let ratingBounds = inkBounds(rating, size: 14, weight: 750)
        // Align the visible digits, including their ascenders, to the badge's visual center.
        text(rating, x: textLeft + levelWidth + 24, baseline: centerY + ratingBounds.midY,
             size: 14, color: palette.primary, weight: 750)
    }

    private mutating func drawSongCardBadges(_ entry: RatingUtils.RatingEntry, left: CGFloat, top: CGFloat) {
        var badgeLeft = left + 102
        if let fc = entry.fc?.trimmingCharacters(in: .whitespacesAndNewlines), !fc.isEmpty {
            let display = ThemeUtils.normalizeFC(fc)
            let isAp = display.hasPrefix("AP")
            badgeLeft += badge(display, x: badgeLeft, baseline: top + 90,
                               foreground: B50ExportPalette.color(isAp ? "bf9b58" : "79a57b"),
                               background: alpha(B50ExportPalette.color(isAp ? "c3a366" : "7caa7e"), 0.094)) + 4
        }
        if let fs = entry.fs?.trimmingCharacters(in: .whitespacesAndNewlines), !fs.isEmpty {
            let status = ThemeUtils.normalizeFS(fs)
            let display = status == "S" ? "SYNC" : status
            let isFdx = display.hasPrefix("FDX")
            let color = isFdx ? (palette.dark ? "e8a957" : "c6802e") : "879fbd"
            badgeLeft += badge(display, x: badgeLeft, baseline: top + 90, foreground: B50ExportPalette.color(color),
                               background: alpha(B50ExportPalette.color(isFdx ? "d99236" : "8ba7c3"),
                                                 isFdx ? 0.122 : 0.102)) + 4
        }
        let hasDx = entry.dxScore > 0 && entry.maxDxScore > 0
        if hasDx {
            let stars = DXScoreStars.count(score: entry.dxScore, maximum: entry.maxDxScore)
            if stars > 0 {
                let tint = B50ExportPalette.color(ThemeUtils.dxStarBadgeHex(stars, highContrastOnLight: !palette.dark))
                badgeLeft += badge("\(stars) ★", x: badgeLeft, baseline: top + 90,
                                   foreground: tint, background: alpha(tint, 0.11)) + 7
            }
        }
        let dxText: String
        if hasDx {
            dxText = "\(entry.dxScore) / \(entry.maxDxScore)"
        } else {
            let maximum = entry.maxDxScore > 0 ? String(entry.maxDxScore) : "—"
            dxText = "— / \(maximum)"
        }
        let dxWidth = measure(dxText, size: 8)
        let remaining = left + B50ExportLayout.cardWidth - 10 - badgeLeft
        let size = dxWidth > remaining ? max(6, 8 * remaining / dxWidth) : 8
        text(dxText, x: badgeLeft, baseline: top + 90, size: size, color: palette.secondary, maxWidth: remaining)
    }

    mutating func badge(
        _ value: String, x positionX: CGFloat, baseline: CGFloat, foreground: CGColor, background: CGColor
    ) -> CGFloat {
        let width = measure(value, size: 8, weight: 700) + 10
        roundedRect(CGRect(x: positionX, y: baseline - 10, width: width, height: 14), color: background, radius: 3)
        text(value, x: positionX + 5, baseline: baseline, size: 8, color: foreground, weight: 700)
        return width
    }

    mutating func drawJacket(_ entry: RatingUtils.RatingEntry, left: CGFloat, top: CGFloat) {
        let side = B50ExportLayout.jacketSize
        let rect = CGRect(x: left, y: top, width: side, height: side)
        context.saveGState()
        context.addPath(CGPath(roundedRect: rect, cornerWidth: 7, cornerHeight: 7, transform: nil))
        context.clip()
        if let name = entry.imageName, let image = images.covers[name] {
            drawImage(image, in: rect, radius: 7)
        } else {
            roundedRect(rect, color: palette.wash)
            text("♪", x: left + side / 2, baseline: top + 49, size: 26, color: palette.subtle, alignment: .center)
        }
        roundedRect(CGRect(x: left, y: top + side - 20, width: side, height: 20),
                    color: alpha(B50ExportPalette.color("222222"), 0.83))
        text(RatingUtils.calculateRank(achievement: entry.achievement), x: left + side / 2, baseline: top + side - 6,
             size: 12, color: B50ExportPalette.color(entry.achievement >= 100 ? "f3ddb0" : "f3e8cf"),
             weight: 800, alignment: .center, tracking: 0.7)
        context.restoreGState()
        let overlay = alpha(B50ExportPalette.color("222222"), 0.9)
        if entry.songId > 0 {
            let id = String(entry.songId)
            let width = measure(id, size: 8, weight: 650) + 9
            roundedRect(CGRect(x: left + 4, y: top + 4, width: width, height: 16), color: overlay, radius: 4)
            text(id, x: left + 4 + width / 2, baseline: top + 15, size: 8, color: B50ExportPalette.color("ffffff"),
                 weight: 650, alignment: .center)
        }
        let type = entry.type.lowercased() == "dx" ? "DX" : "STD"
        let typeWidth: CGFloat = type == "DX" ? 20 : 24
        roundedRect(CGRect(x: left + side - typeWidth - 4, y: top + 4, width: typeWidth, height: 16),
                    color: overlay, radius: 4)
        text(type, x: left + side - typeWidth / 2 - 4, baseline: top + 15, size: 7.5,
             color: B50ExportPalette.color(type == "DX" ? "f3d298" : "b6d3e1"), weight: 800, alignment: .center)
    }
}
