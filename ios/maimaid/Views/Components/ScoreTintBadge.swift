import SwiftUI

struct ScoreTintBadge: View {
    let text: String
    let tint: Color
    var font: Font = .caption.bold()
    var textColor: Color?
    var textHeight: CGFloat?

    var body: some View {
        Text(verbatim: text)
            .font(font)
            .foregroundStyle(textColor ?? tint)
            .frame(height: textHeight)
            .padding(.horizontal, 5)
            .padding(.vertical, 2)
            .background(tint.opacity(0.14), in: .rect(cornerRadius: 5))
            .fixedSize()
    }
}
