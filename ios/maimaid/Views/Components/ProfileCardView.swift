import SwiftUI

struct ProfileCardView: View {
    enum Accessory {
        case disclosure
        case current
        case switchProfile
        case switchButtonSpace
        case none
    }

    let profile: UserProfile?
    let rating: Int?
    var action: (() -> Void)?
    var accessory: Accessory = .disclosure
    var switchAction: (() -> Void)?
    var longPressAction: (() -> Void)?
    var expansion: CGFloat = 1
    var shadowOpacity = 0.02

    var body: some View {
        let visibleAccessory = switchAction != nil ? Accessory.switchButtonSpace : accessory

        Group {
            if let action {
                Button(action: action) {
                    ProfileCardContents(
                        profile: profile,
                        rating: rating,
                        accessory: visibleAccessory,
                        expansion: expansion,
                        shadowOpacity: shadowOpacity
                    )
                }
                .buttonStyle(.plain)
            } else {
                ProfileCardContents(
                    profile: profile,
                    rating: rating,
                    accessory: accessory == .disclosure ? .none : accessory,
                    expansion: expansion,
                    shadowOpacity: shadowOpacity
                )
            }
        }
        .overlay(alignment: .trailing) {
            if let switchAction {
                Button(action: switchAction) {
                    Label {
                        Text(.HomeProfileSwitch.homeProfileSwitchAction)
                    } icon: {
                        Image(systemName: "arrow.up.arrow.down")
                    }
                    .labelStyle(.iconOnly)
                    .foregroundStyle(.secondary)
                    .frame(width: 44, height: 44)
                    .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .padding(.trailing, 16)
            }
        }
        .simultaneousGesture(
            LongPressGesture().onEnded { _ in longPressAction?() },
            isEnabled: longPressAction != nil
        )
    }
}
