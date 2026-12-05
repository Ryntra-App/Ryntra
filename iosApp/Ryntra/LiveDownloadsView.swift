import RyntraShared
import SwiftUI
#if os(macOS)
import AppKit
#else
import UIKit
#endif

/// The whole screen given to one number: total downloads, ticking live the way realtime
/// subscriber counters do. The ticks between Modrinth's batched recounts are the shared
/// `LiveDownloadCounter`'s estimate; the real total replaces it on every refresh.
struct LiveDownloadsView: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    let projects: [Project]

    @State private var projectID: String?
    @State private var counter: LiveDownloadCounter?
    @State private var displayed: Int64 = 0
    @State private var followers: Int64 = 0
    @State private var isConnected = true
    @State private var areControlsVisible = true
    @State private var controlsTouch = 0
    @State private var isPulsing = false

    private var scopedProjects: [Project] {
        projects.filter { projectID == nil || $0.id == projectID }
    }

    var body: some View {
        ZStack {
            Color.ryntraBackground.ignoresSafeArea()

            VStack(spacing: 0) {
                liveBadge
                Text(displayed.formatted(.number))
                    .font(.system(size: 120, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .minimumScaleFactor(0.2)
                    .lineLimit(1)
                    .contentTransition(.numericText())
                    .padding(.top, 18)
                    .padding(.horizontal, 24)
                    .accessibilityAddTraits(.updatesFrequently)
                Text(NSLocalizedString("downloads", comment: "Live counter unit"))
                    .font(.title2)
                    .foregroundStyle(.secondary)
                HStack(spacing: 20) {
                    Text(String.localizedStringWithFormat(
                        NSLocalizedString("+%@ this session", comment: "Live counter session gain"),
                        (counter?.sessionGain ?? 0).formatted(.number)
                    ))
                    .foregroundStyle(Color.ryntraGreen)
                    .fontWeight(.semibold)
                    Text(String.localizedStringWithFormat(
                        NSLocalizedString("%@ followers", comment: "Live counter followers"),
                        followers.formatted(.number)
                    ))
                    .foregroundStyle(.secondary)
                }
                .font(.headline)
                .padding(.top, 28)
            }

            if areControlsVisible {
                controls.transition(.opacity)
            }
        }
        .contentShape(Rectangle())
        .onTapGesture {
            withAnimation(.easeInOut(duration: 0.2)) { areControlsVisible.toggle() }
            controlsTouch += 1
        }
        .task(id: projectID) { await run() }
        .task(id: controlsTouch) {
            try? await Task.sleep(nanoseconds: 3_500_000_000)
            withAnimation(.easeInOut(duration: 0.3)) { areControlsVisible = false }
        }
        .onAppear { keepAwake(true) }
        .onDisappear { keepAwake(false) }
#if os(macOS)
        // A Mac sheet sizes itself to its content; give the number room
        .frame(minWidth: 720, minHeight: 480)
#else
        .statusBarHidden()
        .persistentSystemOverlays(.hidden)
#endif
    }

    private var liveBadge: some View {
        HStack(spacing: 8) {
            Circle()
                .fill(isConnected ? Color.red : Color.secondary)
                .frame(width: 10, height: 10)
                .opacity(isConnected && isPulsing && !reduceMotion ? 0.25 : 1)
                .animation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true), value: isPulsing)
                .onAppear { isPulsing = true }
            Text(isConnected
                ? NSLocalizedString("LIVE", comment: "Live counter badge")
                : NSLocalizedString("Reconnecting", comment: "Live counter badge"))
                .font(.headline.weight(.bold))
                .foregroundStyle(isConnected ? Color.red : Color.secondary)
        }
    }

    private var controls: some View {
        VStack {
            HStack {
                Menu {
                    Button(NSLocalizedString("All projects", comment: "Live counter scope")) { projectID = nil }
                    ForEach(projects.sorted { $0.downloads > $1.downloads }, id: \.id) { project in
                        Button(project.title) { projectID = project.id }
                    }
                } label: {
                    Label(
                        projects.first { $0.id == projectID }?.title
                            ?? NSLocalizedString("All projects", comment: "Live counter scope"),
                        systemImage: "chevron.down"
                    )
                    .labelStyle(.titleAndIcon)
                }
                .menuStyle(.button)
                .buttonStyle(.bordered)
                .fixedSize()
                Spacer()
                Button {
                    dismiss()
                } label: {
                    Image(systemName: "xmark")
                        .font(.headline)
                        .frame(width: 36, height: 36)
                }
                .buttonStyle(.bordered)
                // A capsule on a square frame is a circle; .circle itself needs iOS 17.
                .buttonBorderShape(.capsule)
                .keyboardShortcut(.cancelAction)
                .accessibilityLabel(NSLocalizedString("Close live counter", comment: "Live counter close"))
            }
            Spacer()
            Text(NSLocalizedString(
                "Modrinth recounts downloads in batches; in between, the count ticks on from your recent download rate and corrects itself on each recount.",
                comment: "Live counter explanation"
            ))
            .font(.footnote)
            .foregroundStyle(.secondary)
            .multilineTextAlignment(.center)
        }
        .padding(16)
    }

    /// Three loops for the life of the screen: the rate from analytics, the real total from
    /// Modrinth, and the estimated ticks in between
    @MainActor private func run() async {
        let initial = scopedProjects.reduce(Int64(0)) { $0 + $1.downloads }
        let counter = LiveDownloadCounter(initialTotal: initial, ratePerSecond: 0)
        self.counter = counter
        displayed = initial
        followers = scopedProjects.reduce(Int64(0)) { $0 + $1.followers }
        let scope = projectID
        let constants = LiveDownloadCounter.companion

        await withTaskGroup(of: Void.self) { group in
            group.addTask { @MainActor in
                while !Task.isCancelled {
                    if let rate = try? await model.loadLiveDownloadRate(projectID: scope) {
                        counter.updateRate(perSecond: rate)
                    }
                    try? await Task.sleep(nanoseconds: UInt64(constants.RATE_REFRESH_MILLIS) * 1_000_000)
                }
            }
            group.addTask { @MainActor in
                while !Task.isCancelled {
                    if let totals = try? await model.loadLiveTotals(projectID: scope) {
                        isConnected = true
                        let next = counter.confirm(actualTotal: totals.downloads)
                        withAnimation(rollAnimation) { displayed = next }
                        followers = totals.followers
                    } else {
                        isConnected = false
                    }
                    try? await Task.sleep(nanoseconds: UInt64(constants.REFRESH_MILLIS) * 1_000_000)
                }
            }
            group.addTask { @MainActor in
                while !Task.isCancelled {
                    if let wait = counter.nextTickDelayMillis() {
                        try? await Task.sleep(nanoseconds: UInt64(wait.int64Value) * 1_000_000)
                        guard !Task.isCancelled else { return }
                        let next = counter.tick()
                        withAnimation(rollAnimation) { displayed = next }
                    } else {
                        // Nothing to estimate yet, or the estimate leads; wait for the next recount
                        try? await Task.sleep(nanoseconds: 1_000_000_000)
                    }
                }
            }
        }
    }

    private var rollAnimation: Animation? {
        reduceMotion ? nil : .spring(response: 0.45, dampingFraction: 0.9)
    }

    private func keepAwake(_ isAwake: Bool) {
#if os(macOS)
        if isAwake {
            Self.activity = ProcessInfo.processInfo.beginActivity(
                options: .idleDisplaySleepDisabled,
                reason: "Showing the live download counter"
            )
        } else if let activity = Self.activity {
            ProcessInfo.processInfo.endActivity(activity)
            Self.activity = nil
        }
#else
        UIApplication.shared.isIdleTimerDisabled = isAwake
#endif
    }

#if os(macOS)
    private static var activity: NSObjectProtocol?
#endif
}
