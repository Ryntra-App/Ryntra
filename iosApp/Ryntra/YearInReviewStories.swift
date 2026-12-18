import RyntraShared
import SwiftUI

/// A strong ease-out: figures race up and then settle.
let recapEaseOut = Animation.timingCurve(0.16, 1, 0.3, 1, duration: 0.9)

/// Fades and lifts a line into place a few beats after its story appears.
private struct RecapReveal: ViewModifier {
    let order: Int
    let isAnimated: Bool
    @State private var isShown = false

    func body(content: Content) -> some View {
        content
            .opacity(isShown || !isAnimated ? 1 : 0)
            .offset(y: isShown || !isAnimated ? 0 : 36)
            .scaleEffect(isShown || !isAnimated ? 1 : 0.94)
            .onAppear {
                guard isAnimated else { return }
                withAnimation(recapEaseOut.delay(0.18 + Double(order) * 0.14)) { isShown = true }
            }
    }
}

extension View {
    func recapReveal(_ order: Int, animated: Bool) -> some View {
        modifier(RecapReveal(order: order, isAnimated: animated))
    }
}

/// Animates its number between values; SwiftUI interpolates `animatableData` frame by frame.
private struct CountingText: View, Animatable {
    var value: Double
    let format: (Double) -> String

    var animatableData: Double {
        get { value }
        set { value = newValue }
    }

    var body: some View {
        Text(format(value))
    }
}

/// Counts up from zero to the story's main figure, then shows it exactly.
struct CountUpText: View {
    let target: Double
    let format: (Double) -> String
    let delay: Double
    let isAnimated: Bool
    @State private var shown: Double = 0

    var body: some View {
        CountingText(value: isAnimated ? shown : target, format: format)
            .monospacedDigit()
            .onAppear {
                guard isAnimated else { return }
                withAnimation(.timingCurve(0.16, 1, 0.3, 1, duration: 1.8).delay(delay)) { shown = target }
            }
    }
}

enum RecapStory: CaseIterable {
    case intro, downloads, rhythm, topProject, ranking, reach, releases, newProjects, contributions, earnings, summary

    var scene: RecapScene {
        switch self {
        case .intro: return .burst
        case .downloads: return .arrows
        case .rhythm: return .waves
        case .topProject: return .spotlight
        case .ranking: return .podium
        case .reach: return .ripples
        case .releases, .contributions: return .blocks
        case .newProjects, .summary: return .confetti
        case .earnings: return .orbits
        }
    }

    var palette: RecapPalette {
        switch self {
        case .intro: return .intro
        case .downloads: return .downloads
        case .rhythm: return .rhythm
        case .topProject: return .topProject
        case .ranking: return .ranking
        case .reach: return .reach
        case .releases: return .releases
        case .newProjects: return .newProjects
        case .contributions: return .contributions
        case .earnings: return .earnings
        case .summary: return .summary
        }
    }

    /// The stories this year has figures for; the rest are left out rather than shown empty.
    static func stories(for recap: YearInReview) -> [RecapStory] {
        allCases.filter { story in
            switch story {
            case .intro, .summary: return true
            case .downloads: return recap.totals.downloads > 0
            case .rhythm: return recap.months.count >= 2 && recap.busiestMonth != nil
            case .topProject: return !recap.topProjects.isEmpty
            case .ranking: return recap.topProjects.count >= 3
            case .reach: return recap.totals.views > 0
            case .releases: return recap.releases != nil
            case .newProjects: return !recap.newProjects.isEmpty
            case .contributions: return !recap.contributions.isEmpty
            case .earnings: return recap.isRevenueAvailable && recap.totals.revenue >= 0.01
            }
        }
    }
}

struct RecapStoryPage: View {
    let story: RecapStory
    let recap: YearInReview
    let isAnimated: Bool

    private var palette: RecapPalette { story.palette }
    private var year: Int { Int(recap.year) }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Spacer(minLength: 0)
            content
            Spacer(minLength: 0)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .padding(.horizontal, 28)
        .padding(.top, 72)
        .padding(.bottom, 56)
        .foregroundStyle(palette.ink)
    }

    @ViewBuilder
    private var content: some View {
        switch story {
        case .intro: intro
        case .downloads: downloads
        case .rhythm: rhythm
        case .topProject: topProject
        case .ranking: ranking
        case .reach: reach
        case .releases: releases
        case .newProjects: newProjects
        case .contributions: contributions
        case .earnings: earnings
        case .summary: EmptyView()
        }
    }

    private var intro: some View {
        VStack(alignment: .leading, spacing: 0) {
            kicker(NSLocalizedString("Year in review", comment: "Recap kicker"), order: 0)
            HStack(spacing: -6) {
                ForEach(Array(String(year).enumerated()), id: \.offset) { index, digit in
                    Text(String(digit))
                        .font(.system(size: 128, weight: .black))
                        .foregroundStyle(LinearGradient(
                            colors: [palette.ink, palette.shapes[index % palette.shapes.count]],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        ))
                        .recapReveal(1 + index, animated: isAnimated)
                }
            }
            .minimumScaleFactor(0.5)
            .lineLimit(1)
            .padding(.top, 8)
            HStack(spacing: 14) {
                RemoteImage(url: URL(string: recap.avatarUrl ?? "")) { image in
                    image.resizable().scaledToFill()
                } placeholder: {
                    Circle().fill(palette.ink.opacity(0.16))
                }
                .frame(width: 48, height: 48)
                .clipShape(Circle())
                Text(recap.username)
                    .font(.system(size: 22, weight: .bold))
                    .lineLimit(1)
            }
            .padding(.top, 28)
            .recapReveal(6, animated: isAnimated)
            headline(String.localizedStringWithFormat(NSLocalizedString("This was your %d on Modrinth", comment: "Recap intro"), year), order: 7)
            bodyText(recapPeriod(recap), order: 8)
        }
    }

    private var downloads: some View {
        VStack(alignment: .leading, spacing: 0) {
            kicker(String.localizedStringWithFormat(NSLocalizedString("Downloads in %d", comment: "Recap kicker"), year), order: 0)
            hero(recap.totals.downloads, format: recapCount, order: 1)
            headline(NSLocalizedString("times someone downloaded your work", comment: "Recap downloads"), order: 2)
            if let change = recap.downloadsChangePercent()?.doubleValue {
                changeBadge(change, order: 3)
            }
            let share = recap.shareOfLifetime
            if share >= 0.01 && share <= 0.99 {
                bodyText(String.localizedStringWithFormat(
                    NSLocalizedString("That is %@ of every download your projects have ever had.", comment: "Recap downloads"),
                    recapPercent(share)
                ), order: 4)
            }
        }
    }

    @ViewBuilder
    private var rhythm: some View {
        if let best = recap.busiestMonth {
            VStack(alignment: .leading, spacing: 0) {
                kicker(NSLocalizedString("Month by month", comment: "Recap kicker"), order: 0)
                headline(String.localizedStringWithFormat(
                    NSLocalizedString("%@ was your biggest month", comment: "Recap rhythm"),
                    recapMonthName(Int(best.month))
                ), order: 1)
                RecapMonthBars(months: recap.months, best: best.month, accent: palette.accent, ink: palette.ink, isAnimated: isAnimated)
                    .frame(height: 220)
                    .padding(.top, 32)
                    .recapReveal(2, animated: isAnimated)
                statLine(recapCount(best.downloads), NSLocalizedString("downloads in your best month", comment: "Recap rhythm"), order: 3)
                    .padding(.top, 28)
            }
        }
    }

    @ViewBuilder
    private var topProject: some View {
        if let top = recap.topProjects.first {
            VStack(alignment: .leading, spacing: 0) {
                kicker(NSLocalizedString("Project of the year", comment: "Recap kicker"), order: 0)
                RecapProjectIcon(project: top.project, size: 132)
                    .padding(.top, 24)
                    .recapReveal(1, animated: isAnimated)
                Text(top.project.title)
                    .font(.system(size: 40, weight: .black))
                    .lineLimit(2)
                    .minimumScaleFactor(0.6)
                    .padding(.top, 24)
                    .recapReveal(2, animated: isAnimated)
                statLine(recapCount(top.downloads), NSLocalizedString("downloads this year", comment: "Recap top project"), order: 3)
                if recap.topProjects.count > 1 {
                    bodyText(String.localizedStringWithFormat(
                        NSLocalizedString("%@ of all your downloads this year came from it.", comment: "Recap top project"),
                        recapPercent(top.share)
                    ), order: 4)
                }
            }
        }
    }

    private var ranking: some View {
        let leader = max(recap.topProjects.first?.downloads ?? 1, 1)
        return VStack(alignment: .leading, spacing: 0) {
            kicker(String.localizedStringWithFormat(NSLocalizedString("Your top %d", comment: "Recap kicker"), recap.topProjects.count), order: 0)
            headline(String.localizedStringWithFormat(NSLocalizedString("The projects that carried %d", comment: "Recap ranking"), year), order: 1)
            VStack(spacing: 10) {
                ForEach(Array(recap.topProjects.enumerated()), id: \.offset) { index, entry in
                    RecapRankingRow(
                        rank: index + 1,
                        entry: entry,
                        fraction: entry.downloads / leader,
                        accent: palette.accent,
                        ink: palette.ink,
                        delay: 0.7 + Double(index) * 0.16,
                        isAnimated: isAnimated
                    )
                    .recapReveal(2 + index, animated: isAnimated)
                }
            }
            .padding(.top, 24)
        }
    }

    private var reach: some View {
        VStack(alignment: .leading, spacing: 0) {
            kicker(NSLocalizedString("Reach", comment: "Recap kicker"), order: 0)
            hero(recap.totals.views, format: recapCount, order: 1)
            headline(NSLocalizedString("views on your project pages", comment: "Recap reach"), order: 2)
            if let previous = recap.previousTotals?.views, previous > 0 {
                changeBadge((recap.totals.views - previous) / previous * 100, order: 3)
            }
            if recap.playtimeHours >= 1 {
                statLine(recapCount(recap.playtimeHours), NSLocalizedString("hours played", comment: "Recap reach"), order: 4)
                    .padding(.top, 20)
            }
        }
    }

    @ViewBuilder
    private var releases: some View {
        if let releases = recap.releases {
            VStack(alignment: .leading, spacing: 0) {
                kicker(NSLocalizedString("Releases", comment: "Recap kicker"), order: 0)
                hero(Double(releases.versionCount), format: recapCount, order: 1)
                headline(NSLocalizedString("versions you uploaded this year", comment: "Recap releases"), order: 2)
                HStack(alignment: .top, spacing: 28) {
                    statLine(String(releases.projectCount), NSLocalizedString("projects updated", comment: "Recap releases"), order: 3)
                    if releases.gameVersionCount > 0 {
                        statLine(String(releases.gameVersionCount), NSLocalizedString("Minecraft versions supported", comment: "Recap releases"), order: 4)
                    }
                }
                .padding(.top, 20)
                if let project = releases.mostUpdated {
                    HStack(spacing: 12) {
                        RecapProjectIcon(project: project, size: 40)
                        Text(String.localizedStringWithFormat(
                            NSLocalizedString("%@ got the most love: %d versions", comment: "Recap releases"),
                            project.title,
                            Int(releases.mostUpdatedCount)
                        ))
                        .font(.system(size: 16, weight: .semibold))
                    }
                    .padding(.top, 24)
                    .recapReveal(5, animated: isAnimated)
                }
                RecapLoaderChips(loaders: Array(releases.loaders.prefix(6)), palette: palette, isAnimated: isAnimated)
                    .padding(.top, 20)
            }
        }
    }

    private var newProjects: some View {
        let shown = Array(recap.newProjects.prefix(4))
        let hidden = recap.newProjects.count - shown.count
        return VStack(alignment: .leading, spacing: 0) {
            kicker(String.localizedStringWithFormat(NSLocalizedString("New in %d", comment: "Recap kicker"), year), order: 0)
            hero(Double(recap.newProjects.count), format: recapCount, order: 1)
            headline(NSLocalizedString("new projects of yours came out this year", comment: "Recap new projects"), order: 2)
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(shown.enumerated()), id: \.offset) { index, entry in
                    HStack(spacing: 12) {
                        RecapProjectIcon(project: entry.project, size: 44)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(entry.project.title).font(.system(size: 17, weight: .bold)).lineLimit(1)
                            Text(String.localizedStringWithFormat(
                                NSLocalizedString("%@ downloads this year", comment: "Recap new projects"),
                                recapCount(entry.downloads)
                            ))
                            .font(.system(size: 14))
                            .opacity(0.7)
                        }
                    }
                    .recapReveal(3 + index, animated: isAnimated)
                }
            }
            .padding(.top, 20)
            if hidden > 0 {
                bodyText(String.localizedStringWithFormat(NSLocalizedString("and %d more", comment: "Recap new projects"), hidden), order: 7)
            }
        }
    }

    /// Projects the creator helps on: their role there and what they uploaded this year.
    private var contributions: some View {
        let shown = Array(recap.contributions.prefix(4))
        let hidden = recap.contributions.count - shown.count
        return VStack(alignment: .leading, spacing: 0) {
            kicker(NSLocalizedString("Team player", comment: "Recap kicker"), order: 0)
            hero(Double(recap.contributions.count), format: recapCount, order: 1)
            headline(NSLocalizedString("projects you help build", comment: "Recap contributions"), order: 2)
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(shown.enumerated()), id: \.offset) { index, contribution in
                    HStack(spacing: 12) {
                        RecapProjectIcon(project: contribution.project, size: 44)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(contribution.project.title).font(.system(size: 17, weight: .bold)).lineLimit(1)
                            if contribution.versionCount > 0 {
                                Text(String.localizedStringWithFormat(
                                    NSLocalizedString("%d versions uploaded by you", comment: "Recap contributions"),
                                    Int(contribution.versionCount)
                                ))
                                .font(.system(size: 14))
                                .opacity(0.7)
                            }
                        }
                        Spacer(minLength: 8)
                        if !contribution.role.isEmpty {
                            Text(contribution.role)
                                .font(.system(size: 13, weight: .bold))
                                .foregroundStyle(palette.base)
                                .lineLimit(1)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(palette.accent, in: Capsule())
                        }
                    }
                    .recapReveal(3 + index, animated: isAnimated)
                }
            }
            .padding(.top, 20)
            if hidden > 0 {
                bodyText(String.localizedStringWithFormat(NSLocalizedString("and %d more", comment: "Recap new projects"), hidden), order: 7)
            }
        }
    }

    private var earnings: some View {
        VStack(alignment: .leading, spacing: 0) {
            kicker(NSLocalizedString("Earnings", comment: "Recap kicker"), order: 0)
            hero(recap.totals.revenue, format: recapCurrency, order: 1)
            headline(String.localizedStringWithFormat(NSLocalizedString("earned on Modrinth in %d", comment: "Recap earnings"), year), order: 2)
            if let withdrawn = recap.withdrawn?.doubleValue, withdrawn >= 0.01 {
                statLine(recapCurrency(withdrawn), NSLocalizedString("withdrawn to your payout methods", comment: "Recap earnings"), order: 3)
                    .padding(.top, 20)
            }
        }
    }

    private func kicker(_ text: String, order: Int) -> some View {
        Text(text.uppercased())
            .font(.system(size: 13, weight: .black))
            .tracking(2.4)
            .foregroundStyle(palette.accent)
            .recapReveal(order, animated: isAnimated)
    }

    private func headline(_ text: String, order: Int) -> some View {
        Text(text)
            .font(.system(size: 30, weight: .black))
            .fixedSize(horizontal: false, vertical: true)
            .padding(.top, 14)
            .recapReveal(order, animated: isAnimated)
    }

    private func bodyText(_ text: String, order: Int) -> some View {
        Text(text)
            .font(.system(size: 17))
            .opacity(0.78)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.top, 14)
            .recapReveal(order, animated: isAnimated)
    }

    /// The story's main figure, sized down as it gets longer so a long count still fits.
    private func hero(_ value: Double, format: @escaping (Double) -> String, order: Int) -> some View {
        let size: CGFloat
        switch format(value).count {
        case 0...5: size = 96
        case 6...8: size = 76
        case 9...11: size = 60
        default: size = 48
        }
        return CountUpText(target: value, format: format, delay: 0.26 + Double(order) * 0.14, isAnimated: isAnimated)
            .font(.system(size: size, weight: .black))
            .lineLimit(1)
            .minimumScaleFactor(0.5)
            .padding(.top, 10)
            .recapReveal(order, animated: isAnimated)
    }

    private func statLine(_ value: String, _ label: String, order: Int) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value).font(.system(size: 34, weight: .black)).lineLimit(1).minimumScaleFactor(0.6)
            Text(label).font(.system(size: 15)).opacity(0.72)
        }
        .recapReveal(order, animated: isAnimated)
    }

    /// "+42 %" in a pill, then what it is measured against, so the pill stays one short line.
    private func changeBadge(_ percent: Double, order: Int) -> some View {
        let isUp = percent >= 0
        let caption = isUp
            ? NSLocalizedString("more than over the same dates in %d", comment: "Recap comparison")
            : NSLocalizedString("less than over the same dates in %d", comment: "Recap comparison")
        return HStack(spacing: 12) {
            HStack(spacing: 8) {
                Image(systemName: isUp ? "chart.line.uptrend.xyaxis" : "chart.line.downtrend.xyaxis")
                Text((isUp ? "+" : "\u{2212}") + recapPercent(abs(percent) / 100))
                    .font(.system(size: 17, weight: .black))
            }
            .font(.system(size: 15, weight: .bold))
            .foregroundStyle(isUp ? palette.base : palette.ink)
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .background(isUp ? palette.accent : palette.ink.opacity(0.15), in: Capsule())
            Text(String.localizedStringWithFormat(caption, year - 1))
                .font(.system(size: 14, weight: .semibold))
                .opacity(0.78)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.top, 18)
        .recapReveal(order, animated: isAnimated)
    }
}

private struct RecapMonthBars: View {
    let months: [RecapMonth]
    let best: Int32
    let accent: Color
    let ink: Color
    let isAnimated: Bool
    @State private var isGrown = false

    var body: some View {
        let peak = max(months.map(\.downloads).max() ?? 1, 1)
        HStack(alignment: .bottom, spacing: 6) {
            ForEach(Array(months.enumerated()), id: \.offset) { index, month in
                let isBest = month.month == best
                VStack(spacing: 6) {
                    GeometryReader { proxy in
                        let fraction = isGrown || !isAnimated ? max(month.downloads / peak, 0.02) : 0.02
                        VStack {
                            Spacer(minLength: 0)
                            RoundedRectangle(cornerRadius: 5, style: .continuous)
                                .fill(isBest ? accent : ink.opacity(0.28))
                                .frame(height: proxy.size.height * fraction)
                                .animation(
                                    isAnimated ? .spring(response: 0.6, dampingFraction: 0.62).delay(0.5 + Double(index) * 0.055) : nil,
                                    value: isGrown
                                )
                        }
                    }
                    Text(String(recapMonthName(Int(month.month)).prefix(1)))
                        .font(.system(size: 12, weight: isBest ? .black : .medium))
                        .foregroundStyle(isBest ? accent : ink.opacity(0.6))
                }
            }
        }
        .onAppear { isGrown = true }
    }
}

private struct RecapRankingRow: View {
    let rank: Int
    let entry: RecapProject
    let fraction: Double
    let accent: Color
    let ink: Color
    let delay: Double
    let isAnimated: Bool
    @State private var isGrown = false

    var body: some View {
        HStack(spacing: 12) {
            Text("\(rank)")
                .font(.system(size: 26, weight: .black))
                .foregroundStyle(rank == 1 ? accent : ink)
                .frame(width: 30, alignment: .leading)
            RecapProjectIcon(project: entry.project, size: 44)
            VStack(alignment: .leading, spacing: 2) {
                Text(entry.project.title).font(.system(size: 17, weight: .bold)).lineLimit(1)
                Text(recapCount(entry.downloads)).font(.system(size: 14)).opacity(0.7)
            }
            Spacer(minLength: 0)
        }
        .padding(10)
        .background(alignment: .leading) {
            GeometryReader { proxy in
                RoundedRectangle(cornerRadius: 16)
                    .fill(accent.opacity(rank == 1 ? 0.34 : 0.16))
                    .frame(width: proxy.size.width * max(isGrown || !isAnimated ? fraction : 0, 0.04))
                    .animation(isAnimated ? .spring(response: 0.7, dampingFraction: 0.62).delay(delay) : nil, value: isGrown)
            }
        }
        .onAppear { isGrown = true }
    }
}

private struct RecapLoaderChips: View {
    let loaders: [String]
    let palette: RecapPalette
    let isAnimated: Bool

    var body: some View {
        // Six chips at most, so two rows of three always fit a phone's width.
        VStack(alignment: .leading, spacing: 8) {
            ForEach(Array(stride(from: 0, to: loaders.count, by: 3)), id: \.self) { start in
                HStack(spacing: 8) {
                    ForEach(start..<min(start + 3, loaders.count), id: \.self) { index in
                        Text(loaders[index].capitalized)
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(palette.base)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 7)
                            .background(index == 0 ? palette.accent : palette.ink.opacity(0.85), in: Capsule())
                            .recapReveal(6 + index, animated: isAnimated)
                    }
                }
            }
        }
    }
}

struct RecapProjectIcon: View {
    let project: Project
    let size: CGFloat

    var body: some View {
        RemoteImage(url: URL(string: project.iconUrl ?? "")) { image in
            image.resizable().scaledToFill()
        } placeholder: {
            Color.gray.opacity(0.25)
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: size * 0.24, style: .continuous))
    }
}

func recapCount(_ value: Double) -> String {
    Int64(value.rounded()).formatted(.number)
}

func recapPercent(_ fraction: Double) -> String {
    fraction.formatted(.percent.precision(.fractionLength(0)))
}

func recapCurrency(_ value: Double) -> String {
    value.formatted(.currency(code: WalletKt.WALLET_CURRENCY).precision(.fractionLength(2)))
}

func recapMonthName(_ month: Int) -> String {
    let symbols = Calendar.current.standaloneMonthSymbols
    guard (1...symbols.count).contains(month) else { return "" }
    return symbols[month - 1].capitalized(with: .current)
}

/// "13 December" from Modrinth's ISO dates; nil when the date cannot be read.
func recapDate(_ iso: String?) -> String? {
    guard let iso, iso.count >= 10 else { return nil }
    let day = DateComponents(
        calendar: Calendar(identifier: .gregorian),
        year: Int(iso.prefix(4)),
        month: Int(iso.dropFirst(5).prefix(2)),
        day: Int(iso.dropFirst(8).prefix(2))
    )
    return day.date?.formatted(.dateTime.day().month(.wide))
}

func recapPeriod(_ recap: YearInReview) -> String {
    if recap.isComplete {
        return String.localizedStringWithFormat(NSLocalizedString("1 January to 31 December %d", comment: "Recap period"), Int(recap.year))
    }
    return String.localizedStringWithFormat(
        NSLocalizedString("1 January to %@, so far", comment: "Recap period"),
        recapDate(recap.periodEnd) ?? recap.periodEnd
    )
}
