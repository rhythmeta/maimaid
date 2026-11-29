import CoreGraphics
import Foundation

extension ConstantTableExportCanvas {
    func typeBuckets() -> [ConstantTableExportBucket] {
        if document.settings.utageOnly {
            return [ConstantTableExportBucket(label: document.labels.utage, color: utage,
                                              count: document.entries.filter(\.isUtage).count)]
        }
        return [
            ConstantTableExportBucket(label: "DX", color: B50ExportPalette.newAccent,
                                      count: document.entries.filter { $0.type.lowercased() == "dx" }.count),
            ConstantTableExportBucket(label: "STANDARD", color: B50ExportPalette.oldAccent,
                                      count: document.entries.filter { $0.type.lowercased() != "dx" }.count)
        ]
    }

    mutating func drawDistribution(title: String, x positionX: CGFloat, width: CGFloat,
                                   buckets: [ConstantTableExportBucket]) {
        text(title, x: positionX, baseline: 188, size: 9, color: palette.secondary, weight: 600, maxWidth: width)
        let track = CGRect(x: positionX, y: 199, width: width, height: 7)
        roundedRect(track, color: palette.line, radius: 3.5)
        context.saveGState()
        context.addPath(CGPath(roundedRect: track, cornerWidth: 3.5, cornerHeight: 3.5, transform: nil))
        context.clip()
        var offset: CGFloat = 0
        for bucket in buckets {
            let part = document.entries.isEmpty ? 0 : CGFloat(bucket.count) / CGFloat(document.entries.count) * width
            if part > 0 {
                roundedRect(CGRect(x: positionX + offset, y: 199, width: part, height: 7), color: bucket.color)
                line(from: CGPoint(x: positionX + offset, y: 199), to: CGPoint(x: positionX + offset, y: 206),
                     color: palette.header, width: 0.7)
            }
            offset += part
        }
        context.restoreGState()
        var cursor = positionX
        var baseline: CGFloat = 222
        for bucket in buckets {
            let label = "\(bucket.label) · \(bucket.count)"
            let advance = measure(label, size: 8, weight: 500) + 19
            if cursor > positionX, cursor + advance > positionX + width {
                cursor = positionX
                baseline += 13
            }
            circle(x: cursor + 2, y: baseline - 3, radius: 2.2, color: bucket.color)
            text(label, x: cursor + 9, baseline: baseline, size: 8, color: palette.secondary, weight: 500)
            cursor += advance
        }
    }

    func comboBuckets() -> [ConstantTableExportBucket] {
        let values = [("AP+", "b88f4d"), ("AP", "d0b77e"), ("FC+", "75a18e"), ("FC", "a5bfab")]
        return values.map { label, color in
            ConstantTableExportBucket(label: label, color: B50ExportPalette.color(color),
                                      count: document.entries.filter {
                $0.achievement != nil && comboLabel($0.fc) == label
            }.count)
        }
    }

    func syncBuckets() -> [ConstantTableExportBucket] {
        let values = [("FDX+", "cb936e"), ("FDX", "c4a465"), ("FS+", "829fc0"), ("FS", "a8bace"), ("SYNC", "8a909b")]
        return values.map { label, color in
            ConstantTableExportBucket(label: label, color: B50ExportPalette.color(color),
                                      count: document.entries.filter {
                $0.achievement != nil && syncLabel($0.fs) == label
            }.count)
        }
    }

    func rankBuckets(_ entries: [ConstantTableEntry], includeUnplayed: Bool) -> [ConstantTableExportBucket] {
        var buckets = Best50ExportDistributionCalculator.rankOrder.enumerated().map { index, label in
            ConstantTableExportBucket(label: label, color: B50ExportPalette.rankColors[index], count: entries.filter {
                $0.achievement.map { RatingUtils.calculateRank(achievement: $0) } == label
            }.count)
        }
        if includeUnplayed {
            buckets.append(ConstantTableExportBucket(
                label: document.labels.unplayed, color: palette.subtle,
                count: entries.filter { $0.achievement == nil }.count
            ))
        }
        return buckets.filter { $0.count > 0 }
    }

    func syncLabel(_ value: String?) -> String? {
        guard let value else { return nil }
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }
        let normalized = ThemeUtils.normalizeFS(trimmed)
        return ["S", "SYNC"].contains(normalized) ? "SYNC" : normalized
    }

    func comboLabel(_ value: String?) -> String? {
        guard let value = ThemeUtils.canonicalFC(value) else { return nil }
        return ThemeUtils.normalizeFC(value)
    }

    mutating func drawVerticalRanks(_ entries: [ConstantTableEntry], top: CGFloat, height: CGFloat) {
        guard !entries.isEmpty else { return }
        let buckets = rankBuckets(entries, includeUnplayed: true)
        let barY = top + 100
        let barHeight = height - 112
        let lineHeight = barHeight / CGFloat(max(1, buckets.count))
        let alignToSegments = buckets.allSatisfy { CGFloat($0.count) / CGFloat(entries.count) * barHeight >= 10 }
        text("RANK", x: 58, baseline: top + 92, size: 6.5, color: palette.secondary, weight: 600, tracking: 1)
        let track = CGRect(x: 58, y: barY, width: 6, height: barHeight)
        roundedRect(track, color: palette.line, radius: 3)
        var offset: CGFloat = 0
        for (index, bucket) in buckets.enumerated() {
            let part = CGFloat(bucket.count) / CGFloat(entries.count) * barHeight
            context.saveGState()
            context.addPath(CGPath(roundedRect: track, cornerWidth: 3, cornerHeight: 3, transform: nil))
            context.clip()
            roundedRect(CGRect(x: 58, y: barY + offset, width: 6, height: part), color: bucket.color)
            line(from: CGPoint(x: 58, y: barY + offset), to: CGPoint(x: 64, y: barY + offset),
                 color: palette.background, width: 0.6)
            context.restoreGState()
            let size = min(8, lineHeight * 0.78)
            let baseline: CGFloat
            if alignToSegments {
                let ascent = max(inkBounds(bucket.label, size: size, weight: 500).maxY,
                                 inkBounds(String(bucket.count), size: size, weight: 650).maxY)
                baseline = barY + offset + ascent
            } else {
                baseline = barY + (CGFloat(index) + 0.5) * lineHeight + 2.7
            }
            text(bucket.label, x: 74, baseline: baseline, size: size,
                 color: palette.secondary, weight: 500, maxWidth: 59)
            text(String(bucket.count), x: 146, baseline: baseline, size: size,
                 color: palette.primary, weight: 650, alignment: .right)
            offset += part
        }
    }
}
