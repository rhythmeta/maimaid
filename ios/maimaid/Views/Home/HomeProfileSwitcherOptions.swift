import SwiftUI

struct HomeProfileSwitcherOptions: View {
    let profiles: [UserProfile]
    let placement: HomeProfileSwitcherPlacement
    let sourceFrame: CGRect
    let reveal: CGFloat
    let isClosing: Bool
    let switchedID: UUID?
    let errorMessage: String?
    let drag: HomeProfileSwitcherDrag
    let onSelect: (UserProfile) -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var contentHeight: CGFloat?

    var body: some View {
        let frame = placement.optionsFrame(contentHeight: contentHeight)
        let shadowFrame = placement.shadowFrame(for: frame)
        // The drawing area includes the source card while rows overlap it during the animation.
        let drawingFrame = reduceMotion ? shadowFrame : shadowFrame.union(sourceFrame)

        ScrollView {
            LazyVStack(spacing: 8) {
                if let errorMessage {
                    VStack(alignment: .leading) {
                        Text(.HomeProfileSwitch.homeProfileSwitchFailed).font(.headline)
                        Text(errorMessage).font(.footnote)
                    }
                    .padding()
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(.background, in: .rect(cornerRadius: 16))
                }

                ForEach(profiles) { profile in
                    HomeProfileSwitcherChoice(
                        profile: profile,
                        sourceCenter: sourceFrame.midY - frame.minY,
                        reveal: reveal,
                        reduceMotion: reduceMotion,
                        drag: drag,
                        onSelect: onSelect
                    )
                        .opacity(switchedID == profile.id ? 0 : 1)
                        .accessibilityHidden(switchedID == profile.id)
                }
            }
        }
        .onChange(of: frame, initial: true) { _, frame in drag.optionsFrame = frame }
        .onScrollGeometryChange(for: CGFloat.self) { $0.contentSize.height } action: { _, height in
            if height > 0 { contentHeight = height }
        }
        .defaultScrollAnchor(placement.opensAbove ? .bottom : .top, for: .alignment)
        .scrollBounceBehavior(.basedOnSize)
        .scrollIndicators(.hidden)
        .scrollClipDisabled()
        .frame(width: frame.width, height: frame.height)
        .contentShape(.rect)
        .coordinateSpace(.named(HomeProfileSwitcherDrag.optionsCoordinateSpace))
        .padding(EdgeInsets(
            top: frame.minY - drawingFrame.minY,
            leading: frame.minX - drawingFrame.minX,
            bottom: drawingFrame.maxY - frame.maxY,
            trailing: drawingFrame.maxX - frame.maxX
        ))
        .clipShape(HomeProfileSwitcherOptionsClip(
            reveal: reveal,
            expandedBounds: shadowFrame.offsetBy(dx: -drawingFrame.minX, dy: -drawingFrame.minY)
        ))
        .opacity(Double(min(1, max(0, reveal))))
        .offset(x: drawingFrame.minX, y: drawingFrame.minY)
        .allowsHitTesting(!isClosing)
        .accessibilityHidden(isClosing)
    }
}
