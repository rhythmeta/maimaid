import SwiftUI

/// Same readout and tempo-change flash as the inline stage, anchored to the screen.
struct ChartFullscreenTempo: View {
    let scene: ChartSceneGraph
    let controller: ChartPlaybackController
    let side: CGFloat
    @State private var flash = BpmChangeFlash()

    var body: some View {
        let position = controller.positionMs
        Canvas { graphics, _ in
            let canvas = ChartCanvas(graphics: graphics, logicalSize: side)
            let context = RenderContext(canvas: canvas, logicalSize: Float(side), centerX: 0, centerY: 0,
                                        radius: Float(side * 0.45), config: ChartRenderConfig())
            let beat = scene.timeline.beatFromMs(position)
            let bpm = scene.timeline.bpmAtBeat(beat)
            StagePainter(context).renderBpmDisplay(
                currentBpm: bpm, currentBeats: beat, divisor: scene.timeline.divisorAtBeat(beat),
                keysPerSecond: ChartKeyDensity.keysPerSecond(scene.keyPressTimes, currentTimeMs: position),
                bpmFlashColor: flash.color(forBpm: bpm, isPlaying: controller.isPlaying,
                                              baseColor: ChartConstants.Colors.white),
                inset: 0
            )
        }
        .allowsHitTesting(false)
    }
}
