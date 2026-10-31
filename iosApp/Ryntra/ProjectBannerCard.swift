import Foundation
import RyntraShared
import SwiftUI

struct ProjectBannerCard: View {
    let project: Project
    let isFavorite: Bool
    let onFavoriteTap: (() -> Void)?

    var body: some View {
        VStack(spacing: 0) {
            banner

            HStack(spacing: 11) {
                ProjectArtwork(project: project)
                    .frame(width: 48, height: 48)
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 8) {
                        Text(project.title).fontWeight(.semibold).lineLimit(1)
                        Spacer(minLength: 0)
                        if project.status != "approved" { statusLabel }
                    }
                    Text(project.slug.map { "\($0)  ·  \(project.displayTypeLabel)" } ?? project.displayTypeLabel)
                        .font(.caption.weight(.medium))
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                    HStack(spacing: 14) {
                        metric(ryntraExactCount(project.downloads), symbol: "arrow.down", tint: .analyticsBlue)
                        metric(ryntraExactCount(project.followers), symbol: "heart", tint: .analyticsPink)
                        if let updated = ryntraProjectDate(project.updated) {
                            Text(updated).font(.caption2).foregroundStyle(.secondary)
                        }
                    }
                    .padding(.top, 2)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 11)
        }
        .background(Color.ryntraSurface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .frame(maxWidth: .infinity)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(Color.ryntraSeparator, lineWidth: 0.5) }
    }

    /// The banner as modrinth.com draws it on a project card: 2:1, the featured gallery image,
    /// and without one the project-colour gradient under Modrinth's landing artwork
    private var banner: some View {
        let style = ProjectBannerStyle.shared
        let gradient = style.gradient(color: project.color)
        return LinearGradient(
            colors: [Color(packedRGB: gradient.start), Color(packedRGB: gradient.end)],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
        .aspectRatio(CGFloat(style.ASPECT_RATIO), contentMode: .fit)
        .overlay {
            if let bannerURL = URL(string: project.bannerUrl ?? "") {
                RemoteImage(url: bannerURL) { image in
                    image.resizable().scaledToFill()
                } placeholder: {
                    Color.clear
                }
            } else if let placeholderURL = URL(string: style.PLACEHOLDER_URL) {
                RemoteImage(url: placeholderURL) { image in
                    image.resizable().scaledToFill()
                } placeholder: {
                    Color.clear
                }
                .scaleEffect(CGFloat(style.PLACEHOLDER_SCALE))
                .opacity(Double(style.PLACEHOLDER_ALPHA))
            }
        }
        .clipped()
        .overlay(alignment: .bottom) {
            Rectangle().fill(Color.ryntraSeparator).frame(height: 1)
        }
        .overlay(alignment: .topTrailing) {
            if let onFavoriteTap {
                Button(action: onFavoriteTap) {
                    Image(systemName: "star")
                        .symbolVariant(isFavorite ? .fill : .none)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(isFavorite ? Color.accentColor : Color.primary)
                        .frame(width: 40, height: 40)
                        .background(
                            isFavorite ? Color.accentColor.opacity(0.18) : Color.clear,
                            in: Circle()
                        )
                        .background(.regularMaterial, in: Circle())
                        .scaleEffect(isFavorite ? 1.06 : 1)
                }
                .buttonStyle(.plain)
                .padding(8)
                .accessibilityLabel(
                    NSLocalizedString(isFavorite ? "Remove favorite" : "Add favorite", comment: "Project favorite action")
                )
            }
        }
    }

    private var statusLabel: some View {
        Text(project.localizedStatusLabel)
            .font(.caption2.weight(.semibold))
            .foregroundStyle(statusColor)
            .padding(.horizontal, 6)
            .padding(.vertical, 3)
            .background(statusColor.opacity(0.12), in: RoundedRectangle(cornerRadius: 6))
    }

    private var statusColor: Color {
        switch project.status {
        case "rejected", "withheld": return .red
        case "processing", "scheduled", "draft": return .orange
        default: return .secondary
        }
    }

    private func metric(_ value: String, symbol: String, tint: Color) -> some View {
        HStack(spacing: 4) {
            Image(systemName: symbol).foregroundStyle(tint)
            Text(value).foregroundStyle(.secondary)
        }
        .font(.caption)
    }
}

private extension Color {
    /// A packed `0xRRGGBB`, as Modrinth stores a project colour
    init(packedRGB: Int32) {
        let value = Int(packedRGB)
        self.init(
            red: Double((value >> 16) & 0xFF) / 255,
            green: Double((value >> 8) & 0xFF) / 255,
            blue: Double(value & 0xFF) / 255
        )
    }
}
