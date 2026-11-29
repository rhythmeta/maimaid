import SwiftUI

struct ConstantTableShareButton: View {
    let isWorking: Bool
    let isDisabled: Bool
    let onShare: () -> Void

    var body: some View {
        Button(action: onShare) {
            HStack {
                if isWorking { ProgressView().controlSize(.small) }
                Label(.ConstantTablePage.constantTableShareImage, systemImage: "square.and.arrow.up")
                    .labelStyle(.titleAndIcon)
            }
            .frame(maxWidth: .infinity, minHeight: 32)
        }
        .buttonStyle(.borderedProminent)
        .controlSize(.large)
        .disabled(isDisabled || isWorking)
    }
}
