import CoreGraphics
import Foundation
import SwiftUI

/// Guide-arrow templates and slide path geometry for every shape `SlideGeometry.detectSlideShape`
/// can emit.
///
/// Frame geometry (`radius`, `centerX`, `centerY`, `mirrorMode`) is passed explicitly because the
/// geometry is cached on the `SlideSegment`, not owned by the painter. All lengths are in canvas
/// points; all angles are radians in canvas space (Y down).
nonisolated final class SlideBars {
    /// Step-table value at `progress`, i.e. how many arrows are already gone.
    ///
    /// Mirrors the `floor(progress * (steps.size - 1))` indexing of `SlidePainter.getHiddenCount`:
    /// the table spans the whole slide, so its last entry is reached only at `progress == 1`.
    static func chunkyStep(shape: String, progress: Double) -> Int {
        guard let steps = SlideGeometry.stepMap[shape], steps.count >= 2 else { return 0 }
        return steps[stepIndex(progress, count: steps.count)]
    }

    /// Number of template arrows a segment already hides at `progress`.
    ///
    /// Wi-Fi fans hide one extra chevron as soon as the slide starts (`step + 1`), because the fan
    /// originates at the start button; every other shape hides whole arrow batches.
    static func hiddenCount(segment: SlideSegment, progress: Double) -> Int {
        guard let shape = detectShape(for: segment) else { return 0 }
        let hidden = chunkyStep(shape: shape.shape, progress: progress)
        if segment.type == .wifi && progress > 0 { return hidden + 1 }
        return hidden
    }

    // MARK: - Guide chain

    /// Transforms a shape template into canvas space: horizontal mirror, start-button rotation,
    /// viewport mirror. Cached on the segment and invalidated by radius or mirror-mode changes.
    ///
    /// Ported from `SlidePainter.getBarChain`. The template is authored against button 1, so the
    /// start rotation is `(startPos - 1) * π/4`; a mirrored template lands its base on button 8 and
    /// therefore skips that extra 45°.
    ///
    /// - Returns: `nil` when the segment has no shape template.
    static func barChain(segment: SlideSegment, radius: Float, centerX: Float, centerY: Float,
                         mirrorMode: MirrorMode) -> [SlideChainPoint]? {
        guard let shape = detectShape(for: segment),
              let bars = shapes[shape.shape],
              let firstBar = bars.first,
              let lastBar = bars.last
        else { return nil }

        if let cached = segment.cachedChain,
           segment.cachedChainRadius == radius,
           segment.cachedChainMirror == mirrorMode {
            return cached
        }

        let startRotation = Double(segment.startPos - (shape.mirror ? 0 : 1)) * Double.pi / 4
        let cosR = cos(startRotation)
        let sinR = sin(startRotation)
        let radiusValue = Double(radius)
        let centerXValue = Double(centerX)
        let centerYValue = Double(centerY)
        // Viewport mirroring flips the already rotated template, so it is applied after the
        // rotation as a sign on each axis.
        let sx = mirrorMode == .horizontal || mirrorMode == .rotate180 ? -1.0 : 1.0
        let sy = mirrorMode == .vertical || mirrorMode == .rotate180 ? -1.0 : 1.0

        let isCircle = shape.shape.hasPrefix("circle")
        let isLine = shape.shape.hasPrefix("line")

        // Line templates are re-projected onto the first→last segment below, so their endpoints in
        // template space are needed up front.
        let firstX = shape.mirror ? -firstBar.x : firstBar.x
        let firstY = firstBar.y
        let lastX = shape.mirror ? -lastBar.x : lastBar.x
        let lineDx = lastX - firstX
        let lineDy = lastBar.y - firstY
        let lineLen2Raw = lineDx * lineDx + lineDy * lineDy
        let lineLen2 = lineLen2Raw != 0 ? lineLen2Raw : 1.0

        var chain: [SlideChainPoint] = []
        chain.reserveCapacity(bars.count)
        for bar in bars {
            var bx = shape.mirror ? -bar.x : bar.x
            var by = bar.y
            if isCircle {
                // Circle templates snap onto a π/32 grid at unit radius so the closing seam and the
                // repeated arcs of `circle2...8` land exactly on the same points as `circle1`.
                let angle = atan2(by, bx)
                let snapped = Double(roundedToInt(angle * 32.0 / Double.pi)) * (Double.pi / 32.0)
                bx = cos(snapped)
                by = sin(snapped)
            } else if isLine {
                // Hand-authored line arrows drift sideways; projecting them onto the chord removes
                // the drift while keeping the spacing along the line.
                let t = ((bx - firstX) * lineDx + (by - firstY) * lineDy) / lineLen2
                bx = firstX + t * lineDx
                by = firstY + t * lineDy
            }
            // A mirrored template reflects the baked tangent angle as π - θ before the start
            // rotation, then the viewport mirror is applied to the final direction.
            let baked = (shape.mirror ? Double.pi - bar.r : bar.r) + startRotation
            chain.append(SlideChainPoint(
                x: centerXValue + sx * radiusValue * (bx * cosR - by * sinR),
                y: centerYValue + sy * radiusValue * (bx * sinR + by * cosR),
                angle: atan2(sy * sin(baked), sx * cos(baked))
            ))
        }

        let isCup = segment.type == .spiralClockwise
            || segment.type == .spiralCounterClockwise
            || segment.type == .spiralClockwiseDouble
            || segment.type == .spiralCounterClockwiseDouble
        if (isCup || isCircle) && chain.count >= 2 {
            // Cup spirals and arc shapes are large-curvature polylines; their template angles would
            // show visible kinks, so the tangents are smoothed along the bisector.
            applyGameArrowAngles(&chain)
        }

        segment.cachedChain = chain
        segment.cachedChainRadius = radius
        segment.cachedChainMirror = mirrorMode
        return chain
    }

    /// Replaces the template angles by the direction of the polyline itself, blended along the
    /// bisector. Ported from `SlidePainter.applyGameArrowAngles`; the sequential
    /// `chain[index - 1].angle` read is intentional (each angle blends with the already smoothed
    /// previous one).
    private static func applyGameArrowAngles(_ chain: inout [SlideChainPoint]) {
        let count = chain.count
        var segmentAngles = [Double](repeating: 0, count: count)
        for index in 0..<(count - 1) {
            segmentAngles[index] = atan2(chain[index + 1].y - chain[index].y,
                                         chain[index + 1].x - chain[index].x)
        }
        segmentAngles[count - 1] = segmentAngles[count - 2]
        chain[0].angle = segmentAngles[0]
        for index in 1..<(count - 1) {
            chain[index].angle = lerpAngle(chain[index - 1].angle, segmentAngles[index], 0.5)
        }
        chain[count - 1].angle = segmentAngles[count - 1]
    }

    // MARK: - Arc length lookup tables

    /// Total polyline length of a segment, cached on the segment (radius and mirror invalidate).
    static func segmentLength(segment: SlideSegment, radius: Float, centerX: Float, centerY: Float,
                              mirrorMode: MirrorMode) -> Double {
        if let cached = segment.cachedLength,
           segment.cachedRadius == radius,
           segment.cachedMirrorMode == mirrorMode {
            return cached
        }
        let lut = segmentLut(segment: segment, radius: radius, centerX: centerX, centerY: centerY,
                             mirrorMode: mirrorMode)
        return lut.last?.s ?? 0
    }

    /// Builds the 65-point arc length table (64 samples) that the track renderer walks to give a
    /// slide its timing-proportional draw progress.
    static func segmentLut(segment: SlideSegment, radius: Float, centerX: Float, centerY: Float,
                           mirrorMode: MirrorMode) -> [ArcLutPoint] {
        if let cached = segment.cachedLut,
           segment.cachedRadius == radius,
           segment.cachedMirrorMode == mirrorMode {
            return cached
        }
        let samples = 64
        var lut: [ArcLutPoint] = []
        lut.reserveCapacity(samples + 1)
        let p0 = pointOnSegment(segment: segment, t: 0, radius: radius, centerX: centerX,
                                centerY: centerY, mirrorMode: mirrorMode)
        let p1 = pointOnSegment(segment: segment, t: 1.0 / Double(samples), radius: radius,
                                centerX: centerX, centerY: centerY, mirrorMode: mirrorMode)
        lut.append(ArcLutPoint(x: p0.x, y: p0.y, angle: atan2(p1.y - p0.y, p1.x - p0.x), s: 0))
        var previous = p0
        var accumulated = 0.0
        for index in 1...samples {
            // Reuse the first sample: it was already computed for the initial tangent.
            let current = index == 1
                ? p1
                : pointOnSegment(segment: segment, t: Double(index) / Double(samples), radius: radius,
                                 centerX: centerX, centerY: centerY, mirrorMode: mirrorMode)
            let dx = current.x - previous.x
            let dy = current.y - previous.y
            accumulated += hypot(dx, dy)
            lut.append(ArcLutPoint(x: current.x, y: current.y, angle: atan2(dy, dx), s: accumulated))
            previous = current
        }
        segment.cachedLut = lut
        segment.cachedLength = lut[lut.count - 1].s
        segment.cachedRadius = radius
        segment.cachedMirrorMode = mirrorMode
        return lut
    }

    /// Looks up the table point at arc length `s`. The angle of the later sample is used, exactly as
    /// in the reference (`b.angle`), so the star head leads its quadrant.
    static func sampleArcLut(_ lut: [ArcLutPoint], s: Double) -> SlideChainPoint {
        // The reference assumes a non-empty table (`lut.first()`); the fallback keeps the helper
        // total without changing any in-range result.
        guard let first = lut.first, let last = lut.last else {
            return SlideChainPoint(x: 0, y: 0, angle: 0)
        }
        if s <= 0 { return SlideChainPoint(x: first.x, y: first.y, angle: first.angle) }
        if s >= last.s { return SlideChainPoint(x: last.x, y: last.y, angle: last.angle) }
        var lo = 0
        var hi = lut.count - 1
        while hi - lo > 1 {
            let mid = (lo + hi) / 2
            if lut[mid].s <= s { lo = mid } else { hi = mid }
        }
        let a = lut[lo]
        let b = lut[hi]
        let span = b.s - a.s
        let u = span > 0 ? (s - a.s) / span : 0
        return SlideChainPoint(x: a.x + (b.x - a.x) * u, y: a.y + (b.y - a.y) * u, angle: b.angle)
    }

    /// Point at normalized distance `t` along a segment: the guide chain with the two judgment-ring
    /// anchors prepended/appended, or the straight start→end chord when the shape has no chain.
    ///
    /// Ported from `SlidePainter.getPointOnSegment`; this is the path the arc length table samples.
    static func pointOnSegment(segment: SlideSegment, t: Double, radius: Float, centerX: Float,
                               centerY: Float, mirrorMode: MirrorMode) -> ChartPoint {
        let start = ringPosition(segment.startPos, radius: radius, centerX: centerX,
                                 centerY: centerY, mirrorMode: mirrorMode)
        let end = ringPosition(segment.endPos, radius: radius, centerX: centerX,
                               centerY: centerY, mirrorMode: mirrorMode)

        if let chain = barChain(segment: segment, radius: radius, centerX: centerX, centerY: centerY,
                                mirrorMode: mirrorMode),
           chain.count >= 2 {
            let count = chain.count + 2
            let index = max(0, min(Double(count - 1), t * Double(count - 1)))
            let base = min(count - 2, Int(index.rounded(.down)))
            let fraction = index - Double(base)
            func anchor(_ position: Int) -> ChartPoint {
                if position == 0 { return start }
                if position == count - 1 { return end }
                return ChartPoint(chain[position - 1].x, chain[position - 1].y)
            }
            let p0 = anchor(base)
            let p1 = anchor(base + 1)
            return ChartPoint(
                p0.x + (p1.x - p0.x) * fraction,
                p0.y + (p1.y - p0.y) * fraction
            )
        }
        return ChartPoint(
            start.x + (end.x - start.x) * t,
            start.y + (end.y - start.y) * t
        )
    }

    // MARK: - Star head path sampling

    /// Point at `progress` along a whole slide path, walking each segment's arc length table.
    ///
    /// Ported from `SlidePainter.pointAlongPath`; the slide star head rides this point.
    static func pointAlongPath(progress: Double, segments: [SlideSegment], radius: Float,
                               centerX: Float, centerY: Float,
                               mirrorMode: MirrorMode) -> ChartPoint {
        guard let firstSegment = segments.first else {
            return ChartPoint(Double(centerX), Double(centerY))
        }
        let luts = segments.map {
            segmentLut(segment: $0, radius: radius, centerX: centerX, centerY: centerY,
                       mirrorMode: mirrorMode)
        }
        let lengths = luts.map { $0.last?.s ?? 0 }
        let totalLength = lengths.reduce(0, +)
        if totalLength == 0 {
            return ringPosition(firstSegment.startPos, radius: radius, centerX: centerX,
                                centerY: centerY, mirrorMode: mirrorMode)
        }
        let target = progress * totalLength
        var cumulative = 0.0
        for index in segments.indices {
            if cumulative + lengths[index] >= target {
                let point = sampleArcLut(luts[index], s: target - cumulative)
                return ChartPoint(point.x, point.y)
            }
            cumulative += lengths[index]
        }
        return ringPosition(segments[segments.count - 1].endPos, radius: radius, centerX: centerX,
                            centerY: centerY, mirrorMode: mirrorMode)
    }

    /// Direction of the slide path at `progress`, used to spin the star head when the rotation
    /// option is on. Ported from `SlidePainter.pathTangentAngle`: the anchor points and the chain
    /// are concatenated into one polyline and the angle is interpolated by arc length.
    static func pathTangentAngle(progress: Double, segments: [SlideSegment], radius: Float,
                                 centerX: Float, centerY: Float, mirrorMode: MirrorMode) -> Double {
        if segments.isEmpty { return 0 }
        var total = 0.0
        var arcPositions: [Double] = []
        var angles: [Double] = []
        for segment in segments {
            guard let chain = barChain(segment: segment, radius: radius, centerX: centerX,
                                       centerY: centerY, mirrorMode: mirrorMode),
                  let firstChainPoint = chain.first,
                  let lastChainPoint = chain.last
            else { continue }
            let start = ringPosition(segment.startPos, radius: radius, centerX: centerX,
                                     centerY: centerY, mirrorMode: mirrorMode)
            let end = ringPosition(segment.endPos, radius: radius, centerX: centerX,
                                   centerY: centerY, mirrorMode: mirrorMode)
            var polyline: [SlideChainPoint] = []
            polyline.reserveCapacity(chain.count + 2)
            polyline.append(SlideChainPoint(x: start.x, y: start.y, angle: firstChainPoint.angle))
            polyline.append(contentsOf: chain)
            polyline.append(SlideChainPoint(x: end.x, y: end.y, angle: lastChainPoint.angle))
            var previous: ChartPoint?
            for point in polyline {
                if let previous {
                    total += hypot(point.x - previous.x, point.y - previous.y)
                }
                arcPositions.append(total)
                angles.append(point.angle)
                previous = ChartPoint(point.x, point.y)
            }
        }
        if angles.isEmpty { return 0 }
        if angles.count == 1 { return angles[0] }
        let target = max(0, min(1, progress)) * total
        for index in 0..<(arcPositions.count - 1) {
            if arcPositions[index] <= target && target <= arcPositions[index + 1] {
                let span = arcPositions[index + 1] - arcPositions[index]
                return lerpAngle(angles[index], angles[index + 1],
                                 span > 0 ? (target - arcPositions[index]) / span : 0)
            }
        }
        return angles[angles.count - 1]
    }

    // MARK: - Wi-Fi fan

    /// One fan chevron in canvas space before the fan rotation is applied to its arms: the corner
    /// point plus both arm deltas and the arm thickness.
    nonisolated struct WifiChevron: Sendable {
        var x: Double
        var y: Double
        var arm1Dx: Double
        var arm1Dy: Double
        var arm2Dx: Double
        var arm2Dy: Double
        var width: Double
    }

    /// A Wi-Fi fan: the spread axis angle plus the chevrons still visible at some progress.
    nonisolated struct WifiFan: Sendable {
        var fanAngle: Double
        var chevrons: [WifiChevron]
    }

    /// Lays out the Wi-Fi chevrons for a segment at `progress`.
    ///
    /// Ported from `SlidePainter.renderWifiBars`. Chevrons are spaced along the start→end ring
    /// chord by `ChartConstants.slideWifiCornerFracs`, so the table also fixes how many of the 11
    /// chevrons the fan can ever show; the arms grow from the start button outwards (`t`).
    ///
    /// - Returns: `nil` when the fan would be empty (coincident buttons or nothing visible).
    static func wifiFan(segment: SlideSegment, progress: Double, radius: Float, centerX: Float,
                        centerY: Float, mirrorMode: MirrorMode) -> WifiFan? {
        guard let steps = SlideGeometry.stepMap["wifi"], let count = steps.last else { return nil }
        let hiddenCount = hiddenCount(segment: segment, progress: progress)
        let pivot = ringPosition(segment.startPos, radius: radius, centerX: centerX, centerY: centerY,
                                 mirrorMode: mirrorMode)
        let endPivot = ringPosition(segment.endPos, radius: radius, centerX: centerX, centerY: centerY,
                                    mirrorMode: mirrorMode)
        let axisLen = hypot(endPivot.x - pivot.x, endPivot.y - pivot.y)
        if axisLen == 0 { return nil }
        let axisUx = (endPivot.x - pivot.x) / axisLen
        let axisUy = (endPivot.y - pivot.y) / axisLen
        let fanAngle = atan2(axisUy, axisUx)

        let armHalfAngle = 67.4 * Double.pi / 180
        let cosA = cos(armHalfAngle)
        let sinA = sin(armHalfAngle)
        // The fan spans 7.5%...97.5% of the chord so the outermost chevron clears both buttons.
        let dFirst = 0.075 * axisLen
        let dLast = 0.975 * axisLen
        let startExtra = scaleByRadius(0.075, radius: radius)

        var chevrons: [WifiChevron] = []
        // Outermost chevron first, exactly like the reference's `count - 1 downTo hiddenCount`.
        for index in stride(from: count - 1, through: hiddenCount, by: -1) {
            guard index >= 0, index < ChartConstants.slideWifiCornerFracs.count else { continue }
            let t = Double(index) / Double(count - 1)
            let d = dFirst + (dLast - dFirst) * ChartConstants.slideWifiCornerFracs[index]
            let armLen = cosA * d + startExtra * (1 - t)
            let width = scaleByRadius(
                ChartConstants.slideWifiLineWidthRatio * (0.7 + 0.3 * t),
                radius: radius
            )
            chevrons.append(WifiChevron(
                x: pivot.x + axisUx * d,
                y: pivot.y + axisUy * d,
                arm1Dx: -armLen * cosA,
                arm1Dy: armLen * sinA,
                arm2Dx: -armLen * cosA,
                arm2Dy: -armLen * sinA,
                width: width
            ))
        }
        if chevrons.isEmpty { return nil }
        return WifiFan(fanAngle: fanAngle, chevrons: chevrons)
    }

    /// Builds the filled fan outline: every chevron is rotated by the fan angle and appended as its
    /// own subpath, so the painter can fill them in one pass (body plus a translated shadow copy).
    ///
    /// Ported from the path building of `SlidePainter.drawWifiChevronsBatch` plus `buildChevronPath`.
    static func wifiPath(_ fan: WifiFan) -> Path {
        var path = Path()
        let cosA = cos(fan.fanAngle)
        let sinA = sin(fan.fanAngle)
        for chevron in fan.chevrons {
            let arm1X = chevron.x + cosA * chevron.arm1Dx - sinA * chevron.arm1Dy
            let arm1Y = chevron.y + sinA * chevron.arm1Dx + cosA * chevron.arm1Dy
            let arm2X = chevron.x + cosA * chevron.arm2Dx - sinA * chevron.arm2Dy
            let arm2Y = chevron.y + sinA * chevron.arm2Dx + cosA * chevron.arm2Dy
            appendChevron(to: &path, cornerX: chevron.x, cornerY: chevron.y,
                          arm1X: arm1X, arm1Y: arm1Y, arm2X: arm2X, arm2Y: arm2Y,
                          width: chevron.width, cosA: cosA, sinA: sinA)
        }
        return path
    }

    /// Appends one chevron: the outer V and an inner offset V that gives the arm its thickness.
    /// The inner outline is the outer one scaled about the point where the two arms meet the fan
    /// axis, which keeps the bevel symmetric for every fan angle.
    private static func appendChevron(to path: inout Path, cornerX: Double, cornerY: Double,
                                      arm1X: Double, arm1Y: Double, arm2X: Double, arm2Y: Double,
                                      width: Double, cosA: Double, sinA: Double) {
        let arm1Dx = arm1X - cornerX
        let arm1Dy = arm1Y - cornerY
        let arm2Dx = arm2X - cornerX
        let arm2Dy = arm2Y - cornerY
        let arm1Len = hypot(arm1Dx, arm1Dy)
        let arm2Len = hypot(arm2Dx, arm2Dy)
        if arm1Len == 0 || arm2Len == 0 { return }
        let cosAngle = max(-1, min(1, (arm1Dx * arm2Dx + arm1Dy * arm2Dy) / (arm1Len * arm2Len)))
        let sinHalf = ((1 - cosAngle) / 2).squareRoot()
        if sinHalf <= 0.001 { return }
        let armAxisProjection = -((arm1Dx * cosA + arm1Dy * sinA) / arm1Len)
        if armAxisProjection <= 0 { return }
        let outerDistance = arm1Len / armAxisProjection
        let innerDistance = max(0, outerDistance - width / sinHalf)
        let innerScale = innerDistance / outerDistance
        let pivotX = cornerX - cosA * outerDistance
        let pivotY = cornerY - sinA * outerDistance
        let innerCornerX = pivotX + (cornerX - pivotX) * innerScale
        let innerCornerY = pivotY + (cornerY - pivotY) * innerScale
        let innerArm1X = pivotX + (arm1X - pivotX) * innerScale
        let innerArm1Y = pivotY + (arm1Y - pivotY) * innerScale
        let innerArm2X = pivotX + (arm2X - pivotX) * innerScale
        let innerArm2Y = pivotY + (arm2Y - pivotY) * innerScale

        path.move(to: CGPoint(x: arm1X, y: arm1Y))
        path.addLine(to: CGPoint(x: cornerX, y: cornerY))
        path.addLine(to: CGPoint(x: arm2X, y: arm2Y))
        path.addLine(to: CGPoint(x: innerArm2X, y: innerArm2Y))
        path.addLine(to: CGPoint(x: innerCornerX, y: innerCornerY))
        path.addLine(to: CGPoint(x: innerArm1X, y: innerArm1Y))
        path.closeSubpath()
    }

    // MARK: - Geometry helpers

    /// Shape key + mirror flag for a segment, the input of every template lookup.
    private static func detectShape(for segment: SlideSegment) -> SlideGeometry.SlideShape? {
        SlideGeometry.detectSlideShape(type: segment.type, startPos: segment.startPos,
                                       endPos: segment.endPos, midPos: segment.midPos)
    }

    /// Step-table index for `progress`, clamped into the table. The clamp only guards against
    /// rounding at the table ends and against non-finite progress; in range it is exactly
    /// `floor(progress * (count - 1))`.
    private static func stepIndex(_ progress: Double, count: Int) -> Int {
        guard count > 0, progress.isFinite else { return 0 }
        let raw = (progress * Double(count - 1)).rounded(.down)
        return Int(min(Double(count - 1), max(0, raw)))
    }

    /// `kotlin.math.roundToInt` rounds halves towards positive infinity (`Math.round`), which is
    /// what the reference's π/32 snapping uses; Swift's `rounded()` would round halves away from
    /// zero and could move a boundary arrow by one grid step.
    private static func roundedToInt(_ value: Double) -> Int {
        Int((value + 0.5).rounded(.down))
    }

    /// Shortest signed angle difference in (-π, π], matching `BasePainter.angleDelta`.
    private static func angleDelta(_ a: Double, _ b: Double) -> Double {
        var delta = (b - a).truncatingRemainder(dividingBy: Double.pi * 2)
        if delta > Double.pi { delta -= Double.pi * 2 }
        if delta < -Double.pi { delta += Double.pi * 2 }
        return delta
    }

    /// Interpolates along the shortest arc, matching `BasePainter.lerpAngle`.
    private static func lerpAngle(_ a: Double, _ b: Double, _ t: Double) -> Double {
        a + angleDelta(a, b) * t
    }

    /// `scaleByRadius` rounds through `Float` in the reference (`(ratio * radius).toFloat()`),
    /// which matters for the fan arm widths at large radii; the conversion is kept here so the
    /// chevron polygons match the Kotlin samples bit for bit.
    private static func scaleByRadius(_ ratio: Double, radius: Float) -> Double {
        Double(Float(ratio * Double(radius)))
    }

    /// Canvas-space position of a judgment-ring button, already mirrored by the viewport mode.
    /// Equivalent to `BasePainter.buttonPosition` / `NotePainter.getPositionOnRing`.
    private static func ringPosition(_ position: Int, radius: Float, centerX: Float, centerY: Float,
                                     mirrorMode: MirrorMode) -> ChartPoint {
        let angle = mirrorMode.buttonAngle(position)
        return ChartPoint(
            Double(centerX) + cos(angle) * Double(radius),
            Double(centerY) + sin(angle) * Double(radius)
        )
    }

    /// Unit-circle arrows from the reference slideBars.ts. r is the tangent angle in radians.
    static let shapes: [String: [SlideBar]] = {
        guard let url = Bundle.main.url(forResource: "slide-bars", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let shapes = try? JSONDecoder().decode([String: [SlideBar]].self, from: data)
        else {
            assertionFailure("Missing or invalid slide-bars.json")
            return [:]
        }
        return shapes
    }()
}
