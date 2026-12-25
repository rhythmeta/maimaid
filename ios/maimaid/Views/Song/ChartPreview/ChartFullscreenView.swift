import SwiftUI

/// Rotate just the player in a portrait-only host. The navigation stack and the audio
/// session stay alive, and no portrait-sized version of the landscape HUD is presented.
struct ChartFullscreenView: View {
    let scene: ChartSceneGraph
    let controller: ChartPlaybackController
    let model: ChartPreviewViewModel
    let density: ChartDensityData
    let rhythm: ChartRhythmData
    let rhythmScale: Double
    let config: ChartRenderConfig
    let boosted: Bool
    let toggle: () -> Void
    let boost: (Bool) -> Void
    let exit: () -> Void

    @State private var reversed = UIDevice.current.orientation == .landscapeRight
    @State private var revealID = 0

    var body: some View {
        // The disc uses the complete screen, while the controls avoid the camera cutout.
        GeometryReader { proxy in
            let safe = proxy.safeAreaInsets
            let size = CGSize(width: proxy.size.width + safe.leading + safe.trailing,
                              height: proxy.size.height + safe.top + safe.bottom)
            let layout = ChartFullscreenLayout(
                size: size, top: safe.top, bottom: safe.bottom, left: safe.leading, right: safe.trailing,
                reversed: reversed
            )
            let laneBottom = ChartFullscreenLayout.margin + ChartRhythmTimeline.height
            let enabled = !model.audioPending && !model.settings.disableFullscreenGestures
            ZStack {
                ZStack {
                    Color.black
                    ChartStageView(scene: scene, renderConfig: stageConfig, controller: controller,
                                   coverImage: model.coverImage, sensorImage: model.sensorImage,
                                   speedBoostActive: false)
                        .frame(width: layout.side, height: layout.side)
                    ChartFullscreenStats(scene: scene, controller: controller, layout: layout,
                                         showNoEx: config.showBreakCount)
                    ChartFullscreenTempo(scene: scene, controller: controller, side: layout.side)
                        .padding(.leading, layout.leading)
                        .padding(.top, ChartFullscreenLayout.margin)
                    if model.audioPending {
                        ChartPreviewStageOverlay(isWaitingForAudio: true, isPlaying: false)
                    }
                }
                .overlay(alignment: .topTrailing) {
                    VStack(alignment: .trailing) {
                        ChartRhythmTimeline(data: rhythm, positionMs: controller.positionMs, speedScale: rhythmScale,
                                            isPlaying: controller.isPlaying, showBpm: false)
                            .frame(width: layout.laneWidth(bottom: laneBottom))
                            .clipped()
                        if boosted {
                            Text(verbatim: "1.5×").bold().foregroundStyle(.yellow)
                        }
                    }
                    .padding(.top, ChartFullscreenLayout.margin)
                    .padding(.trailing, layout.trailing)
                }
                .modifier(ChartStageGestures(controller: controller, enabled: enabled, toggle: toggle,
                                              boost: boost, reveal: reveal, onSingleTap: toggleTimeline))
                if !controller.isPlaying && !controller.isScrubbing && !model.audioPending {
                    Button("chart.preview.play", systemImage: "play.fill") {
                        reveal()
                        toggle()
                    }
                    .labelStyle(.iconOnly)
                    .font(.title)
                    .foregroundStyle(.white)
                    .padding()
                    .background(.black.opacity(0.45), in: .circle)
                }
            }
            .overlay(alignment: .bottom) {
                HStack(alignment: .bottom) {
                    if enabled && (revealID != 0 || controller.isScrubbing) {
                        ChartDensityTimeline(
                            data: density, positionMs: controller.positionMs, isPlaying: controller.isPlaying,
                            onScrubStart: { position in
                                reveal()
                                controller.beginScrub()
                                controller.scrub(to: position)
                            },
                            onScrub: controller.scrub, onScrubEnd: controller.endScrub
                        )
                        .transition(.opacity)
                    } else {
                        Spacer()
                    }
                    ChartFullscreenButton(expanded: true, action: exit)
                }
                .padding(.leading, layout.leading)
                .padding(.trailing, layout.trailing)
                .padding(.bottom, ChartFullscreenLayout.margin)
                .background {
                    if revealID != 0 {
                        LinearGradient(colors: [.clear, .black.opacity(0.9)], startPoint: .top, endPoint: .bottom)
                            .allowsHitTesting(false)
                    }
                }
            }
            .frame(width: layout.width, height: layout.height)
            .rotationEffect(.degrees(layout.rotation))
            .position(x: size.width / 2 - safe.leading, y: size.height / 2 - safe.top)
        }
        .background(.black, ignoresSafeAreaEdges: .all)
        .environment(\.colorScheme, .dark)
        .task(id: controller.isScrubbing ? 0 : revealID) {
            guard revealID != 0, !controller.isScrubbing else { return }
            do {
                try await Task.sleep(for: .milliseconds(2500))
                withAnimation { revealID = 0 }
            } catch { return }
        }
        .task {
            let device = UIDevice.current
            device.beginGeneratingDeviceOrientationNotifications()
            defer { device.endGeneratingDeviceOrientationNotifications() }
            let changes = NotificationCenter.default.notifications(named: UIDevice.orientationDidChangeNotification)
            for await _ in changes where device.orientation.isLandscape {
                reversed = device.orientation == .landscapeRight
            }
        }
        .onDisappear { controller.endScrub() }
        .accessibilityAction(.escape, exit)
    }

    private var stageConfig: ChartRenderConfig {
        var result = config
        result.showBpm = false
        result.showNoteTotal = false
        result.showBreakCount = false
        return result
    }

    private func toggleTimeline() {
        guard !controller.isScrubbing else { return }
        withAnimation { revealID = revealID == 0 ? 1 : 0 }
    }

    private func reveal() {
        guard !model.settings.disableFullscreenGestures else { return }
        revealID += 1
    }
}
