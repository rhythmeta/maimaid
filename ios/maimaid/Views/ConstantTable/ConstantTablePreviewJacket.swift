import SwiftUI

/// The grid proposes the square size, including on compact phones and in split view.
struct ConstantTablePreviewJacket: View {
    let imageName: String

    var body: some View {
        Color.primary.opacity(0.05)
            .aspectRatio(1, contentMode: .fit)
            .overlay {
                if let thumbnail = ThumbnailCache.shared.thumbnail(for: imageName) {
                    Image(uiImage: thumbnail)
                        .resizable()
                        .scaledToFill()
                } else {
                    RemoteImage(url: StaticAssetURL.coverURL(for: imageName)) {
                        Color.clear
                    }
                }
            }
            .clipShape(.rect(cornerRadius: 9))
    }
}
