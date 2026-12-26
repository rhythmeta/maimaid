import SwiftUI
import SwiftData

// The dashboard coordinates all home sections and their shared navigation state.
// swiftlint:disable:next type_body_length
struct HomeView: View {
    @Environment(\.modelContext) private var modelContext
    @Query private var configs: [SyncConfig]
    @Query private var songs: [Song]
    @Query(sort: \UserProfile.createdAt) private var profiles: [UserProfile]
    @Query private var allScores: [Score]
    @AppStorage(UserDefaultsKeys.didPerformInitialSync) private var didPerformInitialSync = false
    @AppStorage(AppStorageKeys.didShowOnboarding) private var didShowOnboarding = false

    @State private var profileEditMode: UserProfileEditView.Mode?
    @State private var isSwitchingProfile = false
    @State private var showingOnboarding = false
    @State private var standardB50Rating: HomeProfileRating?

    // Cache invalidation: track fingerprints to avoid redundant recalculation
    @State private var cachedScoreFingerprint = ""
    @State private var lastB50Fingerprint = ""
    @State private var hasComputedB50 = false
    @State private var b50UpdateTask: Task<Void, Never>?

    private var config: SyncConfig? { configs.first }
    private var activeProfile: UserProfile? { profiles.first(where: \.isActive) }

    private var currentB35Count: Int {
        activeProfile?.b35Count ?? config?.b35Count ?? 35
    }

    private var currentB15Count: Int {
        activeProfile?.b15Count ?? config?.b15Count ?? 15
    }

    private var totalB50Count: Int {
        currentB35Count + currentB15Count
    }

    private var displayRating: Int {
        guard let activeProfile else { return 0 }
        return HomeProfileRating.display(profileID: activeProfile.id, calculated: standardB50Rating)
    }

    /// Generates a lightweight fingerprint to detect changes relevant to B50 calculation.
    private func b50Fingerprint(scoreFingerprint: String) -> String {
        let songCount = songs.count
        let version = activeProfile?.preferredVersion ?? "auto"
        let profileId = activeProfile?.id.uuidString ?? "none"
        let server = activeProfile?.server ?? "jp"
        return "\(songCount)_\(version)_\(profileId)_\(server)_\(scoreFingerprint)"
    }

    let columns = [
        GridItem(.flexible(), spacing: 16),
        GridItem(.flexible(), spacing: 16)
    ]

    var body: some View {
        NavigationStack {
            HomeDashboardLifecycleView(
                songsCount: songs.count,
                didPerformInitialSync: didPerformInitialSync,
                scoreCount: allScores.count,
                activeB15Count: activeProfile?.b15Count,
                activeB35Count: activeProfile?.b35Count,
                configuredB15Count: config?.b15Count,
                configuredB35Count: config?.b35Count,
                activeProfileID: activeProfile?.id,
                activeServer: activeProfile?.server,
                onAppear: evaluateOnboardingGate,
                onSongsCountChanged: {
                    evaluateOnboardingGate()
                    scheduleB50Update()
                },
                onInitialSyncChanged: evaluateOnboardingGate,
                onTask: {
                    refreshScoreFingerprintCache()
                    await updateB50IfNeeded()
                },
                onScoresCountChanged: {
                    refreshScoreFingerprintCache()
                    scheduleB50Update()
                },
                onScoresChanged: { notification in
                    if let changedProfileID = notification.object as? UUID,
                       changedProfileID != activeProfile?.id {
                        return
                    }
                    refreshScoreFingerprintCache()
                    scheduleB50Update()
                },
                onCatalogChanged: {
                    hasComputedB50 = false
                    scheduleB50Update()
                },
                onB50ConfigurationChanged: scheduleB50Update,
                onActiveProfileChanged: {
                    refreshScoreFingerprintCache()
                    scheduleB50Update()
                },
                onDisappear: {
                    b50UpdateTask?.cancel()
                },
                content: {
                    HomeDashboardView(
                        profileEditMode: $profileEditMode,
                        showingOnboarding: $showingOnboarding,
                        didShowOnboarding: $didShowOnboarding,
                        isSwitchingProfile: $isSwitchingProfile,
                        profiles: profiles,
                        activeProfile: activeProfile,
                        rating: displayRating
                    ) {
                        VStack(spacing: 16) {
                            bestTableButton
                            functionGrid
                        }
                    }
                }
            )
            .homeDestinations()
            .onChange(of: activeProfile?.gameVersion) { _, _ in
                scheduleB50Update()
            }
            .onChange(of: isSwitchingProfile) { _, isSwitching in
                if isSwitching {
                    b50UpdateTask?.cancel()
                } else {
                    refreshScoreFingerprintCache()
                    scheduleB50Update()
                }
            }
        }
    }

    private func evaluateOnboardingGate() {
        let hasLocalStaticData = !songs.isEmpty

        // Fallback for existing users: if they already have local song data, treat initial sync as completed.
        if !didPerformInitialSync && hasLocalStaticData {
            didPerformInitialSync = true
            didShowOnboarding = true
        }

        let shouldRequireInitialDownload = !didPerformInitialSync && !hasLocalStaticData

        if shouldRequireInitialDownload {
            showingOnboarding = true
        } else if showingOnboarding && !MaimaiDataFetcher.shared.isSyncing {
            showingOnboarding = false
        }
    }

    private func refreshScoreFingerprintCache() {
        guard !isSwitchingProfile else { return }
        cachedScoreFingerprint = makeScoreFingerprint(profileId: activeProfile?.id)
    }

    private func makeScoreFingerprint(profileId: UUID?) -> String {
        var scoreCount = 0
        var totalRate = 0.0
        var totalDxScore = 0
        var latestUpdate: TimeInterval = 0
        var fcFingerprint = 0

        for score in allScores where score.userProfileId == profileId {
            scoreCount += 1
            totalRate += score.rate
            totalDxScore += score.dxScore
            latestUpdate = max(latestUpdate, score.achievementDate.timeIntervalSince1970)
            for byte in (score.fc ?? "").utf8 {
                fcFingerprint = fcFingerprint &* 31 &+ Int(byte)
            }
        }

        let normalizedRate = Int((totalRate * 10_000).rounded())
        return "\(scoreCount)_\(normalizedRate)_\(totalDxScore)_\(Int(latestUpdate))_\(fcFingerprint)"
    }

    private func scheduleB50Update() {
        b50UpdateTask?.cancel()
        guard !isSwitchingProfile else { return }
        b50UpdateTask = Task { @MainActor in
            await updateB50IfNeeded()
        }
    }

    private func updateB50IfNeeded() async {
        guard !isSwitchingProfile else { return }
        let fingerprint = b50Fingerprint(scoreFingerprint: cachedScoreFingerprint)
        guard !hasComputedB50 || fingerprint != lastB50Fingerprint else { return }

        // Small delay to avoid competing with navigation animations.
        try? await Task.sleep(for: .milliseconds(100))
        guard !Task.isCancelled, !isSwitchingProfile else { return }

        // Re-check after sleep in case state changed while this task was suspended.
        guard b50Fingerprint(scoreFingerprint: cachedScoreFingerprint) == fingerprint else { return }

        let profileId = activeProfile?.id
        let server = activeProfile.flatMap { GameServer(rawValue: $0.server) }
        let scoreMap = await RatingUtils.fetchScoreMap(context: modelContext)
        guard !Task.isCancelled, b50Fingerprint(scoreFingerprint: cachedScoreFingerprint) == fingerprint else { return }
        guard !scoreMap.isEmpty else {
            standardB50Rating = nil
            lastB50Fingerprint = fingerprint
            hasComputedB50 = true
            return
        }

        // Defer chart prefetching until there are scores to rate.
        var descriptor = FetchDescriptor<Song>()
        descriptor.relationshipKeyPathsForPrefetching = [\Song.sheets]
        let catalog = (try? modelContext.fetch(descriptor)) ?? songs
        let serverVersion = activeProfile?.preferredVersion
            ?? server.flatMap { ServerVersionService.shared.latestVersion(for: $0, songs: catalog) }
        let input = await catalog.toCalculationInput(
            userProfileId: profileId, server: server, preloadedScores: scoreMap,
            constantMode: .server, selectedVersion: serverVersion,
            hasVersionOverride: activeProfile?.preferredVersion != nil
        )

        guard !Task.isCancelled else { return }

        let total = await Task.detached(priority: .userInitiated) {
            await RatingUtils.calculateB50(
                input: input,
                b35Count: 35,
                b15Count: 15,
                latestVersion: serverVersion
            ).total
        }.value

        guard !Task.isCancelled, b50Fingerprint(scoreFingerprint: cachedScoreFingerprint) == fingerprint else { return }

        standardB50Rating = profileId.map { HomeProfileRating(profileID: $0, total: total) }
        lastB50Fingerprint = fingerprint
        hasComputedB50 = true
    }

    // MARK: - Subviews

    private var bestTableButton: some View {
        NavigationLink(value: HomeDestination.best) {
            HStack {
                Image(systemName: "trophy.fill")
                    .font(.system(size: 20))
                    .foregroundStyle(.orange)

                VStack(alignment: .leading, spacing: 2) {
                    Text("home.bestTable.button.title \(totalB50Count)")
                        .font(.system(size: 16, weight: .bold))
                    Text("home.bestTable.button.subtitle \(currentB35Count) \(currentB15Count)")
                        .font(.system(size: 11))
                        .foregroundStyle(.secondary)
                }

                Spacer()

                Image(systemName: "chevron.right")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(.secondary.opacity(0.5))
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 14)
            .background(Color.orange.opacity(0.1), in: RoundedRectangle(cornerRadius: 16))
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(Color.orange.opacity(0.2), lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }

    private var functionGrid: some View {
        LazyVGrid(columns: columns, spacing: 16) {
            NavigationLink(value: HomeDestination.random) {
                functionCard(
                    icon: "dice.fill",
                    title: "home.randomSong.title",
                    subtitle: "home.randomSong.subtitle",
                    gradient: [Color.purple, Color.pink]
                )
            }
            .buttonStyle(.plain)

            NavigationLink(value: HomeDestination.recommendations) {
                functionCard(
                    icon: "sparkles",
                    title: "home.recommendation.title",
                    subtitle: "home.recommendation.subtitle",
                    gradient: [Color.orange, Color.red]
                )
            }
            .buttonStyle(.plain)

            NavigationLink(value: HomeDestination.scoreQuery) {
                functionCard(
                    icon: "list.bullet.rectangle.portrait.fill",
                    title: "home.scoreQuery.title",
                    subtitle: "home.scoreQuery.subtitle",
                    gradient: [Color.indigo, Color.purple]
                )
            }
            .buttonStyle(.plain)

            NavigationLink(value: HomeDestination.constantTable) {
                functionCard(
                    icon: "square.and.arrow.up.on.square.fill",
                    title: "home.constantTableExport.title",
                    subtitle: "home.constantTableExport.subtitle",
                    gradient: [Color.pink, Color.orange]
                )
            }
            .buttonStyle(.plain)

            NavigationLink(value: HomeDestination.plates) {
                functionCard(
                    icon: "chart.bar.xaxis",
                    title: "home.plateProgress.title",
                    subtitle: "home.plateProgress.subtitle",
                    gradient: [Color.green, Color.blue]
                )
            }
            .buttonStyle(.plain)

            NavigationLink(value: HomeDestination.dan) {
                functionCard(
                    icon: "checkmark.seal.fill",
                    title: "home.dan.title",
                    subtitle: "home.dan.subtitle",
                    gradient: [Color.red, Color.orange]
                )
            }
            .buttonStyle(.plain)

            NavigationLink(value: HomeDestination.aliases) {
                functionCard(
                    icon: "person.3.sequence.fill",
                    title: "home.communityAlias.title",
                    subtitle: "home.communityAlias.subtitle",
                    gradient: [Color.teal, Color.green]
                )
            }
            .buttonStyle(.plain)

            NavigationLink(value: HomeDestination.collections) {
                functionCard(
                    icon: "rectangle.stack.fill",
                    title: "home_collections",
                    subtitle: "home_collections_subtitle",
                    gradient: [Color.orange, Color.green]
                )
            }
            .buttonStyle(.plain)

            NavigationLink(value: HomeDestination.collectibles) {
                functionCard(
                    icon: "rectangle.stack.badge.person.crop.fill",
                    title: "home_collectibles",
                    subtitle: "home_collectibles_subtitle",
                    gradient: [.cyan, .indigo]
                )
            }
            .buttonStyle(.plain)
        }
    }
    private func functionCard(icon: String, title: LocalizedStringKey, subtitle: LocalizedStringKey, gradient: [Color])
        -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Image(systemName: icon)
                .font(.system(size: 28))
                .foregroundStyle(
                    LinearGradient(colors: gradient, startPoint: .topLeading, endPoint: .bottomTrailing)
                )
                .frame(width: 32, height: 32, alignment: .leading)

            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(.primary)

                Text(subtitle)
                    .font(.system(size: 12))
                    .foregroundStyle(.secondary)
                    .lineLimit(2)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 16))
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .stroke(Color.primary.opacity(0.05), lineWidth: 1)
        )
        .shadow(color: .black.opacity(0.02), radius: 8, x: 0, y: 4)
    }
}
