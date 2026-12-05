import SwiftUI

struct OtogameLoginView: View {
    let viewModel: OtogameImportViewModel
    @State private var reloadToken = 0

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Label(
                    viewModel.hasSession
                        ? "import.otogame.session.ready"
                        : "import.otogame.session.required",
                    systemImage: viewModel.hasSession
                        ? "checkmark.circle.fill" : "person.crop.circle.badge.exclamationmark"
                )
                .foregroundStyle(viewModel.hasSession ? .green : .secondary)
                Spacer()
                Button("import.otogame.login.reload", systemImage: "arrow.clockwise") {
                    reloadToken += 1
                }
                .labelStyle(.iconOnly)
            }
            .padding()

            Divider()

            OtogameWebView(
                reloadToken: reloadToken,
                onAuthorizationHeader: viewModel.captureAuthorizationHeader
            )
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .navigationTitle("import.otogame.login.title")
        .navigationBarTitleDisplayMode(.inline)
    }
}
