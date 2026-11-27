import Foundation
import RyntraShared
import SwiftUI

#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

enum ProjectShareCardFormat: String, CaseIterable, Identifiable {
    case square
    case post
    case story

    var id: String { rawValue }

    var aspectRatio: CGFloat {
        switch self {
        case .square: return 1
        case .post: return 1.91
        case .story: return 9.0 / 16.0
        }
    }

    /// Point width the card is laid out at for export
    var exportWidth: CGFloat {
        switch self {
        case .square, .story: return 540
        case .post: return 600
        }
    }

    /// Twice the sizes feeds and stories display (2160×2160, 2400×1257, 1440×2560), so the
    /// image stays sharp after the platforms recompress it
    var exportScale: CGFloat {
        switch self {
        case .square, .post: return 4
        case .story: return 8.0 / 3.0
        }
    }

    var localizedName: String {
        switch self {
        case .square: return String(localized: "Square")
        case .post: return String(localized: "Post")
        case .story: return String(localized: "Story")
        }
    }
}

enum ProjectShareCardMessage: String, CaseIterable, Identifiable {
    case release
    case milestone
    case testers

    var id: String { rawValue }

    var localizedName: String {
        switch self {
        case .release: return String(localized: "Release")
        case .milestone: return String(localized: "Milestone")
        case .testers: return String(localized: "Call for testers")
        }
    }

    var eyebrow: String {
        switch self {
        case .release: return String(localized: "NEW RELEASE")
        case .milestone: return String(localized: "MILESTONE")
        case .testers: return String(localized: "TEST WITH US")
        }
    }
}

struct ProjectShareCardPalette: Identifiable {
    static let projectID = "project"

    let id: String
    let name: String
    let backgroundStart: Color
    let backgroundEnd: Color
    let foreground: Color
    let secondary: Color
    let accent: Color
    let chip: Color
    /// The project palette lays the project's featured image under its colours
    var showsBanner = false

    /// The project's own look first, from the colour Modrinth derives from its icon with
    /// the gradient its banners use, then the fixed styles
    static func all(for project: Project) -> [Self] {
        let style = ProjectBannerStyle.shared
        let gradient = style.gradient(color: project.color)
        let projectPalette = Self(
            id: projectID,
            name: String(localized: "Project"),
            backgroundStart: Color(shareCardRGB: gradient.start),
            backgroundEnd: Color(shareCardRGB: gradient.end),
            foreground: .white,
            secondary: .white.opacity(0.76),
            accent: Color(shareCardRGB: style.accent(color: project.color)),
            chip: .white.opacity(0.16),
            showsBanner: true
        )
        return [projectPalette] + fixed
    }

    private static let fixed: [Self] = [
        .init(
            id: "midnight",
            name: String(localized: "Midnight"),
            backgroundStart: Color(red: 0.09, green: 0.11, blue: 0.20),
            backgroundEnd: Color(red: 0.035, green: 0.043, blue: 0.09),
            foreground: Color(red: 0.96, green: 0.95, blue: 1),
            secondary: Color(red: 0.73, green: 0.72, blue: 0.81),
            accent: Color(red: 0.66, green: 0.72, blue: 1),
            chip: Color(red: 0.15, green: 0.18, blue: 0.29)
        ),
        .init(
            id: "moss",
            name: String(localized: "Moss"),
            backgroundStart: Color(red: 0.16, green: 0.21, blue: 0.16),
            backgroundEnd: Color(red: 0.09, green: 0.12, blue: 0.09),
            foreground: Color(red: 0.95, green: 0.95, blue: 0.91),
            secondary: Color(red: 0.76, green: 0.78, blue: 0.71),
            accent: Color(red: 0.84, green: 0.70, blue: 0.43),
            chip: Color(red: 0.23, green: 0.29, blue: 0.22)
        ),
        .init(
            id: "paper",
            name: String(localized: "Paper"),
            backgroundStart: Color(red: 0.96, green: 0.95, blue: 0.91),
            backgroundEnd: Color(red: 1, green: 0.99, blue: 0.95),
            foreground: Color(red: 0.11, green: 0.16, blue: 0.13),
            secondary: Color(red: 0.35, green: 0.39, blue: 0.36),
            accent: Color(red: 0.16, green: 0.39, blue: 0.28),
            chip: Color(red: 0.88, green: 0.91, blue: 0.88)
        ),
    ]
}

/// The card itself. Every size is a fraction of the card's shorter side, so the preview and
/// the rendered image lay out the same at any size, as on Android.
struct ProjectShareCardCanvas: View {
    let project: Project
    let version: ProjectVersion?
    let message: ProjectShareCardMessage
    let format: ProjectShareCardFormat
    let palette: ProjectShareCardPalette
    let headline: String
    let description: String
    let iconData: Data?
    var bannerData: Data?

    var body: some View {
        GeometryReader { geometry in
            let unit = min(geometry.size.width, geometry.size.height) / 100
            let isWide = format == .post
            let isStory = format == .story

            ZStack {
                LinearGradient(
                    colors: [palette.backgroundStart, palette.backgroundEnd],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
                backdrop(size: geometry.size)

                VStack(alignment: .leading, spacing: 0) {
                    header(unit: unit, iconSize: unit * (isStory ? 18 : 15))
                    Spacer(minLength: unit * 3)
                    messageBlock(unit: unit, isWide: isWide, isStory: isStory)
                    Spacer(minLength: unit * 3)
                    footer(unit: unit, isWide: isWide)
                }
                .padding(unit * (isStory ? 8 : 7))
            }
            .clipShape(RoundedRectangle(cornerRadius: unit * 6, style: .continuous))
        }
        .aspectRatio(format.aspectRatio, contentMode: .fit)
        .dynamicTypeSize(.medium)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(
            String.localizedStringWithFormat(
                NSLocalizedString("Share card preview for %@: %@", comment: "Share card preview"),
                project.title,
                headline
            )
        )
    }

    @ViewBuilder
    private func backdrop(size: CGSize) -> some View {
        if palette.showsBanner, let bannerData, let banner = ryntraImage(data: bannerData) {
            banner
                .resizable()
                .scaledToFill()
                .frame(width: size.width, height: size.height)
                .clipped()
            // Darken towards the text so any artwork stays readable, keeping the art visible up top
            LinearGradient(
                stops: [
                    .init(color: palette.backgroundEnd.opacity(0.45), location: 0),
                    .init(color: palette.backgroundEnd.opacity(0.72), location: 0.45),
                    .init(color: palette.backgroundEnd.opacity(0.96), location: 1),
                ],
                startPoint: .top,
                endPoint: .bottom
            )
        } else {
            Circle()
                .fill(palette.accent.opacity(0.14))
                .frame(width: min(size.width, size.height) * 0.84)
                .position(x: size.width * 0.92, y: size.height * 0.08)
            Circle()
                .fill(palette.foreground.opacity(0.05))
                .frame(width: min(size.width, size.height) * 0.52)
                .position(x: size.width * 0.06, y: size.height * 0.96)
        }
    }

    private func header(unit: CGFloat, iconSize: CGFloat) -> some View {
        HStack(spacing: unit * 3.5) {
            projectMark(size: iconSize)
            VStack(alignment: .leading, spacing: unit * 0.6) {
                Text(message.eyebrow)
                    .font(.system(size: unit * 3.2, weight: .bold))
                    .tracking(unit * 3.2 * 0.08)
                    .foregroundStyle(palette.accent)
                Text(project.title)
                    .font(.system(size: unit * 5.4, weight: .bold))
                    .foregroundStyle(palette.foreground)
                    .lineLimit(2)
            }
        }
    }

    private func messageBlock(unit: CGFloat, isWide: Bool, isStory: Bool) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            if message == .milestone {
                // A milestone leads with the number itself, the way a celebration post would
                Text(project.downloads.formatted(.number))
                    .font(.system(size: unit * (isStory ? 19 : 17), weight: .black, design: .rounded))
                    .foregroundStyle(palette.accent)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                Text(NSLocalizedString("downloads", comment: "Share card milestone unit"))
                    .font(.system(size: unit * 4.2, weight: .semibold))
                    .foregroundStyle(palette.secondary)
                    .padding(.bottom, unit * 3)
            }
            Text(headline)
                .font(.system(size: unit * headlinePercent(isStory: isStory), weight: .black, design: .rounded))
                .foregroundStyle(palette.foreground)
                .lineLimit(isWide ? 2 : 3)
                .minimumScaleFactor(0.72)
            if !description.isEmpty {
                Text(description)
                    .font(.system(size: unit * (isStory ? 4.0 : 3.6)))
                    .foregroundStyle(palette.secondary)
                    .lineSpacing(unit * 0.8)
                    .lineLimit(isStory ? 8 : (isWide ? 2 : 4))
                    .minimumScaleFactor(0.78)
                    .padding(.top, unit * 3)
            }
        }
    }

    private func headlinePercent(isStory: Bool) -> CGFloat {
        if message == .milestone { return 6.4 }
        return isStory ? 9.6 : 8.4
    }

    private func footer(unit: CGFloat, isWide: Bool) -> some View {
        VStack(alignment: .leading, spacing: unit * 3) {
            let tags = cardTags(isWide: isWide)
            if !tags.isEmpty {
                HStack(spacing: unit * 1.6) {
                    ForEach(tags, id: \.self) { tag in
                        Text(tag)
                            .font(.system(size: unit * 3.1, weight: .semibold))
                            .foregroundStyle(palette.foreground)
                            .lineLimit(1)
                            .padding(.horizontal, unit * 2.6)
                            .padding(.vertical, unit * 1.3)
                            .background(palette.chip, in: Capsule())
                    }
                }
            }
            HStack(alignment: .lastTextBaseline, spacing: unit * 2.5) {
                if message != .milestone {
                    Text(String.localizedStringWithFormat(
                        NSLocalizedString("%@ downloads · %@ followers", comment: "Share card stats"),
                        project.downloads.formatted(.number.notation(.compactName)),
                        project.followers.formatted(.number.notation(.compactName))
                    ))
                    .fontWeight(.semibold)
                    .foregroundStyle(palette.foreground)
                    .lineLimit(1)
                }
                Text("modrinth.com\(project.modrinthDisplayPath)")
                    .foregroundStyle(palette.secondary)
                    .lineLimit(1)
                Spacer(minLength: unit)
                Text(verbatim: "RYNTRA")
                    .fontWeight(.bold)
                    .tracking(unit * 3.1 * 0.12)
                    .foregroundStyle(palette.secondary)
            }
            .font(.system(size: unit * 3.1))
        }
    }

    @ViewBuilder
    private func projectMark(size: CGFloat) -> some View {
        ZStack {
            RoundedRectangle(cornerRadius: size * 0.24, style: .continuous)
                .fill(palette.chip)
            Text(String(project.title.prefix(1)).uppercased())
                .font(.system(size: size * 0.46, weight: .black, design: .rounded))
                .foregroundStyle(palette.foreground)
            if let iconData, let image = ryntraImage(data: iconData) {
                image
                    .resizable()
                    .scaledToFill()
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: size * 0.24, style: .continuous))
    }

    private func cardTags(isWide: Bool) -> [String] {
        let facts = ShareCardFacts.shared
        var tags: [String] = []
        if message != .milestone {
            if let number = version?.versionNumber, !number.isEmpty { tags.append(number) }
            switch version?.versionType {
            case "beta": tags.append(String(localized: "Beta"))
            case "alpha": tags.append(String(localized: "Alpha"))
            default: break
            }
        }
        if let version {
            tags.append(contentsOf: facts.loaderLabels(loaders: version.loaders, limit: 2))
            if let span = facts.gameVersionSpan(gameVersions: version.gameVersions) { tags.append(span) }
        }
        return Array(tags.prefix(isWide ? 3 : 5))
    }
}

private extension Color {
    /// A packed `0xRRGGBB` from the shared colour maths
    init(shareCardRGB value: Int32) {
        let rgb = Int(value)
        self.init(
            red: Double((rgb >> 16) & 0xFF) / 255,
            green: Double((rgb >> 8) & 0xFF) / 255,
            blue: Double(rgb & 0xFF) / 255
        )
    }
}

func ryntraImage(data: Data) -> Image? {
#if canImport(UIKit)
    guard let image = UIImage(data: data) else { return nil }
    return Image(uiImage: image)
#elseif canImport(AppKit)
    guard let image = NSImage(data: data) else { return nil }
    return Image(nsImage: image)
#else
    return nil
#endif
}
