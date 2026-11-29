import SwiftUI

/// A fixed-size export canvas. Typography and spacing intentionally match the Android image,
/// independent of the device's screen size and Dynamic Type settings.
struct B50ExportView: View {
    let document: B50ExportDocument
    let images: B50ExportImages
    let palette: B50ExportPalette

    var body: some View {
        Canvas(opaque: true, colorMode: .nonLinear) { context, _ in
            context.withCGContext { graphics in
                var canvas = B50ExportCanvas(
                    context: graphics,
                    document: document,
                    images: images,
                    palette: palette
                )
                canvas.draw()
            }
        }
        .frame(width: B50ExportLayout.width, height: document.height)
    }
}

extension B50ExportView {
    @MainActor
    static func renderImage(
        b35: [RatingUtils.RatingEntry],
        b15: [RatingUtils.RatingEntry],
        totalRating: Int,
        userName: String?,
        currentVersion: String? = nil,
        constantMode: Best50ConstantMode = .server,
        colorScheme: ColorScheme? = nil,
        server: String = "jp",
        avatarData: Data? = nil,
        filters: BestTableFilterSettings = BestTableFilterSettings(),
        theoretical: Bool = false
    ) -> UIImage? {
        guard let image = renderCGImage(
            b35: b35, b15: b15, totalRating: totalRating, userName: userName,
            currentVersion: currentVersion, constantMode: constantMode,
            colorScheme: colorScheme, server: server, avatarData: avatarData,
            filters: filters, theoretical: theoretical
        ) else { return nil }
        return UIImage(cgImage: image)
    }

    @MainActor
    static func renderCGImage(
        b35: [RatingUtils.RatingEntry],
        b15: [RatingUtils.RatingEntry],
        totalRating: Int,
        userName: String?,
        currentVersion: String? = nil,
        constantMode: Best50ConstantMode = .server,
        colorScheme: ColorScheme? = nil,
        server: String = "jp",
        avatarData: Data? = nil,
        filters: BestTableFilterSettings = BestTableFilterSettings(),
        theoretical: Bool = false,
        locale: Locale = .current,
        date: Date = .now,
        coverImages: [String: CGImage]? = nil
    ) -> CGImage? {
        let document = B50ExportDocument(
            b35: b35, b15: b15, totalRating: totalRating, userName: userName,
            currentVersion: currentVersion, constantMode: constantMode,
            server: server, filters: filters, theoretical: theoretical, locale: locale, date: date
        )
        let view = B50ExportView(
            document: document,
            images: B50ExportImages(entries: b15 + b35, avatarData: avatarData, covers: coverImages),
            palette: B50ExportPalette(dark: colorScheme == .dark)
        )
        let renderer = ImageRenderer(content: view)
        let scale = B50ExportLayout.outputWidth / B50ExportLayout.width
        renderer.scale = scale
        renderer.isOpaque = true
        guard let image = renderer.cgImage else { return nil }
        // ImageRenderer rounds its bitmap up; use the same nearest-pixel dimensions as Android.
        let height = (document.height * scale).rounded()
        return image.cropping(to: CGRect(x: 0, y: 0, width: B50ExportLayout.outputWidth, height: height))
    }
}
