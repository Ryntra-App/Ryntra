import RyntraShared
import SwiftUI

/// Opens a Modrinth user's profile. The dashboard sets it once, so a team roster deep in a
/// project or organization screen can link to a person without threading a callback.
private struct OpenUserProfileKey: EnvironmentKey {
    static let defaultValue: ((Account) -> Void)? = nil
}

extension EnvironmentValues {
    var openUserProfile: ((Account) -> Void)? {
        get { self[OpenUserProfileKey.self] }
        set { self[OpenUserProfileKey.self] = newValue }
    }
}

/// Makes a person's avatar or name open their profile, where the dashboard offers one.
private struct OpensUserProfile: ViewModifier {
    @Environment(\.openUserProfile) private var openUserProfile
    let account: Account

    @ViewBuilder
    func body(content: Content) -> some View {
        if let openUserProfile {
            content
                .contentShape(Rectangle())
                .onTapGesture { openUserProfile(account) }
                .accessibilityAddTraits(.isButton)
        } else {
            content
        }
    }
}

extension View {
    func opensUserProfile(_ account: Account) -> some View {
        modifier(OpensUserProfile(account: account))
    }
}

/// Another creator's Modrinth page: who they are, their figures, teams and projects.
struct UserProfileView: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.openURL) private var openURL

    let reference: String
    let seed: Account?
    let onOpenProject: (Project) -> Void

    @State private var profile: UserProfile?
    @State private var isNotFound = false
    @State private var errorMessage: String?
    @State private var attempt = 0

    private var account: Account? { profile?.account ?? seed }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if let account {
                    header(account)
                }
                content
            }
            .frame(maxWidth: 760, alignment: .leading)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .ryntraScreenBackdrop()
        .task(id: attempt) { await load() }
    }

    @ViewBuilder
    private var content: some View {
        if isNotFound {
            EmptyStateView(
                title: NSLocalizedString("No such user", comment: "Profile"),
                systemImage: "person.crop.circle.badge.questionmark",
                message: String.localizedStringWithFormat(NSLocalizedString("Modrinth has no user called %@.", comment: "Profile"), reference)
            )
        } else if let errorMessage, profile == nil {
            VStack(spacing: 12) {
                EmptyStateView(
                    title: NSLocalizedString("Could not load this profile", comment: "Profile"),
                    systemImage: "exclamationmark.triangle",
                    message: errorMessage
                )
                Button(NSLocalizedString("Retry", comment: "Retry action")) { attempt += 1 }
                    .buttonStyle(.bordered)
            }
            .frame(maxWidth: .infinity)
        } else if let profile {
            loaded(profile)
        } else {
            ProgressView().frame(maxWidth: .infinity).padding(.vertical, 44)
        }
    }

    private func header(_ account: Account) -> some View {
        ZStack(alignment: .topLeading) {
            // A soft wash behind the avatar, so the header reads as someone's page and not a list
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .fill(LinearGradient(
                    colors: [Color.ryntraGreen.opacity(0.35), Color.ryntraGreen.opacity(0.06)],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                ))
                .frame(height: 86)
            VStack(alignment: .leading, spacing: 4) {
                // The ring is the page colour behind the avatar, not a stroke over it: a stroke
                // on a clipped image leaves its anti-aliased edge showing outside the ring.
                RemoteImage(url: URL(string: account.avatarUrl ?? "")) { image in
                    image.resizable().scaledToFill()
                } placeholder: {
                    Circle().fill(Color.ryntraSurfaceRaised)
                }
                .frame(width: 84, height: 84)
                .clipShape(Circle())
                .padding(4)
                .background(Color.ryntraBackground, in: Circle())
                HStack(spacing: 8) {
                    Text(displayName(account)).font(.title2.weight(.bold)).lineLimit(1)
                    if let role = staffRole(account.role) {
                        Text(role)
                            .font(.caption2.weight(.bold))
                            .foregroundStyle(Color.ryntraOnAccent)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(Color.ryntraGreen, in: Capsule())
                    }
                }
                .padding(.top, 6)
                Text("@\(account.username)").font(.subheadline).foregroundStyle(.secondary)
                if let bio = account.bio, !bio.isEmpty {
                    Text(bio).font(.subheadline).padding(.top, 6)
                }
                if let joined = joinedLabel(account.created) {
                    Label(
                        String.localizedStringWithFormat(NSLocalizedString("Joined %@", comment: "Profile"), joined),
                        systemImage: "calendar"
                    )
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .padding(.top, 6)
                }
            }
            .padding(.horizontal, 18)
            .padding(.top, 46)
        }
    }

    @ViewBuilder
    private func loaded(_ profile: UserProfile) -> some View {
        HStack(spacing: 10) {
            statTile(
                symbol: "arrow.down.circle",
                value: ryntraExactCount(profile.totalDownloads),
                label: NSLocalizedString("Downloads", comment: "Profile stat"),
                tint: Color.ryntraGreen
            )
            statTile(
                symbol: "heart",
                value: ryntraExactCount(profile.totalFollowers),
                label: NSLocalizedString("Followers", comment: "Profile stat"),
                tint: Color.analyticsPink
            )
        }
        .padding(.top, 18)

        if !profile.organizations.isEmpty {
            RyntraSectionLabel(text: NSLocalizedString("Organizations", comment: "Profile section"))
                .padding(.top, 24)
                .padding(.bottom, 10)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(profile.organizations, id: \.id) { organization in
                        HStack(spacing: 8) {
                            RemoteImage(url: URL(string: organization.iconUrl ?? "")) { image in
                                image.resizable().scaledToFill()
                            } placeholder: {
                                RoundedRectangle(cornerRadius: 7).fill(Color.ryntraSurfaceRaised)
                            }
                            .frame(width: 26, height: 26)
                            .clipShape(RoundedRectangle(cornerRadius: 7, style: .continuous))
                            Text(organization.name).font(.subheadline.weight(.medium)).lineLimit(1)
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 8)
                        .background(Color.ryntraSurfaceRaised, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }
                }
            }
        }

        RyntraSectionLabel(text: String.localizedStringWithFormat(
            NSLocalizedString("Projects · %d", comment: "Profile section"),
            profile.projects.count
        ))
        .padding(.top, 24)
        .padding(.bottom, 4)

        if profile.projects.isEmpty {
            EmptyStateView(
                title: NSLocalizedString("No projects yet", comment: "Profile"),
                systemImage: "shippingbox",
                message: String.localizedStringWithFormat(
                    NSLocalizedString("%@ has no projects on Modrinth yet.", comment: "Profile"),
                    profile.account.username
                )
            )
        } else {
            ForEach(profile.projects, id: \.id) { project in
                Button { onOpenProject(project) } label: {
                    ProjectRow(project: project, showStatus: false)
                }
                .buttonStyle(.plain)
                Divider()
            }
        }

        if let url = URL(string: "https://modrinth.com/user/\(profile.account.username)") {
            Button { openURL(url) } label: {
                Label(NSLocalizedString("Open on Modrinth", comment: "Profile action"), systemImage: "arrow.up.right.square")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            .controlSize(.large)
            .padding(.top, 20)
        }
    }

    private func statTile(symbol: String, value: String, label: String, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Image(systemName: symbol).font(.headline).foregroundStyle(tint)
            Text(value).font(.title2.weight(.bold)).monospacedDigit().lineLimit(1).minimumScaleFactor(0.6)
            Text(label).font(.subheadline).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(tint.opacity(0.14), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    private func displayName(_ account: Account) -> String {
        if let name = account.name, !name.isEmpty { return name }
        return account.username
    }

    private func staffRole(_ role: String) -> String? {
        switch role {
        case "admin": return NSLocalizedString("Admin", comment: "Profile role")
        case "moderator": return NSLocalizedString("Moderator", comment: "Profile role")
        default: return nil
        }
    }

    /// "April 2021" from Modrinth's ISO timestamp; nil when it cannot be read.
    private func joinedLabel(_ created: String?) -> String? {
        guard let created, created.count >= 10 else { return nil }
        let parts = DateComponents(
            calendar: Calendar(identifier: .gregorian),
            year: Int(created.prefix(4)),
            month: Int(created.dropFirst(5).prefix(2)),
            day: Int(created.dropFirst(8).prefix(2))
        )
        return parts.date?.formatted(.dateTime.month(.wide).year())
    }

    @MainActor
    private func load() async {
        errorMessage = nil
        do {
            let loaded = try await model.loadUserProfile(reference: reference)
            profile = loaded
            isNotFound = loaded == nil
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

/// Every project the signed-in user follows, to unfollow or to mute. Muting is Ryntra's
/// own: Modrinth has no per-project switch, so the site and its e-mails are unaffected,
/// and neither are instant pushes, which iOS shows without asking the app.
struct FollowedProjectsView: View {
    @EnvironmentObject private var model: AppModel

    let onOpenProject: (Project) -> Void

    @State private var projects: [Project] = []
    @State private var hasLoaded = false
    @State private var errorMessage: String?
    @State private var recentlyUnfollowed: Project?

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                Text(NSLocalizedString(
                    "Muting stops Ryntra's own alerts about a project's updates. Modrinth itself has no such switch, so its site, e-mails and instant notifications still show them.",
                    comment: "Followed projects note"
                ))
                .font(.caption)
                .foregroundStyle(.secondary)
                .padding(.bottom, 12)

                if let errorMessage {
                    Text(errorMessage).font(.caption).foregroundStyle(.red).padding(.bottom, 8)
                }

                if !hasLoaded {
                    ProgressView().frame(maxWidth: .infinity).padding(.vertical, 44)
                } else if projects.isEmpty {
                    EmptyStateView(
                        title: NSLocalizedString("You don't follow any projects", comment: "Followed projects"),
                        systemImage: "heart.slash",
                        message: NSLocalizedString("Follow projects on Modrinth to keep up with their updates here.", comment: "Followed projects")
                    )
                } else {
                    ForEach(projects, id: \.id) { project in
                        row(project)
                        Divider()
                    }
                }
            }
            .frame(maxWidth: 760, alignment: .leading)
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
        }
        .ryntraScreenBackdrop()
        .refreshable { await load() }
        .task { await load() }
        .safeAreaInset(edge: .bottom) {
            if let project = recentlyUnfollowed {
                HStack {
                    Text(String.localizedStringWithFormat(NSLocalizedString("Unfollowed %@", comment: "Followed projects"), project.title))
                        .font(.subheadline)
                        .lineLimit(1)
                    Spacer()
                    Button(NSLocalizedString("Undo", comment: "Followed projects")) { follow(project) }
                        .font(.subheadline.weight(.semibold))
                }
                .padding(14)
                .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                .padding(.horizontal, 16)
                .padding(.bottom, 8)
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.easeInOut(duration: 0.25), value: recentlyUnfollowed?.id)
    }

    private func row(_ project: Project) -> some View {
        let isMuted = model.isProjectMuted(project)
        return HStack(spacing: 12) {
            Button { onOpenProject(project) } label: {
                HStack(spacing: 12) {
                    ProjectArtwork(project: project)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(project.title).fontWeight(.semibold).lineLimit(1)
                        Text(String.localizedStringWithFormat(
                            NSLocalizedString("%@ downloads", comment: "Followed project downloads"),
                            ryntraExactCount(project.downloads)
                        ))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        if isMuted {
                            Text(NSLocalizedString("Updates muted", comment: "Followed projects"))
                                .font(.caption)
                                .foregroundStyle(.orange)
                        }
                    }
                    Spacer(minLength: 0)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            Button {
                model.setProjectMuted(project, muted: !isMuted)
            } label: {
                Image(systemName: isMuted ? "bell.slash.fill" : "bell")
                    .foregroundStyle(isMuted ? Color.orange : Color.secondary)
                    .ryntraMinimumTouchTarget()
            }
            .buttonStyle(.plain)
            .accessibilityLabel(String.localizedStringWithFormat(
                NSLocalizedString(isMuted ? "Unmute updates from %@" : "Mute updates from %@", comment: "Followed projects"),
                project.title
            ))
            Button { unfollow(project) } label: {
                Image(systemName: "heart.slash")
                    .foregroundStyle(.red)
                    .ryntraMinimumTouchTarget()
            }
            .buttonStyle(.plain)
            .accessibilityLabel(String.localizedStringWithFormat(NSLocalizedString("Unfollow %@", comment: "Followed projects"), project.title))
        }
        .padding(.vertical, 10)
    }

    @MainActor
    private func load() async {
        do {
            projects = sorted(try await model.loadFollowedProjects())
            errorMessage = nil
        } catch {
            errorMessage = error.localizedDescription
        }
        hasLoaded = true
    }

    /// Gone from the list at once; put back if Modrinth refuses.
    private func unfollow(_ project: Project) {
        projects.removeAll { $0.id == project.id }
        recentlyUnfollowed = project
        Task { @MainActor in
            do {
                try await model.unfollowProject(project)
                try? await Task.sleep(nanoseconds: 5_000_000_000)
                if recentlyUnfollowed?.id == project.id { recentlyUnfollowed = nil }
            } catch {
                projects = sorted(projects + [project])
                recentlyUnfollowed = nil
                errorMessage = error.localizedDescription
            }
        }
    }

    private func follow(_ project: Project) {
        recentlyUnfollowed = nil
        projects = sorted(projects + [project])
        Task { @MainActor in
            do {
                try await model.followProject(project)
            } catch {
                projects.removeAll { $0.id == project.id }
                errorMessage = error.localizedDescription
            }
        }
    }

    private func sorted(_ list: [Project]) -> [Project] {
        list.sorted { ($0.updated ?? "") > ($1.updated ?? "") }
    }
}

/// People matching a Browse query, as a strip above the projects.
struct PeopleStrip: View {
    let people: [PersonResult]
    let onOpen: (Account) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            RyntraSectionLabel(text: NSLocalizedString("People", comment: "Browse section"))
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(people, id: \.account.id) { person in
                        Button { onOpen(person.account) } label: { card(person) }
                            .buttonStyle(.plain)
                    }
                }
            }
        }
        .padding(.top, 6)
    }

    private func card(_ person: PersonResult) -> some View {
        VStack(spacing: 6) {
            RemoteImage(url: URL(string: person.account.avatarUrl ?? "")) { image in
                image.resizable().scaledToFill()
            } placeholder: {
                Circle().fill(Color.ryntraSurfaceRaised)
            }
            .frame(width: 56, height: 56)
            .clipShape(Circle())
            .overlay(Circle().stroke(person.isExactMatch ? Color.ryntraGreen : Color.clear, lineWidth: 2))
            Text(person.account.username).font(.subheadline.weight(.semibold)).lineLimit(1)
            Text(person.matchingProjects > 0
                ? String.localizedStringWithFormat(NSLocalizedString("Projects: %d", comment: "People card"), Int(person.matchingProjects))
                : NSLocalizedString("Profile", comment: "People card"))
                .font(.caption2)
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
        .frame(width: 104)
        .padding(.vertical, 12)
        .background(Color.ryntraSurface, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

/// The way to the followed projects from the notifications, where muting is looked for.
struct FollowedProjectsEntry: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: "heart.fill")
                    .foregroundStyle(Color.ryntraGreen)
                    .frame(width: 38, height: 38)
                    .background(Color.ryntraGreen.opacity(0.16), in: RoundedRectangle(cornerRadius: 11, style: .continuous))
                VStack(alignment: .leading, spacing: 2) {
                    Text(NSLocalizedString("Followed projects", comment: "Browse entry")).fontWeight(.semibold)
                    Text(NSLocalizedString("Mute updates from projects you follow", comment: "Followed entry"))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(.tertiary)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(Color.ryntraSurface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}
