import RyntraShared
import SwiftUI

struct NotificationsView: View {
    @EnvironmentObject private var model: AppModel
    @State private var isArchiveVisible = false
    let onOpenProject: (String) -> Void
    var onOpenFollowed: (() -> Void)?

    private var visibleNotifications: [ModrinthNotification] {
        model.notifications.filter { isRead($0) == isArchiveVisible }
    }

    var body: some View {
        List {
            Section {
                Picker(NSLocalizedString("Notifications", comment: "Notifications filter"), selection: $isArchiveVisible) {
                    Text(NSLocalizedString("Inbox", comment: "Notifications filter")).tag(false)
                    Text(NSLocalizedString("Archive", comment: "Notifications filter")).tag(true)
                }
                .pickerStyle(.segmented)
                .labelsHidden()
                .ryntraCompactSegments()
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets())
            }

            if let onOpenFollowed {
                Section {
                    FollowedProjectsEntry(action: onOpenFollowed)
                        .listRowBackground(Color.clear)
                        .listRowInsets(EdgeInsets())
                }
            }

            // Above the list, so a failed refresh is seen without scrolling a long inbox
            if let error = model.notificationsError {
                Section {
                    Text(error).foregroundStyle(.red)
                    Button(NSLocalizedString("Retry", comment: "Common retry")) {
                        Task { await model.refreshNotifications() }
                    }
                }
            }

            Section {
                if model.isNotificationsLoading && model.notifications.isEmpty {
                    HStack(spacing: 10) {
                        Spacer()
                        ProgressView()
                        Text(NSLocalizedString("Loading notifications", comment: "Notifications loading"))
                            .foregroundStyle(.secondary)
                        Spacer()
                    }
                    .padding(.vertical, 24)
                } else if visibleNotifications.isEmpty {
                    VStack(spacing: 10) {
                        Image(systemName: isArchiveVisible ? "archivebox" : "bell")
                            .font(.title2)
                            .foregroundStyle(.secondary)
                        Text(NSLocalizedString(
                            isArchiveVisible ? "No archived notifications" : "No new notifications",
                            comment: "Notifications empty state"
                        ))
                            .font(.headline)
                        Text(NSLocalizedString(
                            isArchiveVisible ? "Read notifications will appear here." : "Updates from Modrinth will appear here.",
                            comment: "Notifications empty hint"
                        ))
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 34)
                } else {
                    ForEach(visibleNotifications, id: \.id) { notification in
                        Button {
                            Task { await model.markNotificationRead(notification) }
                            if let projectReference = notification.projectReference {
                                onOpenProject(projectReference)
                            } else if let url = notification.modrinthURL {
                                ryntraOpenExternalURL(url)
                            }
                        } label: {
                            NotificationRow(
                                notification: notification,
                                isRead: isRead(notification)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
            } header: {
                HStack {
                    Text(String(format: NSLocalizedString("%d unread", comment: "Notification unread count"), model.unreadNotificationCount))
                    Spacer()
                    if !isArchiveVisible && model.unreadNotificationCount > 0 {
                        Button(NSLocalizedString("Mark all read", comment: "Notifications action")) {
                            Task { await model.markAllNotificationsRead() }
                        }
                    }
                }
            } footer: {
                Text(NSLocalizedString("Loaded directly from your Modrinth account.", comment: "Notification source"))
            }
        }
        .ryntraGroupedListStyle()
        .ryntraGroupedListBackdrop()
        .refreshable { await model.refreshNotifications() }
        .task { await model.refreshNotifications() }
    }

    private func isRead(_ notification: ModrinthNotification) -> Bool {
        notification.read || model.locallyReadNotificationIDs.contains(notification.id)
    }
}

private struct NotificationRow: View {
    let notification: ModrinthNotification
    let isRead: Bool

    var body: some View {
        let content = notification.localizedContent
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: notification.symbol)
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(Color.ryntraGreen)
                .frame(width: 34, height: 34)
                .background(Color.ryntraGreen.opacity(0.13), in: Circle())
            VStack(alignment: .leading, spacing: 4) {
                Text(content.title)
                    .font(.subheadline.weight(isRead ? .medium : .bold))
                    .foregroundStyle(.primary)
                Text(content.body)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .lineLimit(4)
                Text(notification.localCreatedLabel)
                    .font(.caption2)
                    .foregroundStyle(.tertiary)
            }
            Spacer(minLength: 4)
            if !isRead {
                Circle().fill(Color.ryntraGreen).frame(width: 8, height: 8).padding(.top, 6)
            }
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
        .accessibilityValue(isRead
            ? NSLocalizedString("Read", comment: "Notification state")
            : NSLocalizedString("Unread", comment: "Notification state"))
    }
}

private let notificationISO8601WithFractionalSeconds: ISO8601DateFormatter = {
    let formatter = ISO8601DateFormatter()
    formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
    return formatter
}()

private let notificationISO8601 = ISO8601DateFormatter()

extension ModrinthNotification {
    var localizedContent: (title: String, body: String) {
        let project = projectTitle?.isEmpty == false ? projectTitle : nil
        let version = versionTitle?.isEmpty == false ? versionTitle : nil
        switch type {
        case "project_update":
            let body: String
            if let project, let version {
                body = String(
                    format: NSLocalizedString("For %@, version %@ is available.", comment: "Project update notification"),
                    project,
                    version
                )
            } else if let project {
                body = String(
                    format: NSLocalizedString("%@ has a new update on Modrinth.", comment: "Project update notification"),
                    project
                )
            } else {
                body = NSLocalizedString("A project you follow has a new update on Modrinth.", comment: "Project update notification")
            }
            return (NSLocalizedString("Project update", comment: "Notification title"), body)
        case "team_invite":
            return (
                NSLocalizedString("Team invitation", comment: "Notification title"),
                NSLocalizedString("You received a new team invitation on Modrinth.", comment: "Team invite notification")
            )
        case "status_change":
            let body = project.map {
                String(format: NSLocalizedString("The status of %@ changed on Modrinth.", comment: "Status notification"), $0)
            } ?? NSLocalizedString("The status of one of your projects changed on Modrinth.", comment: "Status notification")
            return (NSLocalizedString("Project status changed", comment: "Notification title"), body)
        case "moderator_message":
            let body = project.map {
                String(format: NSLocalizedString("Modrinth sent new feedback about %@.", comment: "Moderator notification"), $0)
            } ?? NSLocalizedString("Modrinth sent new feedback about one of your projects.", comment: "Moderator notification")
            return (NSLocalizedString("Moderator message", comment: "Notification title"), body)
        default:
            return (
                title.replacingOccurrences(of: "**", with: "").replacingOccurrences(of: "__", with: ""),
                text.replacingOccurrences(of: "**", with: "").replacingOccurrences(of: "__", with: "")
            )
        }
    }

    var localCreatedLabel: String {
        guard let date = notificationISO8601WithFractionalSeconds.date(from: created)
                ?? notificationISO8601.date(from: created) else {
            return created
        }
        if Calendar.current.isDateInToday(date) {
            return date.formatted(date: .omitted, time: .shortened)
        }
        return date.formatted(date: .abbreviated, time: .shortened)
    }

    var symbol: String {
        switch type {
        case "project_update": return "shippingbox.and.arrow.backward"
        case "team_invite": return "person.badge.plus"
        case "status_change": return "checkmark.seal"
        case "moderator_message": return "text.bubble"
        default: return "bell"
        }
    }

    var modrinthURL: URL? {
        if link.hasPrefix("https://") || link.hasPrefix("http://") { return URL(string: link) }
        return URL(string: "https://modrinth.com/\(link.trimmingCharacters(in: CharacterSet(charactersIn: "/")))")
    }

}
