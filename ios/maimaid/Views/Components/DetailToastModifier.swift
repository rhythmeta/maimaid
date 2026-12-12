import SwiftUI

struct DetailToastModifier: ViewModifier {
    let toast: DetailToast
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        content
            .environment(toast)
            .overlay(alignment: .bottom) {
                ZStack {
                    if let message = toast.message {
                        Text(message)
                            .font(.footnote.weight(.medium))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 10)
                            .background(.black.opacity(0.8), in: .capsule)
                            .transition(reduceMotion ? .opacity : .move(edge: .bottom).combined(with: .opacity))
                            .padding(.bottom, 24)
                    }
                }
                .allowsHitTesting(false)
                .animation(
                    reduceMotion ? .default : .spring(response: 0.35, dampingFraction: 0.85), value: toast.message
                )
                .sensoryFeedback(.impact(weight: .medium), trigger: toast.presentation)
                .task(id: toast.presentation) {
                    guard let message = toast.message else { return }
                    AccessibilityNotification.Announcement(message).post()
                    try? await Task.sleep(for: .seconds(1.5))
                    if !Task.isCancelled { toast.dismiss() }
                }
            }
    }
}
