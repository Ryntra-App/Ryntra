import PhotosUI
import RyntraShared
import SwiftUI

/// Creating and editing an organization share this form. With no `organization` it
/// creates: the URL follows the name, as on the website, until it is edited, and there
/// is no icon yet because Modrinth only takes one for an organization that exists.
struct OrganizationFormSheet: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.dismiss) private var dismiss

    let organization: Organization?
    var limits: OrganizationLimits?
    let onSaved: (Organization) -> Void

    @State private var name: String
    @State private var slug: String
    @State private var summary: String
    @State private var isSlugEdited: Bool
    @State private var iconItem: PhotosPickerItem?
    @State private var pendingIcon: ProjectFileUpload?
    @State private var pendingIconImage: Image?
    @State private var removesIcon = false
    @State private var iconError: String?
    @State private var isSaving = false
    @State private var errorMessage: String?

    init(organization: Organization?, limits: OrganizationLimits? = nil, onSaved: @escaping (Organization) -> Void) {
        self.organization = organization
        self.limits = limits
        self.onSaved = onSaved
        _name = State(initialValue: organization?.name ?? "")
        _slug = State(initialValue: organization?.slug ?? "")
        _summary = State(initialValue: organization?.description_ ?? "")
        _isSlugEdited = State(initialValue: organization != nil)
    }

    private var rules: OrganizationRules { OrganizationRules.shared }
    private var isNameValid: Bool { rules.isNameValid(name: name) }
    private var isSlugValid: Bool { rules.isSlugValid(slug: slug) }
    private var isSummaryValid: Bool { rules.isSummaryValid(summary: summary) }

    private var hasChanges: Bool {
        guard let organization else { return true }
        return pendingIcon != nil || removesIcon ||
            !OrganizationEdit.companion.between(organization: organization, name: name, slug: slug, summary: summary).isEmpty
    }

    private var canSave: Bool {
        isNameValid && isSlugValid && isSummaryValid && hasChanges && !isSaving
    }

    var body: some View {
        NavigationStack {
            Form {
                if let organization {
                    iconSection(organization)
                }

                Section {
                    TextField(NSLocalizedString("Name", comment: "Organization form field"), text: $name)
                        .onChange(of: name) { value in
                            if !isSlugEdited { slug = rules.slugFromName(name: value) }
                        }
                } header: {
                    Text(NSLocalizedString("Name", comment: "Organization form field"))
                } footer: {
                    if !name.isEmpty, !isNameValid {
                        Text(NSLocalizedString("Use 3 to 64 characters.", comment: "Organization name rule"))
                            .foregroundStyle(.red)
                    }
                }

                Section {
                    TextField(
                        NSLocalizedString("URL", comment: "Organization form field"),
                        text: Binding(
                            get: { slug },
                            set: { value in
                                slug = value.trimmingCharacters(in: .whitespaces)
                                isSlugEdited = true
                            }
                        )
                    )
                    .autocorrectionDisabled()
                    .ryntraNoAutocapitalization()
                } header: {
                    Text(NSLocalizedString("URL", comment: "Organization form field"))
                } footer: {
                    if !slug.isEmpty, !isSlugValid {
                        Text(NSLocalizedString(
                            "Use 3 to 64 letters, digits, dots, dashes or underscores.",
                            comment: "Organization URL rule"
                        ))
                        .foregroundStyle(.red)
                    } else {
                        Text("modrinth.com/organization/\(slug.isEmpty ? "…" : slug)")
                    }
                }

                Section {
                    TextField(
                        NSLocalizedString("An organization for…", comment: "Organization summary placeholder"),
                        text: $summary,
                        axis: .vertical
                    )
                    .lineLimit(3...6)
                } header: {
                    Text(NSLocalizedString("Summary", comment: "Organization form field"))
                } footer: {
                    if !summary.isEmpty, !isSummaryValid {
                        Text(NSLocalizedString("Use 3 to 256 characters.", comment: "Organization summary rule"))
                            .foregroundStyle(.red)
                    } else if organization == nil {
                        Text(NSLocalizedString(
                            "You will be the owner. You can invite members and transfer ownership at any time.",
                            comment: "Organization creation note"
                        ))
                    }
                }

                if let errorMessage {
                    Section {
                        Text(errorMessage).foregroundStyle(.red)
                    }
                }
            }
            .formStyle(.grouped)
            .navigationTitle(organization == nil
                ? NSLocalizedString("Create organization", comment: "Organization form title")
                : NSLocalizedString("Edit organization", comment: "Organization form title"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(NSLocalizedString("Cancel", comment: "Cancel")) { dismiss() }
                        .disabled(isSaving)
                }
                ToolbarItem(placement: .confirmationAction) {
                    if isSaving {
                        ProgressView().controlSize(.small)
                    } else {
                        Button(organization == nil
                            ? NSLocalizedString("Create", comment: "Organization form action")
                            : NSLocalizedString("Save", comment: "Organization form action")) {
                            Task { await save() }
                        }
                        .disabled(!canSave)
                    }
                }
            }
        }
        .interactiveDismissDisabled(isSaving)
        .onChange(of: iconItem) { item in
            guard let item else { return }
            Task { await loadIcon(item) }
        }
#if os(macOS)
        // A Mac sheet sizes itself to its content, and a Form has no intrinsic height
        .frame(minWidth: 440, minHeight: 520)
#endif
    }

    private func iconSection(_ organization: Organization) -> some View {
        Section {
            HStack(spacing: 16) {
                Group {
                    if let pendingIconImage {
                        pendingIconImage.resizable().scaledToFill()
                    } else {
                        OrganizationIconView(
                            iconURL: removesIcon ? nil : organization.iconUrl,
                            name: organization.name,
                            size: 64
                        )
                    }
                }
                .frame(width: 64, height: 64)
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                VStack(alignment: .leading, spacing: 8) {
                    PhotosPicker(selection: $iconItem, matching: .images) {
                        Label(NSLocalizedString("Change icon", comment: "Organization icon action"), systemImage: "photo")
                    }
                    if pendingIcon != nil || (organization.iconUrl != nil && !removesIcon) {
                        Button(role: .destructive) {
                            pendingIcon = nil
                            pendingIconImage = nil
                            removesIcon = true
                        } label: {
                            Label(NSLocalizedString("Remove icon", comment: "Organization icon action"), systemImage: "trash")
                        }
                    }
                }
                .buttonStyle(.borderless)
            }
            .disabled(isSaving)
        } footer: {
            if let iconError {
                Text(iconError).foregroundStyle(.red)
            }
        }
    }

    @MainActor private func loadIcon(_ item: PhotosPickerItem) async {
        iconError = nil
        do {
            let upload = try await ProjectImageUploadReader.load(
                item,
                baseName: "icon",
                maxBytes: Int(OrganizationRules.shared.ICON_BYTES)
            )
            pendingIcon = upload
            removesIcon = false
            if let data = try await item.loadTransferable(type: Data.self) {
#if os(macOS)
                pendingIconImage = NSImage(data: data).map(Image.init(nsImage:))
#else
                pendingIconImage = UIImage(data: data).map(Image.init(uiImage:))
#endif
            }
        } catch ProjectImageUploadError.tooLarge {
            iconError = NSLocalizedString("Icons must be 512 KiB or smaller.", comment: "Organization icon size limit")
        } catch {
            iconError = error.localizedDescription
        }
        iconItem = nil
    }

    @MainActor private func save() async {
        isSaving = true
        errorMessage = nil
        do {
            let saved: Organization
            if let organization {
                saved = try await model.updateOrganization(
                    organization,
                    name: name,
                    slug: slug,
                    summary: summary,
                    icon: pendingIcon,
                    removeIcon: removesIcon
                )
            } else {
                saved = try await model.createOrganization(name: name, slug: slug, summary: summary)
            }
            onSaved(saved)
            dismiss()
        } catch {
            errorMessage = error.localizedDescription
        }
        isSaving = false
    }
}

/// The user's own projects outside any organization, picked several at once as on the website.
struct OrganizationProjectPickerSheet: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.dismiss) private var dismiss

    let organization: Organization
    let onAdded: () -> Void

    @State private var projects: [Project] = []
    @State private var selection: Set<String> = []
    @State private var isLoading = true
    @State private var isSaving = false
    @State private var errorMessage: String?

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text(NSLocalizedString(
                        "Only projects you own that are not in an organization can be added. The organization's owner becomes their owner; you stay on their team.",
                        comment: "Organization add projects hint"
                    ))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                }

                Section {
                    if isLoading {
                        HStack(spacing: 10) {
                            ProgressView()
                            Text(NSLocalizedString("Loading your projects", comment: "Organization add projects loading"))
                                .foregroundStyle(.secondary)
                        }
                    } else if projects.isEmpty {
                        EmptyStateView(
                            title: NSLocalizedString("No projects to add", comment: "Organization add projects empty"),
                            systemImage: "shippingbox",
                            message: NSLocalizedString(
                                "All projects you own are already in an organization, or you do not own any yet.",
                                comment: "Organization add projects empty hint"
                            )
                        )
                    } else {
                        ForEach(projects, id: \.id) { project in
                            Button {
                                toggle(project)
                            } label: {
                                HStack(spacing: 12) {
                                    ProjectRow(
                                        project: project,
                                        showDescription: false,
                                        showStatus: false,
                                        showsDisclosureIndicator: false
                                    )
                                    Image(systemName: selection.contains(project.id) ? "checkmark.circle.fill" : "circle")
                                        .font(.title3)
                                        .foregroundStyle(selection.contains(project.id) ? Color.ryntraGreen : .secondary)
                                }
                                .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                            .accessibilityAddTraits(selection.contains(project.id) ? .isSelected : [])
                        }
                    }
                }

                if let errorMessage {
                    Section {
                        Text(errorMessage).foregroundStyle(.red)
                    }
                }
            }
            .formStyle(.grouped)
            .navigationTitle(NSLocalizedString("Add projects", comment: "Organization add projects title"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(NSLocalizedString("Cancel", comment: "Cancel")) { dismiss() }
                        .disabled(isSaving)
                }
                ToolbarItem(placement: .confirmationAction) {
                    if isSaving {
                        ProgressView().controlSize(.small)
                    } else {
                        Button(NSLocalizedString("Add", comment: "Organization add projects action")) {
                            Task { await add() }
                        }
                        .disabled(selection.isEmpty)
                    }
                }
            }
        }
        .interactiveDismissDisabled(isSaving)
        .task { await load() }
#if os(macOS)
        .frame(minWidth: 460, minHeight: 520)
#endif
    }

    private func toggle(_ project: Project) {
        if selection.contains(project.id) {
            selection.remove(project.id)
        } else {
            selection.insert(project.id)
        }
    }

    @MainActor private func load() async {
        isLoading = true
        do {
            projects = try await model.loadTransferableProjects()
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor private func add() async {
        isSaving = true
        errorMessage = nil
        do {
            // Keep the list's order rather than the set's, so a failure stops at a predictable project
            let ids = projects.map(\.id).filter(selection.contains)
            try await model.addProjects(ids, to: organization)
            onAdded()
            dismiss()
        } catch {
            errorMessage = error.localizedDescription
        }
        isSaving = false
    }
}

/// The website's guard: the organization's name has to be typed before it is deleted.
struct OrganizationDeleteSheet: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.dismiss) private var dismiss

    let organization: Organization
    let onDeleted: () -> Void

    @State private var confirmation = ""
    @State private var isDeleting = false
    @State private var errorMessage: String?

    private var isConfirmed: Bool {
        confirmation.trimmingCharacters(in: .whitespacesAndNewlines) == organization.name
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Label {
                        Text(NSLocalizedString(
                            "This deletes the organization for good. Its projects are not deleted: they pass to the organization's owner.",
                            comment: "Organization deletion warning"
                        ))
                    } icon: {
                        Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(.red)
                    }
                }

                Section {
                    TextField(
                        NSLocalizedString("Organization name", comment: "Organization deletion confirmation"),
                        text: $confirmation
                    )
                    .disabled(isDeleting)
                } header: {
                    Text(String.localizedStringWithFormat(
                        NSLocalizedString("Type “%@” to confirm", comment: "Project deletion confirmation hint"),
                        organization.name
                    ))
                }

                if let errorMessage {
                    Section {
                        Text(errorMessage).foregroundStyle(.red)
                    }
                }

                Section {
                    Button(role: .destructive) {
                        Task { await delete() }
                    } label: {
                        HStack {
                            if isDeleting { ProgressView().controlSize(.small) }
                            Text(NSLocalizedString("Delete organization", comment: "Organization deletion action"))
                        }
                        .frame(maxWidth: .infinity)
                    }
                    .disabled(!isConfirmed || isDeleting)
                }
            }
            .formStyle(.grouped)
            .navigationTitle(String.localizedStringWithFormat(
                NSLocalizedString("Delete %@?", comment: "Organization deletion title"),
                organization.name
            ))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(NSLocalizedString("Cancel", comment: "Cancel")) { dismiss() }
                        .disabled(isDeleting)
                }
            }
        }
        .interactiveDismissDisabled(isDeleting)
#if os(macOS)
        .frame(minWidth: 420, minHeight: 380)
#endif
    }

    @MainActor private func delete() async {
        isDeleting = true
        errorMessage = nil
        do {
            try await model.deleteOrganization(organization)
            dismiss()
            onDeleted()
        } catch {
            errorMessage = error.localizedDescription
        }
        isDeleting = false
    }
}

/// A pending invite: the organization is visible, but nothing in it works until it is accepted.
struct OrganizationInviteCard: View {
    let organization: Organization
    let isWorking: Bool
    let onAccept: () -> Void
    let onDecline: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Label {
                Text(String.localizedStringWithFormat(
                    NSLocalizedString("You are invited to %@", comment: "Organization invite title"),
                    organization.name
                ))
                .font(.headline)
            } icon: {
                Image(systemName: "envelope.badge.fill").foregroundStyle(Color.ryntraGreen)
            }
            Text(NSLocalizedString(
                "Accept to get access to the organization and its projects.",
                comment: "Organization invite message"
            ))
            .font(.footnote)
            .foregroundStyle(.secondary)
            HStack(spacing: 10) {
                Button(role: .destructive, action: onDecline) {
                    Text(NSLocalizedString("Decline", comment: "Organization invite action"))
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.bordered)
                Button(action: onAccept) {
                    Text(NSLocalizedString("Accept", comment: "Organization invite action"))
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .tint(Color.ryntraGreen)
            }
            .controlSize(.large)
            .disabled(isWorking)
        }
        .padding(16)
        .background(Color.ryntraSurface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

/// An organization's icon, or its initial on a tile while there is none.
struct OrganizationIconView: View {
    let iconURL: String?
    let name: String
    var size: CGFloat = 56

    var body: some View {
        RemoteImage(url: URL(string: iconURL ?? "")) { image in
            image.resizable().scaledToFill()
        } placeholder: {
            RoundedRectangle(cornerRadius: size * 0.22, style: .continuous)
                .fill(.quaternary)
                .overlay {
                    Text(String(name.prefix(1)).uppercased())
                        .fontWeight(.bold)
                        .foregroundStyle(.secondary)
                }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: size * 0.22, style: .continuous))
    }
}
