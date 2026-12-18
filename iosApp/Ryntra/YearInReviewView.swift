import RyntraShared
import SwiftUI
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

/// The year in review: loads the whole year, then plays it as full-screen stories.
struct YearInReviewView: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var systemReduceMotion
    @AppStorage("reduceMotion") private var appReduceMotion = false

    let year: Int

    @State private var recap: YearInReview?
    @State private var hasFailed = false
    @State private var attempt = 0

    private var isAnimated: Bool { !systemReduceMotion && !appReduceMotion }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            if let recap {
                RecapStoryPlayer(recap: recap, isAnimated: isAnimated) { dismiss() }
                    .transition(.opacity)
            } else if hasFailed {
                failure.transition(.opacity)
            } else {
                loading.transition(.opacity)
            }
        }
        .animation(.easeInOut(duration: 0.4), value: recap == nil)
        .animation(.easeInOut(duration: 0.4), value: hasFailed)
        .preferredColorScheme(.dark)
#if os(macOS)
        .frame(width: 440, height: 780)
#endif
        .task(id: attempt) {
            hasFailed = false
            do {
                recap = try await model.loadYearInReview(year: year)
            } catch {
                hasFailed = true
            }
        }
    }

    private var loading: some View {
        ZStack {
            RecapBackdrop(palette: .intro, scene: .burst, isAnimated: isAnimated)
            VStack(spacing: 10) {
                Text(String(year))
                    .font(.system(size: 96, weight: .black))
                    .opacity(0.9)
                Text(NSLocalizedString("Gathering your year", comment: "Recap loading"))
                    .font(.system(size: 20, weight: .bold))
                Text(NSLocalizedString("Modrinth is asked about every month separately, so this takes a few seconds.", comment: "Recap loading"))
                    .font(.system(size: 15))
                    .opacity(0.7)
                    .multilineTextAlignment(.center)
                ProgressView().tint(.white).padding(.top, 12)
            }
            .foregroundStyle(.white)
            .padding(32)
        }
    }

    private var failure: some View {
        ZStack {
            RecapBackdrop(palette: .topProject, scene: .spotlight, isAnimated: isAnimated)
            VStack(alignment: .leading, spacing: 12) {
                Text(NSLocalizedString("Could not load the whole year", comment: "Recap error"))
                    .font(.system(size: 28, weight: .black))
                Text(NSLocalizedString("Modrinth did not answer for every month. Nothing is shown rather than a year with gaps in it.", comment: "Recap error"))
                    .font(.system(size: 16))
                    .opacity(0.78)
                HStack(spacing: 12) {
                    Button(NSLocalizedString("Retry", comment: "Retry action")) { attempt += 1 }
                        .buttonStyle(RecapPillButtonStyle(isPrimary: true))
                    Button(NSLocalizedString("Close", comment: "Recap close")) { dismiss() }
                        .buttonStyle(RecapPillButtonStyle(isPrimary: false))
                }
                .padding(.top, 12)
            }
            .foregroundStyle(RecapPalette.topProject.ink)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(32)
        }
    }
}

/// Plays the stories like the year-end recaps in music apps: segments fill at the top, a
/// tap on the right or left third moves on or back, holding pauses and a swipe down closes.
/// The summary at the end waits instead of timing out.
private struct RecapStoryPlayer: View {
    let recap: YearInReview
    let isAnimated: Bool
    let onClose: () -> Void

    @State private var index = 0
    @State private var replays = 0
    @State private var progress: Double = 0
    @State private var isPaused = false
    @State private var pull: CGFloat = 0
    @State private var pressStart: Date?

    @State private var isHintShown = false

    private var stories: [RecapStory] { RecapStory.stories(for: recap) }
    private var story: RecapStory { stories[min(index, stories.count - 1)] }

    var body: some View {
        GeometryReader { proxy in
            ZStack(alignment: .top) {
                ZStack {
                    RecapBackdrop(palette: story.palette, scene: story.scene, isAnimated: isAnimated)
                    if story == .summary {
                        RecapSummaryStory(recap: recap, isAnimated: isAnimated) { restart() }
                    } else {
                        RecapStoryPage(story: story, recap: recap, isAnimated: isAnimated)
                    }
                    if index == 0 {
                        pauseHint
                    }
                }
                .id("\(index)-\(replays)")
                .transition(isAnimated
                    ? .asymmetric(insertion: .opacity.combined(with: .scale(scale: 1.08)), removal: .opacity)
                    : .identity)

                chrome
            }
            .offset(y: pull)
            .scaleEffect(1 - min(pull / 140, 1) * 0.08)
            .contentShape(Rectangle())
            .gesture(storyGesture(width: proxy.size.width))
        }
        .modifier(RecapKeyboard(onNext: next, onPrevious: previous, onClose: onClose))
        .task(id: "\(index)-\(replays)-\(isPaused)") { await play() }
    }

    /// Tells first-time viewers that the stories can be held and tapped; it fades on its own.
    private var pauseHint: some View {
        VStack {
            Spacer()
            Text(NSLocalizedString("Hold to pause · tap to go on", comment: "Recap hint"))
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(.white)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(Color.black.opacity(0.45), in: Capsule())
                .opacity(isHintShown ? 1 : 0)
                .padding(.bottom, 22)
        }
        .allowsHitTesting(false)
        .task {
            try? await Task.sleep(nanoseconds: 1_500_000_000)
            withAnimation(.easeInOut(duration: 0.5)) { isHintShown = true }
            try? await Task.sleep(nanoseconds: 5_000_000_000)
            withAnimation(.easeInOut(duration: 0.7)) { isHintShown = false }
        }
    }

    private var chrome: some View {
        VStack(spacing: 4) {
            HStack(spacing: 4) {
                ForEach(0..<stories.count, id: \.self) { segment in
                    GeometryReader { bar in
                        Capsule().fill(story.palette.ink.opacity(0.28))
                            .overlay(alignment: .leading) {
                                Capsule().fill(story.palette.ink).frame(width: bar.size.width * fill(of: segment))
                            }
                    }
                    .frame(height: 3)
                }
            }
            HStack {
                Text("Ryntra · \(String(recap.year))")
                    .font(.system(size: 14, weight: .bold))
                Spacer()
                Button(action: onClose) {
                    Image(systemName: "xmark")
                        .font(.system(size: 17, weight: .bold))
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(NSLocalizedString("Close", comment: "Recap close"))
            }
        }
        .foregroundStyle(story.palette.ink)
        .animation(isAnimated ? .easeInOut(duration: 0.4) : nil, value: index)
        .padding(.horizontal, 14)
        .padding(.top, 8)
    }

    private func fill(of segment: Int) -> CGFloat {
        if segment < index { return 1 }
        if segment == index { return progress }
        return 0
    }

    private func storyGesture(width: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 0)
            .onChanged { value in
                if pressStart == nil {
                    pressStart = Date()
                    isPaused = true
                }
                pull = max(0, value.translation.height)
            }
            .onEnded { value in
                let heldFor = Date().timeIntervalSince(pressStart ?? Date())
                pressStart = nil
                isPaused = false
                if pull > 140 {
                    onClose()
                    return
                }
                let isTap = abs(value.translation.width) < 10 && abs(value.translation.height) < 10
                // A long hold is for reading; letting go of it should not skip the story
                if isTap && heldFor < 0.3 {
#if os(iOS)
                    UIImpactFeedbackGenerator(style: .light).impactOccurred()
#endif
                    if value.startLocation.x < width / 3 {
                        previous()
                    } else {
                        next()
                    }
                }
                withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) { pull = 0 }
            }
    }

    private func play() async {
        guard story != .summary, !isPaused else { return }
        let start = Date()
        let base = progress
        while !Task.isCancelled {
            let value = base + Date().timeIntervalSince(start) / duration(of: story)
            if value >= 1 {
                next()
                return
            }
            progress = value
            try? await Task.sleep(nanoseconds: 16_000_000)
        }
    }

    /// The first second or two is the build-up animation, so seven seconds left too little
    /// to read; lists get the longest.
    private func duration(of story: RecapStory) -> TimeInterval {
        switch story {
        case .intro: return 9
        case .ranking, .releases, .newProjects, .contributions: return 14
        default: return 11
        }
    }

    private func next() {
        guard index < stories.count - 1 else { return }
        progress = 0
        withAnimation(isAnimated ? .easeOut(duration: 0.5) : nil) { index += 1 }
    }

    private func previous() {
        progress = 0
        withAnimation(isAnimated ? .easeOut(duration: 0.5) : nil) {
            if index > 0 { index -= 1 } else { replays += 1 }
        }
    }

    private func restart() {
        progress = 0
        withAnimation(isAnimated ? .easeOut(duration: 0.5) : nil) {
            index = 0
            replays += 1
        }
    }
}

/// Arrow keys, space and Escape on the Mac, where nobody taps the screen.
private struct RecapKeyboard: ViewModifier {
    let onNext: () -> Void
    let onPrevious: () -> Void
    let onClose: () -> Void

    func body(content: Content) -> some View {
#if os(macOS)
        content
            .focusable()
            .focusEffectDisabled()
            .onKeyPress(.rightArrow) { onNext(); return .handled }
            .onKeyPress(.space) { onNext(); return .handled }
            .onKeyPress(.leftArrow) { onPrevious(); return .handled }
            .onExitCommand(perform: onClose)
#else
        content
#endif
    }
}

/// The last story: the year as a 9:16 poster, which is also exactly the image that gets
/// shared, sized for a story on any network. Earnings are the one figure people often
/// keep to themselves, so they can be taken off the poster before it goes out.
private struct RecapSummaryStory: View {
    let recap: YearInReview
    let isAnimated: Bool
    let onReplay: () -> Void

    @State private var avatar: Data?
    @State private var topIcon: Data?
    @State private var hasImages = false
    @State private var showsEarnings = true
    @State private var payload: ProjectShareCardPayload?

    private var hasEarnings: Bool { recap.isRevenueAvailable && recap.totals.revenue >= 0.01 }

    var body: some View {
        VStack(spacing: 12) {
            RecapPoster(
                recap: recap,
                avatar: avatar,
                topIcon: topIcon,
                showsEarnings: showsEarnings && hasEarnings,
                isAnimated: isAnimated
            )
            .aspectRatio(9 / 16, contentMode: .fit)
            .frame(maxWidth: 420, maxHeight: .infinity)
            .recapReveal(0, animated: isAnimated)
            if hasEarnings {
                Button {
                    withAnimation(.easeInOut(duration: 0.25)) { showsEarnings.toggle() }
                } label: {
                    Label(
                        showsEarnings
                            ? NSLocalizedString("Hide earnings", comment: "Recap poster")
                            : NSLocalizedString("Show earnings", comment: "Recap poster"),
                        systemImage: showsEarnings ? "eye" : "eye.slash"
                    )
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(
                        showsEarnings ? Color.white.opacity(0.12) : RecapPalette.summary.accent.opacity(0.22),
                        in: Capsule()
                    )
                }
                .buttonStyle(.plain)
                .recapReveal(1, animated: isAnimated)
            }
            HStack(spacing: 12) {
                if let payload {
                    ShareLink(
                        item: payload,
                        preview: SharePreview(String(recap.year), image: payload.previewImage)
                    ) {
                        Label(NSLocalizedString("Share", comment: "Recap share"), systemImage: "square.and.arrow.up")
                    }
                    .buttonStyle(RecapPillButtonStyle(isPrimary: true))
                } else {
                    Label {
                        Text(NSLocalizedString("Share", comment: "Recap share"))
                    } icon: {
                        ProgressView().controlSize(.small).tint(.black)
                    }
                    .modifier(RecapPillLabel(isPrimary: true))
                    .opacity(0.7)
                }
                Button(action: onReplay) {
                    Label(NSLocalizedString("Watch again", comment: "Recap replay"), systemImage: "arrow.counterclockwise")
                }
                .buttonStyle(RecapPillButtonStyle(isPrimary: false))
            }
            .recapReveal(2, animated: isAnimated)
        }
        .padding(.horizontal, 20)
        .padding(.top, 64)
        .padding(.bottom, 20)
        .task(id: showsEarnings) { await preparePoster() }
    }

    // ImageRenderer draws synchronously, so the avatar and icon are fetched up front;
    // the on-screen poster uses the same bytes so both always look the same.
    @MainActor
    private func preparePoster() async {
        if !hasImages {
            async let avatarData = recapImageData(recap.avatarUrl)
            async let iconData = recapImageData(recap.topProjects.first?.project.iconUrl)
            avatar = await avatarData
            topIcon = await iconData
            hasImages = true
        }
        payload = nil
        let poster = RecapPoster(
            recap: recap,
            avatar: avatar,
            topIcon: topIcon,
            showsEarnings: showsEarnings && hasEarnings,
            isAnimated: false
        )
        .frame(width: 360, height: 640)
        .environment(\.colorScheme, .dark)
        let renderer = ImageRenderer(content: poster)
        // 1080 by 1920, the size stories are posted at
        renderer.scale = 3
        guard let cgImage = renderer.cgImage else { return }
#if canImport(UIKit)
        guard let data = UIImage(cgImage: cgImage).pngData() else { return }
#else
        guard let data = NSBitmapImageRep(cgImage: cgImage).representation(using: .png, properties: [:]) else { return }
#endif
        payload = ProjectShareCardPayload(data: data, filename: "ryntra-\(recap.year).png")
    }
}

private struct RecapPoster: View {
    let recap: YearInReview
    let avatar: Data?
    let topIcon: Data?
    let showsEarnings: Bool
    let isAnimated: Bool

    private let palette = RecapPalette.summary

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(NSLocalizedString("Year in review", comment: "Recap kicker").uppercased())
                .font(.system(size: 12, weight: .black))
                .tracking(2.2)
                .foregroundStyle(palette.accent)
            Text(String(recap.year))
                .font(.system(size: 84, weight: .black))
                .tracking(-4)
                .foregroundStyle(LinearGradient(colors: [.white, palette.accent], startPoint: .topLeading, endPoint: .bottomTrailing))
                .lineLimit(1)
                .minimumScaleFactor(0.5)
            HStack(spacing: 10) {
                posterImage(avatar)
                    .frame(width: 30, height: 30)
                    .clipShape(Circle())
                Text(recap.username).font(.system(size: 17, weight: .bold)).lineLimit(1)
            }
            .padding(.top, 4)
            Spacer(minLength: 12)
            if let top = recap.topProjects.first {
                HStack(spacing: 12) {
                    posterImage(topIcon)
                        .frame(width: 46, height: 46)
                        .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(NSLocalizedString("Project of the year", comment: "Recap kicker").uppercased())
                            .font(.system(size: 10, weight: .black))
                            .tracking(1.6)
                            .foregroundStyle(palette.accent)
                        Text(top.project.title).font(.system(size: 18, weight: .bold)).lineLimit(1)
                    }
                    Spacer(minLength: 0)
                }
                .modifier(RecapPosterPanel())
                .padding(.bottom, 10)
            }
            let stats = summaryStats
            VStack(spacing: 12) {
                ForEach(Array(stride(from: 0, to: stats.count, by: 2)), id: \.self) { start in
                    HStack(alignment: .top) {
                        ForEach(start..<min(start + 2, stats.count), id: \.self) { item in
                            VStack(alignment: .leading, spacing: 2) {
                                Text(stats[item].value).font(.system(size: 23, weight: .black)).lineLimit(1).minimumScaleFactor(0.6)
                                Text(stats[item].label).font(.system(size: 12)).opacity(0.68).lineLimit(1)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        if start + 1 >= stats.count { Spacer().frame(maxWidth: .infinity) }
                    }
                }
            }
            .modifier(RecapPosterPanel())
            Text("Ryntra · ryntra.sawiq.org")
                .font(.system(size: 11, weight: .medium))
                .opacity(0.6)
                .padding(.top, 12)
        }
        .foregroundStyle(.white)
        .padding(22)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background { RecapBackdrop(palette: palette, scene: .poster, isAnimated: isAnimated) }
        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).stroke(Color.white.opacity(0.16), lineWidth: 1))
    }

    @ViewBuilder
    private func posterImage(_ data: Data?) -> some View {
        if let data, let image = ryntraImage(data: data) {
            image.resizable().scaledToFill()
        } else {
            Color.white.opacity(0.16)
        }
    }

    /// Every figure the year actually has, in the order they matter, six at most.
    private var summaryStats: [(label: String, value: String)] {
        var stats: [(label: String, value: String)] = [
            (NSLocalizedString("Downloads", comment: "Recap stat"), recapCount(recap.totals.downloads)),
        ]
        if recap.totals.views > 0 {
            stats.append((NSLocalizedString("Page views", comment: "Recap stat"), recapCount(recap.totals.views)))
        }
        if let best = recap.busiestMonth {
            stats.append((NSLocalizedString("Best month", comment: "Recap stat"), recapMonthName(Int(best.month))))
        }
        if let releases = recap.releases {
            stats.append((NSLocalizedString("Versions", comment: "Recap stat"), recapCount(Double(releases.versionCount))))
        }
        if !recap.newProjects.isEmpty {
            stats.append((NSLocalizedString("New projects", comment: "Recap stat"), String(recap.newProjects.count)))
        }
        if showsEarnings {
            stats.append((NSLocalizedString("Earned", comment: "Recap stat"), recapCurrency(recap.totals.revenue)))
        }
        if recap.followers > 0 {
            stats.append((NSLocalizedString("Followers today", comment: "Recap stat"), recapCount(Double(recap.followers))))
        }
        return Array(stats.prefix(6))
    }
}

/// A dark glass panel, so the figures stay readable over the brightest part of the scene.
private struct RecapPosterPanel: ViewModifier {
    func body(content: Content) -> some View {
        content
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.black.opacity(0.42), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(Color.white.opacity(0.08), lineWidth: 1))
    }
}

private func recapImageData(_ value: String?) async -> Data? {
    guard let value, let url = URL(string: value),
          let result = try? await URLSession.shared.data(from: url) else { return nil }
    let (data, response) = result
    if let response = response as? HTTPURLResponse, !(200..<300).contains(response.statusCode) {
        return nil
    }
    return data.count <= 8 * 1024 * 1024 ? data : nil
}

private struct RecapPillLabel: ViewModifier {
    let isPrimary: Bool

    func body(content: Content) -> some View {
        content
            .font(.system(size: 16, weight: .bold))
            .foregroundStyle(isPrimary ? Color.black : Color.white)
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
            .background(isPrimary ? Color.white : Color.white.opacity(0.16), in: Capsule())
    }
}

private struct RecapPillButtonStyle: ButtonStyle {
    let isPrimary: Bool

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .modifier(RecapPillLabel(isPrimary: isPrimary))
            .opacity(configuration.isPressed ? 0.75 : 1)
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
    }
}

/// The year the dashboard offers a story for today: December's own, and last year's
/// through January. Nil the rest of the year.
func currentRecapYear() -> Int? {
    let parts = Calendar.current.dateComponents([.year, .month, .day], from: Date())
    let today = String(format: "%04ld-%02ld-%02ld", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    guard YearInReviewKt.isRecapSeason(today: today) else { return nil }
    return Int(YearInReviewKt.recapYearFor(today: today))
}

struct RecapBanner: View {
    let year: Int
    let action: () -> Void
    @Environment(\.accessibilityReduceMotion) private var systemReduceMotion
    @AppStorage("reduceMotion") private var appReduceMotion = false

    var body: some View {
        Button(action: action) {
            HStack(spacing: 16) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(NSLocalizedString("Year in review", comment: "Recap kicker").uppercased())
                        .font(.system(size: 12, weight: .black))
                        .tracking(2)
                        .foregroundStyle(RecapPalette.intro.accent)
                    Text(String.localizedStringWithFormat(NSLocalizedString("Your %d in review", comment: "Recap banner"), year))
                        .font(.system(size: 26, weight: .black))
                    Text(NSLocalizedString("Downloads, releases and the projects that carried your year", comment: "Recap banner"))
                        .font(.system(size: 14))
                        .opacity(0.78)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "arrow.right")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundStyle(.black)
                    .frame(width: 44, height: 44)
                    .background(Color.white, in: Circle())
            }
            .foregroundStyle(.white)
            .padding(20)
            .background { RecapBackdrop(palette: .intro, scene: .burst, isAnimated: !systemReduceMotion && !appReduceMotion) }
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        }
        .buttonStyle(.plain)
    }
}
