import SwiftUI

struct CollectibleImageView: View {
    let item: Collectible
    var allowsActions = true
    @State private var image: CGImage?
    @State private var failed = false
    @Environment(DetailToast.self) private var toast: DetailToast?

    private var aspectRatio: CGFloat {
        switch item.kind {
        case .plate: 720 / 116
        case .frame: 1080 / 452
        default: 1
        }
    }

    var body: some View {
        Color.clear.aspectRatio(aspectRatio, contentMode: .fit)
            .overlay {
                if let image {
                    let artwork = Image(decorative: image, scale: 1)
                    artwork.resizable().scaledToFit()
                        .clipShape(.rect(cornerRadius: 10))
                        .contextMenu {
                            if allowsActions {
                                Button("song.detail.copy.title", systemImage: "doc.on.doc") {
                                    UIPasteboard.general.image = UIImage(cgImage: image)
                                    toast?.show(String(localized: "song.detail.copy.image"))
                                }
                                Button("song.detail.save.action", systemImage: "square.and.arrow.down") {
                                    Task { await save(image) }
                                }
                                ShareLink(item: artwork, preview: SharePreview(item.displayName, image: artwork)) {
                                    Label("song.detail.share.action", systemImage: "square.and.arrow.up")
                                }
                            }
                        }
                } else if failed || item.image == nil {
                    Text("collectible_missing").font(.caption).foregroundStyle(.secondary)
                } else {
                    ProgressView()
                }
            }
            .task(id: item.image) {
                image = nil
                failed = false
                guard let path = item.image else { return }
                do {
                    let loaded = try await CollectibleImageStore.shared.image(for: path)
                    if !Task.isCancelled { image = loaded }
                } catch {
                    if !Task.isCancelled { failed = true }
                }
            }
    }

    private func save(_ image: CGImage) async {
        do {
            guard let data = UIImage(cgImage: image).pngData() else { throw CocoaError(.fileWriteUnknown) }
            try await PhotoService.shared.savePhotoDataWithMetadata(data, title: item.displayName)
            toast?.show(String(localized: "song.detail.save.image"))
        } catch {
            toast?.show(error.localizedDescription)
        }
    }
}
