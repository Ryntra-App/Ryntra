import RyntraShared
import SwiftUI

struct OrganizationsView: View {
    @EnvironmentObject private var model: AppModel
    @AppStorage("themeStyle") private var storedThemeStyle = RyntraThemeStyle.platform.rawValue

    let organizations: [Organization]
    let onOpenOrganization: (Organization) -> Void
    @State private var query = ""
    @State private var limits: OrganizationLimits?
    @State private var isCreating = false

    private var isPlatformNative: Bool {
        storedThemeStyle == RyntraThemeStyle.platform.rawValue
    }

    private var visibleOrganizations: [Organization] {
        guard !query.isEmpty else { return organizations }
        return organizations.filter {
            $0.name.localizedCaseInsensitiveContains(query) ||
                $0.slug.localizedCaseInsensitiveContains(query) ||
                $0.description_.localizedCaseInsensitiveContains(query)
        }
    }

    private var totalMembers: Int {
        organizations.reduce(0) { $0 + Int($1.members.count) }
    }

    var body: some View {
        organizationList
    }

    private var organizationList: some View {
        List {
            if !RyntraSearchPlacement.usesSystemSearchBar(themeStyle: storedThemeStyle) {
                Section {
                    RyntraSearchField(
                        text: $query,
                        prompt: NSLocalizedString("Search teams", comment: "Teams search")
                    )
                    .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 0, trailing: 16))
                    .listRowSeparator(.hidden)
                    .listRowBackground(Color.clear)
                }
            }

            Section {
                teamsSummary
                    .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 4, trailing: 16))
                    .listRowSeparator(.hidden)
                    .listRowBackground(Color.clear)
                createOrganizationRow
                    .listRowInsets(EdgeInsets(top: 4, leading: 16, bottom: 4, trailing: 16))
                    .listRowSeparator(.hidden)
                    .listRowBackground(Color.clear)
            }

            Section {
                if visibleOrganizations.isEmpty {
                    EmptyStateView(
                        title: organizations.isEmpty
                            ? NSLocalizedString("No organizations yet", comment: "Teams empty")
                            : NSLocalizedString("No matching teams", comment: "Teams search empty"),
                        systemImage: "person.3",
                        message: organizations.isEmpty
                            ? NSLocalizedString(
                                "Create or join an organization on Modrinth. Personal projects stay in Projects.",
                                comment: "Teams empty hint"
                            )
                            : NSLocalizedString("Try another name, slug, or description.", comment: "Teams search hint")
                    )
                    .listRowSeparator(.hidden)

                    if organizations.isEmpty {
                        Link(destination: URL(string: "https://modrinth.com/dashboard/organizations")!) {
                            Label(
                                NSLocalizedString("Manage organizations on Modrinth", comment: "Open orgs"),
                                systemImage: "arrow.up.right.square"
                            )
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                        }
                        .tint(Color.ryntraGreen)
                        .listRowSeparator(.hidden)
                    }
                } else {
                    ForEach(visibleOrganizations, id: \.id) { organization in
                        Button {
                            onOpenOrganization(organization)
                        } label: {
                            OrganizationCard(organization: organization)
                        }
                        .buttonStyle(.plain)
                        .ryntraHoverHighlight()
                        .contextMenu {
                            if let url = URL(string: "https://modrinth.com/organization/\(organization.slug)") {
                                Button {
                                    ryntraOpenExternalURL(url)
                                } label: {
                                    Label(
                                        NSLocalizedString("Open on Modrinth", comment: "Project context action"),
                                        systemImage: "arrow.up.right.square"
                                    )
                                }
                                Button {
                                    ryntraCopyToPasteboard(url.absoluteString)
                                } label: {
                                    Label(
                                        NSLocalizedString("Copy link", comment: "Project context action"),
                                        systemImage: "link"
                                    )
                                }
                            }
                        }
                        .listRowInsets(EdgeInsets(top: 6, leading: 16, bottom: 6, trailing: 16))
                        .listRowSeparator(.hidden)
                        .listRowBackground(Color.clear)
                    }
                }
            } header: {
                VStack(alignment: .leading, spacing: 4) {
                    RyntraSectionLabel(text: NSLocalizedString("Managed teams", comment: "Teams section"))
                    Text(NSLocalizedString("Organizations on Modrinth where you collaborate with others", comment: "Teams hint"))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .textCase(nil)
                }
            }

            if !isPlatformNative {
                Color.clear
                    .frame(height: 90)
                    .listRowSeparator(.hidden)
            }
        }
        .listStyle(.plain)
        .ryntraScreenBackdrop()
        .ryntraSystemSearch(
            text: $query,
            prompt: NSLocalizedString("Search teams", comment: "Teams search"),
            isEnabled: RyntraSearchPlacement.usesSystemSearchBar(themeStyle: storedThemeStyle)
        )
        .refreshable { model.refresh() }
        .task { limits = try? await model.loadOrganizationLimits() }
        .sheet(isPresented: $isCreating) {
            OrganizationFormSheet(organization: nil, limits: limits) { created in
                onOpenOrganization(created)
                Task { limits = try? await model.loadOrganizationLimits() }
            }
            .environmentObject(model)
        }
    }

    private var createOrganizationRow: some View {
        VStack(spacing: 6) {
            Button {
                isCreating = true
            } label: {
                Label(NSLocalizedString("New organization", comment: "Organization create action"), systemImage: "plus")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .tint(Color.ryntraGreen)
            .disabled(limits?.isReached == true)

            if let limits {
                Text(limits.isReached
                    ? String.localizedStringWithFormat(
                        NSLocalizedString("You have reached Modrinth's limit of %d organizations.", comment: "Organization limit"),
                        Int(limits.max)
                    )
                    : String.localizedStringWithFormat(
                        NSLocalizedString("%d of %d organizations used", comment: "Organization limit"),
                        Int(limits.current),
                        Int(limits.max)
                    ))
                .font(.caption)
                .foregroundStyle(.secondary)
            }
        }
    }


    private var teamsSummary: some View {
        HStack(spacing: 0) {
            summaryMetric("\(organizations.count)", label: NSLocalizedString("Teams", comment: "Teams metric"))
            summaryMetric("\(totalMembers)", label: NSLocalizedString("Members", comment: "Members metric"))
        }
        .padding(.vertical, 13)
        .background(Color.ryntraSurface, in: RoundedRectangle(cornerRadius: 10))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.ryntraSeparator, lineWidth: 0.5))
    }

    private func summaryMetric(_ value: String, label: String) -> some View {
        VStack(spacing: 1) {
            Text(value).font(.headline).monospacedDigit()
            Text(label).font(.caption2).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
    }
}

private struct OrganizationCard: View {
    let organization: Organization

    private var members: [ProjectMember] {
        organization.members
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                organizationIcon(size: 56, corner: 12)
                VStack(alignment: .leading, spacing: 3) {
                    Text(organization.name).fontWeight(.semibold).lineLimit(1)
                    Text("@\(organization.slug)")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(Color.ryntraGreen)
                        .lineLimit(1)
                    if !organization.description_.isEmpty {
                        Text(organization.description_)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(2)
                            .padding(.top, 2)
                    }
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }

            HStack {
                MemberAvatarStack(members: members, maxVisible: 5)
                Spacer()
                Text(memberCountLabel)
                    .font(.caption.weight(.medium))
                    .foregroundStyle(.secondary)
            }
        }
        .padding(14)
        .background(Color.ryntraSurface, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.ryntraSeparator, lineWidth: 0.5))
    }

    private var memberCountLabel: String {
        let count = members.count
        if count == 0 {
            return NSLocalizedString("Members unavailable", comment: "No member payload")
        }
        return String.localizedStringWithFormat(
            NSLocalizedString("%d members", comment: "Member count"),
            count
        )
    }

    private func organizationIcon(size: CGFloat, corner: CGFloat) -> some View {
        RemoteImage(url: URL(string: organization.iconUrl ?? "")) { image in
            image.resizable().scaledToFill()
        } placeholder: {
            RoundedRectangle(cornerRadius: corner)
                .fill(.quaternary)
                .overlay {
                    Text(String(organization.name.prefix(1)).uppercased())
                        .fontWeight(.bold)
                        .foregroundStyle(.secondary)
                }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: corner))
    }
}

private struct MemberAvatarStack: View {
    let members: [ProjectMember]
    var maxVisible = 5

    var body: some View {
        let visible = Array(members.prefix(maxVisible))
        HStack(spacing: -10) {
            if visible.isEmpty {
                Circle()
                    .fill(Color.ryntraGreen.opacity(0.12))
                    .frame(width: 28, height: 28)
                    .overlay {
                        Image(systemName: "person.2.fill")
                            .font(.caption2)
                            .foregroundStyle(Color.ryntraGreen)
                    }
            } else {
                ForEach(Array(visible.enumerated()), id: \.element.user.id) { _, member in
                    RemoteImage(url: URL(string: member.user.avatarUrl ?? "")) { image in
                        image.resizable().scaledToFill()
                    } placeholder: {
                        Circle().fill(.quaternary)
                    }
                    .frame(width: 28, height: 28)
                    .clipShape(Circle())
                    .overlay(Circle().stroke(Color.ryntraSurface, lineWidth: 1.5))
                }
                if members.count > maxVisible {
                    Circle()
                        .fill(Color.ryntraSurfaceRaised)
                        .frame(width: 28, height: 28)
                        .overlay {
                            Text("+\(members.count - maxVisible)")
                                .font(.caption2.weight(.semibold))
                        }
                        .overlay(Circle().stroke(Color.ryntraSurface, lineWidth: 1.5))
                }
            }
        }
    }
}

struct OrganizationDetailView: View {
    @EnvironmentObject private var model: AppModel

    let organization: Organization
    let onProjectTap: (Project) -> Void
    /// Pops this screen once the user no longer belongs to the organization
    var onClose: () -> Void = {}
    @State private var detail: Organization?
    @State private var projects: [Project] = []
    @State private var members: [ProjectMember] = []
    @State private var isLoading = false
    @State private var errorMessage: String?
    @State private var isInviting = false
    @State private var editingMember: ProjectMember?
    @State private var localError: String?
    @State private var projectPendingDeletion: Project?
    @State private var projectPendingShareCard: Project?
    @State private var isEditingOrganization = false
    @State private var isAddingProjects = false
    @State private var isDeletingOrganization = false
    @State private var isConfirmingLeave = false
    @State private var projectPendingRemoval: Project?
    @State private var isManaging = false

    private var access: OrganizationAccess {
        OrganizationAccess.companion.of(members: displayMembers, userId: model.currentAccountID)
    }

    private var stats: OrganizationStats {
        OrganizationStats.companion.of(projects: projects, members: displayMembers)
    }

    private var displayOrganization: Organization {
        detail ?? organization
    }

    private var displayMembers: [ProjectMember] {
        if !members.isEmpty { return members }
        return displayOrganization.members
    }

    private var teamID: String? {
        displayOrganization.teamId
    }

    private var currentMember: ProjectMember? {
        displayMembers.first { $0.user.id == model.currentAccountID }
    }

    private func hasOrganizationPermission(_ bit: Int32) -> Bool {
        guard let currentMember else { return false }
        if currentMember.isOwner { return true }
        let orgPerms = (currentMember.organizationPermissions as? NSNumber)?.int32Value ?? 0
        return orgPerms & (Int32(1) << bit) != 0
    }

    private var canDeleteProjects: Bool {
        guard let currentMember else { return false }
        if currentMember.isOwner { return true }
        let permissions = (currentMember.permissions as? NSNumber)?.int32Value ?? 0
        return permissions & (Int32(1) << 7) != 0
    }

    var body: some View {
        List {
            if access.isPendingInvite {
                Section {
                    OrganizationInviteCard(
                        organization: displayOrganization,
                        isWorking: isManaging,
                        onAccept: { Task { await join() } },
                        onDecline: { Task { await leave() } }
                    )
                    .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 0, trailing: 16))
                    .listRowSeparator(.hidden)
                    .listRowBackground(Color.clear)
                }
            }

            Section {
                organizationHeader
                    .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 8, trailing: 16))
                    .listRowSeparator(.hidden)
                    .listRowBackground(Color.clear)
            }

            Section {
                if isLoading && displayMembers.isEmpty {
                    HStack(spacing: 10) {
                        ProgressView()
                        Text(NSLocalizedString("Loading members", comment: "Org members loading"))
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 12)
                } else if displayMembers.isEmpty {
                    Text(NSLocalizedString("No members yet. Invite collaborators to this organization.", comment: "Org members empty"))
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(displayMembers, id: \.user.id) { member in
                        ManagedMemberCard(
                            member: member,
                            canEdit: hasOrganizationPermission(3) && teamID != nil,
                            canRemove: hasOrganizationPermission(2) && teamID != nil,
                            isCurrentUser: member.user.id == model.currentAccountID,
                            onEdit: { editingMember = member },
                            onRemove: { Task { await remove(member) } },
                            onJoin: { Task { await join() } }
                        )
                        .listRowInsets(EdgeInsets())
                        .listRowSeparator(.hidden)
                    }
                }
                if let localError {
                    Text(localError).font(.caption).foregroundStyle(.red)
                }
            } header: {
                HStack {
                    RyntraSectionLabel(text: NSLocalizedString("Members", comment: "Members section"))
                    Spacer()
                    if hasOrganizationPermission(1), teamID != nil {
                        Button {
                            isInviting = true
                        } label: {
                            Image(systemName: "person.badge.plus")
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(.ryntraGreen)
                    }
                }
            }

            Section {
                if isLoading && projects.isEmpty {
                    HStack(spacing: 10) {
                        ProgressView()
                        Text(NSLocalizedString("Loading projects", comment: "Org projects loading"))
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 12)
                } else if let errorMessage, projects.isEmpty {
                    VStack(spacing: 10) {
                        EmptyStateView(
                            title: NSLocalizedString("Projects unavailable", comment: "Org projects error"),
                            systemImage: "exclamationmark.triangle",
                            message: errorMessage
                        )
                        Button {
                            Task { await loadDetail() }
                        } label: {
                            Label(NSLocalizedString("Retry", comment: "Common action"), systemImage: "arrow.clockwise")
                        }
                        .buttonStyle(.bordered)
                    }
                } else if projects.isEmpty {
                    EmptyStateView(
                        title: NSLocalizedString("No organization projects", comment: "Org projects empty"),
                        systemImage: "shippingbox",
                        message: NSLocalizedString(
                            "Projects transferred into this organization will appear here.",
                            comment: "Org projects empty hint"
                        )
                    )
                } else {
                    ForEach(projects, id: \.id) { project in
                        Button {
                            onProjectTap(project)
                        } label: {
                            VStack(alignment: .leading, spacing: 7) {
                                ProjectRow(
                                    project: project,
                                    showDescription: true,
                                    showStatus: true,
                                    showsDisclosureIndicator: false
                                )
                                HStack(spacing: 10) {
                                    Label(displayOrganization.name, systemImage: "building.2")
                                    Spacer(minLength: 0)
                                    Label(projectAccessSummary, systemImage: projectAccessSymbol)
                                }
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                            }
                        }
                        .buttonStyle(.plain)
                        .ryntraProjectContextMenu(
                            project,
                            onOpen: { onProjectTap(project) },
                            onCreateShareCard: { projectPendingShareCard = project },
                            canDelete: canDeleteProjects,
                            onDelete: { projectPendingDeletion = project },
                            onRemoveFromOrganization: access.canRemoveProjects
                                ? .some({ projectPendingRemoval = project })
                                : nil
                        )
                    }
                }
            } header: {
                HStack {
                    RyntraSectionLabel(
                        text: String.localizedStringWithFormat(
                            NSLocalizedString("%d projects", comment: "Project count"),
                            projects.count
                        )
                    )
                    Spacer()
                    if access.canAddProjects {
                        Button {
                            isAddingProjects = true
                        } label: {
                            Label(NSLocalizedString("Add projects", comment: "Organization add projects action"), systemImage: "plus")
                        }
                        .buttonStyle(.borderless)
                        .tint(Color.ryntraGreen)
                        .textCase(nil)
                    }
                }
            }

            if access.canLeave || access.canDelete {
                Section {
                    if access.canLeave {
                        Button(role: .destructive) {
                            isConfirmingLeave = true
                        } label: {
                            Label(
                                NSLocalizedString("Leave organization", comment: "Organization danger action"),
                                systemImage: "rectangle.portrait.and.arrow.right"
                            )
                        }
                    }
                    if access.canDelete {
                        Button(role: .destructive) {
                            isDeletingOrganization = true
                        } label: {
                            Label(
                                NSLocalizedString("Delete organization", comment: "Organization danger action"),
                                systemImage: "trash"
                            )
                        }
                    }
                } header: {
                    RyntraSectionLabel(text: NSLocalizedString("Danger zone", comment: "Organization danger section"))
                } footer: {
                    Text(NSLocalizedString(
                        "Deleting does not delete projects: they pass to the organization's owner.",
                        comment: "Organization danger footer"
                    ))
                }
                // AppKit gives every list button a bezel; these read as rows
                .buttonStyle(.borderless)
                .disabled(isManaging)
            }
        }
        .listStyle(.plain)
        .ryntraScreenBackdrop()
        .task(id: organization.id) {
            await loadDetail()
        }
        .sheet(isPresented: $isEditingOrganization) {
            OrganizationFormSheet(organization: displayOrganization) { updated in
                detail = updated
            }
            .environmentObject(model)
        }
        .sheet(isPresented: $isAddingProjects) {
            OrganizationProjectPickerSheet(organization: displayOrganization) {
                Task { await loadDetail() }
            }
            .environmentObject(model)
        }
        .sheet(isPresented: $isDeletingOrganization) {
            OrganizationDeleteSheet(organization: displayOrganization, onDeleted: onClose)
                .environmentObject(model)
        }
        .confirmationDialog(
            String.localizedStringWithFormat(
                NSLocalizedString("Leave %@?", comment: "Organization leave title"),
                displayOrganization.name
            ),
            isPresented: $isConfirmingLeave,
            titleVisibility: .visible
        ) {
            Button(NSLocalizedString("Leave", comment: "Organization leave action"), role: .destructive) {
                Task { await leave() }
            }
        } message: {
            Text(NSLocalizedString(
                "You will lose access to the organization and its projects until someone invites you again.",
                comment: "Organization leave message"
            ))
        }
        .confirmationDialog(
            String.localizedStringWithFormat(
                NSLocalizedString("Remove %@ from the organization?", comment: "Organization project removal title"),
                projectPendingRemoval?.title ?? ""
            ),
            isPresented: Binding(
                get: { projectPendingRemoval != nil },
                set: { if !$0 { projectPendingRemoval = nil } }
            ),
            titleVisibility: .visible,
            presenting: projectPendingRemoval
        ) { project in
            Button(NSLocalizedString("Remove", comment: "Organization project removal action"), role: .destructive) {
                Task { await removeFromOrganization(project) }
            }
        } message: { _ in
            Text(NSLocalizedString(
                "The organization will no longer manage this project and you will become its owner.",
                comment: "Organization project removal message"
            ))
        }
        .sheet(isPresented: $isInviting) {
            InviteMemberSheet(teamID: teamID) {
                await reloadMembers()
                isInviting = false
            }
        }
        .sheet(
            isPresented: Binding(
                get: { editingMember != nil },
                set: { if !$0 { editingMember = nil } }
            )
        ) {
            if let editingMember {
                MemberEditorSheet(
                    teamID: teamID,
                    member: editingMember,
                    showOrganizationPermissions: true
                ) {
                    await reloadMembers()
                    self.editingMember = nil
                }
            }
        }
        .sheet(
            isPresented: Binding(
                get: { projectPendingShareCard != nil },
                set: { if !$0 { projectPendingShareCard = nil } }
            )
        ) {
            if let projectPendingShareCard {
                ProjectShareCardStudio(project: projectPendingShareCard, versions: [])
            }
        }
        .sheet(
            isPresented: Binding(
                get: { projectPendingDeletion != nil },
                set: { if !$0 { projectPendingDeletion = nil } }
            )
        ) {
            if let projectPendingDeletion {
                ProjectDeleteSheet(project: projectPendingDeletion) {
                    projects.removeAll { $0.id == projectPendingDeletion.id }
                    self.projectPendingDeletion = nil
                }
                .environmentObject(model)
            }
        }
    }

    private var organizationHeader: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 14) {
                OrganizationIconView(iconURL: displayOrganization.iconUrl, name: displayOrganization.name, size: 72)

                VStack(alignment: .leading, spacing: 4) {
                    Text(displayOrganization.name).font(.title2.bold())
                    Text("@\(displayOrganization.slug)")
                        .font(.subheadline)
                        .foregroundStyle(Color.ryntraGreen)
                }
            }

            if !displayOrganization.description_.isEmpty {
                Text(displayOrganization.description_)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }

            Label {
                VStack(alignment: .leading, spacing: 2) {
                    Text(NSLocalizedString("Your access", comment: "Organization access heading"))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Text(organizationAccessSummary)
                        .font(.subheadline.weight(.medium))
                }
            } icon: {
                Image(systemName: currentMember?.isOwner == true ? "crown.fill" : "person.badge.key.fill")
                    .foregroundStyle(Color.ryntraGreen)
            }
            .accessibilityElement(children: .combine)

            let isCounting = isLoading && projects.isEmpty
            Grid(horizontalSpacing: 10, verticalSpacing: 10) {
                GridRow {
                    metricChip(
                        value: isCounting ? "—" : stats.downloads.formatted(.number),
                        label: NSLocalizedString("Downloads", comment: "Organization total"),
                        symbol: "arrow.down.circle.fill"
                    )
                    metricChip(
                        value: isCounting ? "—" : stats.followers.formatted(.number),
                        label: NSLocalizedString("Followers", comment: "Organization total"),
                        symbol: "heart.fill"
                    )
                }
                GridRow {
                    metricChip(
                        value: isCounting ? "—" : "\(stats.projectCount)",
                        label: NSLocalizedString("Projects", comment: "Projects"),
                        symbol: "shippingbox.fill"
                    )
                    metricChip(
                        value: "\(stats.memberCount)",
                        label: NSLocalizedString("Members", comment: "Members"),
                        symbol: "person.2.fill"
                    )
                }
            }

            HStack(spacing: 10) {
                if access.canEditDetails {
                    Button {
                        isEditingOrganization = true
                    } label: {
                        Label(NSLocalizedString("Edit", comment: "Organization edit action"), systemImage: "pencil")
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 4)
                    }
                    .buttonStyle(.bordered)
                    .tint(Color.ryntraGreen)
                }
                if let organizationURL = URL(string: "https://modrinth.com/organization/\(displayOrganization.slug)") {
                    Link(destination: organizationURL) {
                        Label(
                            NSLocalizedString("Open on Modrinth", comment: "Open org page"),
                            systemImage: "arrow.up.right.square"
                        )
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 4)
                    }
                    .buttonStyle(.bordered)
                    .tint(Color.ryntraGreen)
                }
            }
            .controlSize(.large)
        }
        .padding(16)
        .background(Color.ryntraSurface, in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.ryntraSeparator, lineWidth: 0.5))
    }

    private func metricChip(value: String, label: String, symbol: String) -> some View {
        HStack(spacing: 8) {
            Image(systemName: symbol).foregroundStyle(Color.ryntraGreen)
            VStack(alignment: .leading, spacing: 1) {
                Text(value).fontWeight(.bold)
                Text(label).font(.caption2).foregroundStyle(.secondary)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity)
        .background(Color.ryntraSurfaceRaised, in: RoundedRectangle(cornerRadius: 10))
    }

    private var projectAccessSymbol: String {
        currentMember?.isOwner == true ? "crown.fill" : "key.fill"
    }

    private var projectAccessSummary: String {
        guard let currentMember else {
            return NSLocalizedString("Access unavailable", comment: "Organization project access")
        }
        if currentMember.isOwner {
            return NSLocalizedString("Full project access", comment: "Organization project access")
        }
        let permissions = (currentMember.permissions as? NSNumber)?.int32Value ?? 0
        let labels = projectPermissionNames.enumerated().compactMap { index, label in
            permissions & (Int32(1) << index) != 0 ? label : nil
        }
        guard !labels.isEmpty else {
            return NSLocalizedString("View only", comment: "Organization project access")
        }
        if labels.count <= 2 { return labels.joined(separator: ", ") }
        return String.localizedStringWithFormat(
            NSLocalizedString("%d project permissions", comment: "Organization project access count"),
            labels.count
        )
    }

    private var organizationAccessSummary: String {
        guard let currentMember else {
            return NSLocalizedString("Your permissions could not be loaded", comment: "Organization access")
        }
        if currentMember.isOwner {
            return NSLocalizedString("Owner · full organization and project access", comment: "Organization access")
        }
        let organizationPermissions = (currentMember.organizationPermissions as? NSNumber)?.int32Value ?? 0
        let organizationCount = (0..<organizationPermissionNames.count).filter {
            organizationPermissions & (Int32(1) << $0) != 0
        }.count
        let projectPermissions = (currentMember.permissions as? NSNumber)?.int32Value ?? 0
        let projectCount = (0..<projectPermissionNames.count).filter {
            projectPermissions & (Int32(1) << $0) != 0
        }.count
        if organizationCount == 0, projectCount == 0 {
            return NSLocalizedString("View-only member", comment: "Organization access")
        }
        return String.localizedStringWithFormat(
            NSLocalizedString(
                "%d organization permissions · %d project permissions",
                comment: "Organization access counts"
            ),
            organizationCount,
            projectCount
        )
    }

    private var projectPermissionNames: [String] {
        [
            NSLocalizedString("Upload versions", comment: "Perm"),
            NSLocalizedString("Delete versions", comment: "Perm"),
            NSLocalizedString("Edit details", comment: "Perm"),
            NSLocalizedString("Edit description", comment: "Perm"),
            NSLocalizedString("Manage invites", comment: "Perm"),
            NSLocalizedString("Remove members", comment: "Perm"),
            NSLocalizedString("Edit members", comment: "Perm"),
            NSLocalizedString("Delete project", comment: "Perm"),
            NSLocalizedString("View analytics", comment: "Perm"),
            NSLocalizedString("View payouts", comment: "Perm"),
        ]
    }

    private var organizationPermissionNames: [String] {
        [
            NSLocalizedString("Edit organization", comment: "Perm"),
            NSLocalizedString("Manage invites", comment: "Perm"),
            NSLocalizedString("Remove members", comment: "Perm"),
            NSLocalizedString("Edit members", comment: "Perm"),
            NSLocalizedString("Add projects", comment: "Perm"),
            NSLocalizedString("Remove projects", comment: "Perm"),
            NSLocalizedString("Delete organization", comment: "Perm"),
            NSLocalizedString("Edit default project permissions", comment: "Perm"),
        ]
    }

    private func loadDetail() async {
        isLoading = true
        errorMessage = nil
        members = organization.members
        do {
            let loaded = try await model.loadOrganizationDetail(organization: organization)
            detail = loaded.organization
            projects = loaded.projects
            members = loaded.members
        } catch {
            errorMessage = error.localizedDescription
            // Keep list-level members if detail fails.
            if members.isEmpty {
                members = organization.members
            }
        }
        isLoading = false
    }

    private func reloadMembers() async {
        do {
            members = try await model.loadOrganizationMembers(organization: displayOrganization)
            localError = nil
        } catch {
            localError = error.localizedDescription
        }
    }

    @MainActor
    private func remove(_ member: ProjectMember) async {
        guard let teamID else { return }
        do {
            try await model.removeMember(teamID: teamID, userID: member.user.id)
            await reloadMembers()
        } catch {
            localError = error.localizedDescription
        }
    }

    @MainActor
    private func join() async {
        guard let teamID else { return }
        isManaging = true
        do {
            try await model.joinTeam(teamID: teamID)
            await reloadMembers()
        } catch {
            localError = error.localizedDescription
        }
        isManaging = false
    }

    /// Leaving and declining an invite are the same call: the user leaves the team.
    @MainActor
    private func leave() async {
        isManaging = true
        do {
            try await model.leaveOrganization(displayOrganization)
            onClose()
        } catch {
            localError = error.localizedDescription
        }
        isManaging = false
    }

    @MainActor
    private func removeFromOrganization(_ project: Project) async {
        isManaging = true
        do {
            try await model.removeProject(project, from: displayOrganization)
            await loadDetail()
        } catch {
            localError = error.localizedDescription
        }
        isManaging = false
    }
}

private struct OrganizationMemberRow: View {
    let member: ProjectMember

    var body: some View {
        HStack(spacing: 12) {
            RemoteImage(url: URL(string: member.user.avatarUrl ?? "")) { image in
                image.resizable().scaledToFill()
            } placeholder: {
                Circle().fill(.quaternary)
            }
            .frame(width: 44, height: 44)
            .clipShape(Circle())

            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(member.user.username).fontWeight(.semibold).lineLimit(1)
                    if member.isOwner {
                        Image(systemName: "crown.fill")
                            .font(.caption2)
                            .foregroundStyle(.orange)
                            .accessibilityLabel(NSLocalizedString("Owner", comment: "Org owner"))
                    }
                }
                Text(member.role.isEmpty ? NSLocalizedString("Member", comment: "Default role") : member.role)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            Spacer(minLength: 0)
            if !member.accepted {
                Text(NSLocalizedString("Pending", comment: "Invite pending"))
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(.orange)
            }
        }
        .padding(.vertical, 4)
        .opensUserProfile(member.user)
    }
}
