import SwiftUI

/// A fixed poster canvas matching Android, independent of the device's Dynamic Type settings.
struct ConstantTableExportImageView: View {
    let document: ConstantTableExportDocument
    let images: ConstantTableExportImages
    let palette: B50ExportPalette

    var body: some View {
        Canvas(opaque: true, colorMode: .nonLinear) { context, _ in
            context.withCGContext { graphics in
                var canvas = ConstantTableExportCanvas(
                    context: graphics, document: document, images: images, palette: palette
                )
                canvas.draw()
            }
        }
        .frame(width: ConstantTableExportLayout.width, height: document.height)
    }

    @MainActor
    static func renderCGImage(
        sections: [ConstantTableSection], settings: ConstantTableSettings,
        server: String, currentVersion: String?, colorScheme: ColorScheme,
        locale: Locale = .current, date: Date = .now, coverImages: [String: CGImage]? = nil
    ) -> CGImage? {
        let document = ConstantTableExportDocument(
            sections: sections, settings: settings, server: server, currentVersion: currentVersion,
            locale: locale, date: date
        )
        let view = ConstantTableExportImageView(
            document: document,
            images: ConstantTableExportImages(entries: document.entries, covers: coverImages),
            palette: B50ExportPalette(dark: colorScheme == .dark)
        )
        let renderer = ImageRenderer(content: view)
        renderer.scale = ConstantTableExportLayout.outputScale(height: document.height)
        renderer.isOpaque = true
        guard let image = renderer.cgImage else { return nil }
        let size = ConstantTableExportLayout.outputSize(height: document.height)
        return image.cropping(to: CGRect(origin: .zero, size: size))
    }
}
