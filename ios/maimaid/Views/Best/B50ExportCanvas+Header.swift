import Foundation
import CoreGraphics

extension B50ExportCanvas {
    mutating func drawHeader() {
        drawHeaderBackground()
        drawHeaderPlayer()
        drawHeaderSummary()
        let distributions = Best50ExportDistributionCalculator.calculate(document.entries)
        let center = document.filterSummary.map { (165 + $0.top) / 2 }
        drawDistribution(distributions.ranks, title: document.labels.ranks, x: 558, stars: false, centerY: center)
        drawDistribution(distributions.dxStars, title: document.labels.stars, x: 1001, stars: true, centerY: center)
    }

    private mutating func drawHeaderBackground() {
        let width = B50ExportLayout.width
        let height = document.filterSummary?.backgroundBottom ?? B50ExportLayout.headerHeight
        let headerRect = CGRect(x: 0, y: 0, width: width, height: height)
        context.saveGState()
        context.clip(to: headerRect)
        if let gradient = CGGradient(colorsSpace: B50ExportPalette.colorSpace, colors: [
            B50ExportPalette.color(palette.dark ? "252b33" : "e8e8e8"), palette.header
        ] as CFArray, locations: nil) {
            let center = CGPoint(x: width * 0.83, y: B50ExportLayout.headerHeight * 0.55)
            context.drawRadialGradient(gradient, startCenter: center, startRadius: 0,
                                       endCenter: center, endRadius: width * 0.7,
                                       options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
        }
        context.restoreGState()

        context.saveGState()
        context.clip(to: headerRect)
        let count = document.entries.count.formatted(.number.precision(.integerLength(2)).grouping(.never))
        text(count, x: width - 73, baseline: 198, size: 218, color: alpha(palette.accent, 0.055),
             weight: 800, alignment: .right, tracking: -18)
        context.restoreGState()
    }

    func drawHeaderRings() {
        // These rings extend past the annotation, behind the first score section.
        for (radius, opacity): (CGFloat, CGFloat) in [(259, 0.25), (298, 0.16), (344, 0.1)] {
            context.setStrokeColor(alpha(palette.accent, opacity))
            context.setLineWidth(0.8)
            context.strokeEllipse(in: CGRect(x: B50ExportLayout.width - 165 - radius, y: 105 - radius,
                                            width: radius * 2, height: radius * 2))
        }
    }

    private mutating func drawHeaderPlayer() {
        let width = B50ExportLayout.width
        text("DX RATING", x: width - 49, baseline: 58, size: 12, color: palette.accent,
             weight: 600, alignment: .right, tracking: 2.5)
        drawHeaderAvatar()
        text(document.labels.player, x: 126, baseline: 86, size: 29, color: palette.primary,
             weight: 700, maxWidth: 430)
        text(document.labels.version, x: 126, baseline: 108, size: 11, color: palette.secondary,
             weight: 500, maxWidth: 540)
        text(String(document.totalRating), x: width - 42, baseline: 145, size: 94, color: palette.primary,
             weight: 800, alignment: .right, tracking: -5, gradient: palette.ratingColors(document.totalRating))
        line(from: CGPoint(x: 44, y: 165), to: CGPoint(x: width - 44, y: 165), color: alpha(palette.accent, 0.17))
    }

    private func drawHeaderAvatar() {
        let avatarRect = CGRect(x: 44, y: 54, width: 64, height: 64)
        roundedRect(avatarRect, color: alpha(palette.accent, 0.094), radius: 20)
        if let avatar = images.avatar {
            drawImage(avatar, in: avatarRect, radius: 20)
        } else {
            circle(x: 76, y: 78, radius: 7, color: palette.accent)
            context.setFillColor(palette.accent)
            context.beginPath()
            context.move(to: CGPoint(x: 60, y: 102))
            context.addCurve(
                to: CGPoint(x: 92, y: 102), control1: CGPoint(x: 60, y: 86), control2: CGPoint(x: 92, y: 86)
            )
            context.closePath()
            context.fillPath()
        }
    }

    private mutating func drawHeaderSummary() {
        let newRating = String(document.b15.reduce(0) { $0 + $1.rating })
        let oldRating = String(document.b35.reduce(0) { $0 + $1.rating })
        let summary = "B\(document.b15.count) \(newRating) B\(document.b35.count) \(oldRating)"
        let bounds = inkBounds(summary, size: 20, weight: 700)
        let baseline = document.filterSummary.map { (165 + $0.top) / 2 + bounds.midY } ?? 199
        let center = baseline - bounds.midY
        circle(x: 49, y: center, radius: 3.5, color: B50ExportPalette.newAccent)
        text("B\(document.b15.count)", x: 62, baseline: baseline, size: 20,
             color: B50ExportPalette.newAccent, weight: 700)
        text(newRating, x: 120, baseline: baseline, size: 20, color: palette.primary, weight: 700, tracking: -0.5)
        let dividerTop = document.filterSummary == nil ? 184 : center - 10.5
        line(from: CGPoint(x: 234, y: dividerTop), to: CGPoint(x: 234, y: dividerTop + 21),
             color: alpha(palette.accent, 0.17))
        circle(x: 263, y: center, radius: 3.5, color: B50ExportPalette.oldAccent)
        text("B\(document.b35.count)", x: 276, baseline: baseline, size: 20,
             color: B50ExportPalette.oldAccent, weight: 700)
        text(oldRating, x: 336, baseline: baseline, size: 20, color: palette.primary, weight: 700, tracking: -0.5)
    }

    mutating func drawFooter(top: CGFloat) {
        let right = B50ExportLayout.width - 44
        line(from: CGPoint(x: 44, y: top), to: CGPoint(x: right, y: top), color: palette.line)
        text("made with maimaid", x: 44, baseline: top + 35, size: 12, color: palette.accent,
             weight: 600, tracking: 0.3)
        text("DESIGNED BY SHIKOCHIN", x: 44, baseline: top + 53, size: 7.5, color: palette.secondary,
             weight: 500, tracking: 2)
        text(document.labels.version, x: right, baseline: top + 34, size: 9, color: palette.secondary,
             alignment: .right, maxWidth: 700)
        let format = Date.VerbatimFormatStyle(
            format: "\(year: .defaultDigits).\(month: .twoDigits).\(day: .twoDigits)",
            timeZone: .current, calendar: Calendar(identifier: .gregorian)
        )
        text(document.date.formatted(format), x: right, baseline: top + 52, size: 8, color: palette.subtle,
             alignment: .right, tracking: 0.8)
    }
}
