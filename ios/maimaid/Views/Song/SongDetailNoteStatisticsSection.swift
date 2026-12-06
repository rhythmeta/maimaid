import SwiftUI

struct SongDetailNoteStatisticsSection: View {
    let sheet: Sheet
    @Binding var isExpanded: Bool

    var body: some View {
        let colors = ChartTimelineColors.self
        let notes = [
            NoteBreakdownItem(label: "TAP", count: sheet.tap ?? 0, weight: 1, color: colors.tap.color),
            NoteBreakdownItem(label: "HOLD", count: sheet.hold ?? 0, weight: 2, color: colors.hold.color),
            NoteBreakdownItem(label: "SLIDE", count: sheet.slide ?? 0, weight: 3, color: colors.touch.color),
            NoteBreakdownItem(label: "TOUCH", count: sheet.touch ?? 0, weight: 1, color: colors.slide.color),
            NoteBreakdownItem(label: "BREAK", count: sheet.breakCount ?? 0, weight: 5, color: colors.breakNote.color)
        ].filter { $0.count > 0 }
        let totalWeight = notes.reduce(0) { $0 + $1.weightedCount }
        let totalNotes = if let total = sheet.total, total > 0 {
            total
        } else {
            notes.reduce(0) { $0 + $1.count }
        }
        let percentStyle = FloatingPointFormatStyle<Double>.Percent().precision(.fractionLength(0...1))

        if !notes.isEmpty {
            VStack(spacing: 0) {
                Button {
                    withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) {
                        isExpanded.toggle()
                    }
                } label: {
                    HStack(spacing: 8) {
                        Text("song.detail.section.notes")
                            .font(.caption.bold())

                        Canvas { context, size in
                            var offset: CGFloat = 0
                            for note in notes {
                                let width = size.width * CGFloat(note.weightedCount / totalWeight)
                                let segment = CGRect(x: offset, y: 0, width: width, height: size.height)
                                context.fill(Path(segment), with: .color(note.color))
                                offset += width
                            }
                        }
                        .frame(height: 8)
                        .clipShape(.capsule)
                        .accessibilityHidden(true)

                        Text(totalNotes, format: .number.grouping(.never))
                            .font(.caption2.monospaced().weight(.semibold))
                            .foregroundStyle(.secondary)
                            .fixedSize(horizontal: true, vertical: false)
                            .padding(.trailing, 8)

                        Image(systemName: "chevron.right")
                            .font(.caption2.bold())
                            .foregroundStyle(.secondary.opacity(0.4))
                            .rotationEffect(.degrees(isExpanded ? 90 : 0))
                            .accessibilityHidden(true)
                    }
                    .foregroundStyle(.primary)
                    .contentShape(.rect)
                    .padding(.horizontal, 20)
                    .padding(.bottom, isExpanded ? 8 : 0)
                }
                .buttonStyle(.plain)
                .accessibilityValue(Text(verbatim: notes.map { note in
                    let share = (note.weightedCount / totalWeight).formatted(percentStyle)
                    return "\(note.label): \(note.count), \(share)"
                }.joined(separator: ". ")))

                if isExpanded {
                    let legend = HStack(alignment: .top, spacing: 10) {
                        ForEach(notes) { note in
                            VStack(spacing: 2) {
                                HStack(spacing: 4) {
                                    Circle()
                                        .fill(note.color)
                                        .frame(width: 6, height: 6)
                                        .accessibilityHidden(true)
                                    Text(verbatim: note.label)
                                        .font(.caption2.bold())
                                        .foregroundStyle(.secondary)
                                        .lineLimit(1)
                                }
                                Text(note.count, format: .number)
                                    .font(.caption2.monospacedDigit().bold())
                                    .lineLimit(1)
                                Text(note.weightedCount / totalWeight, format: percentStyle)
                                    .font(.caption2.monospacedDigit())
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                            }
                            .fixedSize(horizontal: true, vertical: false)
                            .frame(maxWidth: .infinity)
                            .accessibilityElement(children: .combine)
                        }
                    }
                    .padding(.horizontal, 20)

                    ViewThatFits(in: .horizontal) {
                        legend
                        ScrollView(.horizontal) { legend }
                            .scrollIndicators(.hidden)
                    }
                    .transition(.opacity.combined(with: .move(edge: .top)))
                }
            }
        }
    }
}
