import SwiftUI

struct HomeDashboardView<Content: View>: View {
    @Binding var profileEditMode: UserProfileEditView.Mode?
    @Binding var showingOnboarding: Bool
    @Binding var didShowOnboarding: Bool
    @Binding var isSwitchingProfile: Bool
    let profiles: [UserProfile]
    let activeProfile: UserProfile?
    let rating: Int
    @ViewBuilder let content: Content

    var body: some View {
        HomeProfileSwitcher(
            isSwitchingProfile: $isSwitchingProfile,
            profiles: profiles,
            activeProfile: activeProfile,
            rating: rating,
            onEdit: editProfile
        ) {
            content
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle("home.title")
        .sheet(item: $profileEditMode) { mode in
            NavigationStack {
                UserProfileEditView(mode: mode)
            }
        }
        .sheet(isPresented: $showingOnboarding) {
            FirstLaunchView(onCompleted: {
                didShowOnboarding = true
                showingOnboarding = false
            })
            .presentationDetents([.large])
            .presentationDragIndicator(.hidden)
            .interactiveDismissDisabled(true)
        }
    }

    private func editProfile() {
        profileEditMode = activeProfile.map { .edit($0.id) } ?? .create
    }
}
