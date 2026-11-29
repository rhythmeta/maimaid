import CoreGraphics

extension ConstantTableExportCanvas {
    mutating func drawSection(_ section: ConstantTableSection, top: CGFloat) {
        let includesScores = document.settings.includeScores
        let height = ConstantTableExportLayout.sectionHeight(
            count: section.entries.count, includesScores: includesScores
        )
        line(from: CGPoint(x: 44, y: top), to: CGPoint(x: 1416, y: top), color: palette.line, width: 0.8)
        roundedRect(CGRect(x: 44, y: top + 23, width: 3, height: 36), color: chartAccent, radius: 1.5)
        text(section.levelLabel, x: 57, baseline: top + 53, size: 35,
             color: palette.primary, weight: 750, tracking: -1.4)
        text(document.labels.sectionCount(section.entries.count), x: 58, baseline: top + 76, size: 10,
             color: palette.secondary, maxWidth: 100)
        if includesScores { drawVerticalRanks(section.entries, top: top, height: height) }
        let rowHeight = ConstantTableExportLayout.rowHeight(includesScores: includesScores)
        for (index, entry) in section.entries.enumerated() {
            drawCell(entry, x: 172 + CGFloat(index % 12) * 104.5,
                     y: top + 22 + CGFloat(index / 12) * rowHeight)
        }
    }

    private mutating func drawCell(_ entry: ConstantTableEntry, x positionX: CGFloat, y positionY: CGFloat) {
        let destination = CGRect(x: positionX, y: positionY, width: 94, height: 94)
        roundedRect(destination, color: palette.wash, radius: 6)
        if let image = images.covers[entry.imageName] {
            drawImage(image, in: destination, radius: 6)
        } else {
            text("♪", x: positionX + 47, baseline: positionY + 58, size: 25,
                 color: palette.subtle, alignment: .center)
        }
        if entry.isUtage {
            context.setStrokeColor(utage)
            context.setLineWidth(1.5)
            context.addPath(CGPath(roundedRect: destination.insetBy(dx: 0.75, dy: 0.75),
                                   cornerWidth: 6, cornerHeight: 6, transform: nil))
            context.strokePath()
        }
        // Unplayed artwork remains entirely visible; only real scores receive a rank strip.
        if document.settings.includeScores, let achievement = entry.achievement {
            context.saveGState()
            context.addPath(CGPath(roundedRect: destination, cornerWidth: 6, cornerHeight: 6, transform: nil))
            context.clip()
            roundedRect(CGRect(x: positionX, y: positionY + 75, width: 94, height: 19),
                        color: alpha(B50ExportPalette.color("17191d"), 0.84))
            text(RatingUtils.calculateRank(achievement: achievement), x: positionX + 47,
                 baseline: positionY + 88.5, size: 12, color: B50ExportPalette.color("f3ddb0"),
                 weight: 800, alignment: .center, tracking: 0.5)
            context.restoreGState()
        }
        drawChartType(entry, x: positionX, y: positionY)
        text(entry.songTitle, x: positionX, baseline: positionY + 110, size: 10.2,
             color: palette.primary, weight: 600, maxWidth: 94)
        guard document.settings.includeScores else { return }
        drawScore(entry, x: positionX, y: positionY)
    }

    private mutating func drawChartType(_ entry: ConstantTableEntry, x positionX: CGFloat, y positionY: CGFloat) {
        let isDx = entry.type.lowercased() == "dx"
        let label = entry.isUtage ? entry.utageKind : (isDx ? "DX" : "STD")
        let bounds = inkBounds(label, size: 7.4, weight: 800)
        let width = bounds.width + 10
        let left = positionX + 90 - width
        let top = positionY + 4
        roundedRect(CGRect(x: left, y: top, width: width, height: bounds.height + 6),
                    color: alpha(B50ExportPalette.color(entry.isUtage ? "351f2b" : "17191d"),
                                 entry.isUtage ? 0.91 : 0.86), radius: 3)
        text(label, x: left + 5 - bounds.minX, baseline: top + 3 + bounds.maxY, size: 7.4,
             color: B50ExportPalette.color(entry.isUtage ? "f7c0dc" : (isDx ? "f3d298" : "b6d3e1")),
             weight: 800)
    }

    private mutating func drawScore(_ entry: ConstantTableEntry, x positionX: CGFloat, y positionY: CGFloat) {
        if let achievement = entry.achievement {
            let value = number(achievement, decimals: 4)
            text(value, x: positionX, baseline: positionY + 129, size: 13.3,
                 color: palette.primary, weight: 750, tracking: -0.35)
            let advance = measure(value, size: 13.3, weight: 750, tracking: -0.35)
            text("%", x: positionX + advance, baseline: positionY + 129, size: 8.5,
                 color: palette.secondary, weight: 500)
        } else {
            text(document.labels.unplayed, x: positionX, baseline: positionY + 129, size: 11,
                 color: palette.subtle, weight: 500, maxWidth: 94)
        }
        guard entry.achievement != nil else { return }
        var badgeX = positionX
        if let label = comboLabel(entry.fc) {
            badgeX += badge(label, x: badgeX, baseline: positionY + 145,
                            color: label.hasPrefix("AP") ? B50ExportPalette.color("bf9b58") : green) + 4
        }
        if let label = syncLabel(entry.fs) {
            let color = label.hasPrefix("FDX") ? B50ExportPalette.color(palette.dark ? "e8a957" : "c6802e")
                : B50ExportPalette.color("879fbd")
            _ = badge(label, x: badgeX, baseline: positionY + 145, color: color)
        }
    }

    private mutating func badge(_ label: String, x positionX: CGFloat, baseline: CGFloat, color: CGColor) -> CGFloat {
        let width = measure(label, size: 8, weight: 700) + 9
        roundedRect(CGRect(x: positionX, y: baseline - 10, width: width, height: 14),
                    color: alpha(color, 0.1), radius: 3)
        text(label, x: positionX + 4.5, baseline: baseline, size: 8, color: color, weight: 700)
        return width
    }
}
