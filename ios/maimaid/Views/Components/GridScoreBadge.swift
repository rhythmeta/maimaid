import SwiftUI

/// 网格封面角落的状态徽标：评级 / FC / FS / PC，或牌子进度的达成标记。
/// 面板贴着格子角落，格子边框由调用方绘制在它上面。
struct GridScoreBadge: View {
    enum Corner {
        case topLeading, topTrailing, bottomLeading, bottomTrailing

        var alignment: Alignment {
            switch self {
            case .topLeading: .topLeading
            case .topTrailing: .topTrailing
            case .bottomLeading: .bottomLeading
            case .bottomTrailing: .bottomTrailing
            }
        }

        var isTrailing: Bool { self == .topTrailing || self == .bottomTrailing }

        /// 格子负责裁掉外侧圆角，这里只圆朝向封面中心的内侧角。
        var innerShape: UnevenRoundedRectangle {
            switch self {
            case .topLeading: .rect(bottomTrailingRadius: 5)
            case .topTrailing: .rect(bottomLeadingRadius: 5)
            case .bottomLeading: .rect(topTrailingRadius: 5)
            case .bottomTrailing: .rect(topLeadingRadius: 5)
            }
        }
    }

    struct Label: Identifiable {
        let id: Int
        let text: String
        let tint: Color
    }

    let labels: [Label]
    let compact: Bool
    let cornerRadius: CGFloat
    var corner: Corner = .bottomTrailing
    var cellSize: CGFloat?

    @Environment(\.colorScheme) private var colorScheme
    @ScaledMetric(relativeTo: .caption2) private var compactFontSize: CGFloat = 7
    @ScaledMetric(relativeTo: .caption2) private var regularFontSize: CGFloat = 9

    var body: some View {
        let surface = Color(white: colorScheme == .dark ? 0.15 : 0.96)
        let labelWidth = cellSize.map { max(0, $0 - 8) }

        FlowLayout(spacing: compact ? 3 : 5, rowSpacing: 2, alignsTrailing: corner.isTrailing) {
            ForEach(labels) { label in
                Text(verbatim: label.text)
                    .foregroundStyle(label.tint)
                    .frame(maxWidth: labelWidth ?? .infinity)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
            }
        }
        .font(.system(size: compact ? compactFontSize : regularFontSize, design: .rounded).bold())
        .padding(.horizontal, 4)
        .padding(.vertical, 2)
        .background(
            surface.mix(with: labels.first?.tint ?? .secondary, by: 0.13, in: .device),
            in: corner.innerShape
        )
        .accessibilityElement(children: .combine)
    }
}
