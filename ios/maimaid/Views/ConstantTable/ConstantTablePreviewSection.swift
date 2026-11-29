import SwiftUI

struct ConstantTablePreviewSection: View {
    let section: ConstantTableSection
    let index: Int
    let includesScores: Bool
    let songMap: [String: Song]

    private let columns = Array(repeating: GridItem(.flexible(minimum: 0), spacing: 8), count: 5)

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline) {
                Text(section.levelLabel)
                    .font(.headline.bold())
                    .foregroundStyle(levelColor)
                Spacer()
                Text(
                    "\(section.entries.count.formatted()) " + String(localized: "scoreQuery.export.charts")
                )
                .font(.footnote)
                .foregroundStyle(.secondary)
            }
            .accessibilityAddTraits(.isHeader)

            LazyVGrid(columns: columns, spacing: 8) {
                ForEach(section.entries) { entry in
                    SongDetailLink(song: songMap[entry.songIdentifier], preferredType: entry.type) {
                        ConstantTablePreviewChart(entry: entry, includesScores: includesScores)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            .padding(10)
            .background(
                Color.primary.opacity(index.isMultiple(of: 2) ? 0.045 : 0.025),
                in: .rect(cornerRadius: 24)
            )
        }
    }

    private var levelColor: Color {
        let tenths = Int(((Double(section.levelLabel) ?? 0) * 10).rounded()) % 10
        return switch tenths {
        case 0, 5: Color(hex: "#D34A63")
        case 1, 6: Color(hex: "#4D78FF")
        case 2, 7: Color(hex: "#3F9B74")
        case 3, 8: Color(hex: "#B45BFF")
        default:
            if index.isMultiple(of: 2) {
                Color(hex: "#C84A7B")
            } else {
                Color(hex: "#5489FF")
            }
        }
    }
}
