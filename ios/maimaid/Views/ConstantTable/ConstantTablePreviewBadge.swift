import SwiftUI

struct ConstantTablePreviewBadge: View {
    let text: String?
    let color: Color?

    var body: some View {
        if let text, !text.isEmpty, let color {
            Text(text)
                .font(.caption2.bold())
                .foregroundStyle(.white)
                .padding(.horizontal, 3)
                .padding(.vertical, 1)
                .background(color, in: .rect(cornerRadius: 3))
                .lineLimit(1)
                .minimumScaleFactor(0.65)
        }
    }
}
