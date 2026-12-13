import Foundation
import RyntraShared
import SwiftUI

enum RyntraDestination: Int, CaseIterable {
    case dashboard
    case projects
    case teams
    case analytics

    var label: String {
        switch self {
        case .dashboard: return NSLocalizedString("Dashboard", comment: "Navigation destination")
        case .projects: return NSLocalizedString("Projects", comment: "Navigation destination")
        case .teams: return NSLocalizedString("Teams", comment: "Navigation destination")
        case .analytics: return NSLocalizedString("Analytics", comment: "Navigation destination")
        }
    }

    var symbol: String {
        switch self {
        case .dashboard: return "square.grid.2x2.fill"
        case .projects: return "shippingbox.fill"
        case .teams: return "person.3.fill"
        case .analytics: return "chart.bar.fill"
        }
    }

    var platformSymbol: String {
        switch self {
        case .dashboard: return "square.grid.2x2"
        case .projects: return "shippingbox"
        case .teams: return "person.3"
        case .analytics: return "chart.bar"
        }
    }
}

struct RyntraTopBar: View {
    let title: String
    let avatarURL: String?
    let username: String
    let isRefreshing: Bool
    let onAvatarTap: () -> Void
    var showsBackButton = false
    var onBack: () -> Void = {}
    var showsAvatar = true
    var onSearchTap: (() -> Void)?
    var onNotificationsTap: (() -> Void)?
    var unreadNotificationCount = 0

    var body: some View {
        HStack(spacing: 8) {
            if showsBackButton {
                Button(action: onBack) {
                    Image(systemName: "chevron.left")
                        .ryntraMinimumTouchTarget()
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Back")
            }
            Text(title)
                .font(.largeTitle.bold())
                .lineLimit(2)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 8)
            if isRefreshing {
                ProgressView().padding(.trailing, 8)
            }
            if let onSearchTap {
                Button(action: onSearchTap) {
                    // A compass, not a magnifier: this opens the Modrinth catalogue,
                    // not a search of what is on screen.
                    Image(systemName: "safari")
                        .ryntraMinimumTouchTarget()
                }
                .buttonStyle(.plain)
                .accessibilityLabel(NSLocalizedString("Browse Modrinth", comment: "Navigation action"))
            }
            if let onNotificationsTap {
                Button(action: onNotificationsTap) {
                    Image(systemName: "bell")
                        .ryntraMinimumTouchTarget()
                        .overlay(alignment: .topTrailing) {
                            if unreadNotificationCount > 0 {
                                Text(unreadNotificationCount > 9 ? "9+" : "\(unreadNotificationCount)")
                                    .font(.system(size: 9, weight: .bold))
                                    .foregroundStyle(Color.ryntraOnAccent)
                                    .frame(minWidth: 15, minHeight: 15)
                                    .background(Color.ryntraGreen, in: Circle())
                            }
                        }
                }
                .buttonStyle(.plain)
                .accessibilityLabel(NSLocalizedString("Notifications", comment: "Navigation action"))
                .accessibilityValue(String.localizedStringWithFormat(
                    NSLocalizedString("%d unread", comment: "Notification unread count"),
                    unreadNotificationCount
                ))
            }
            if showsAvatar {
                Button(action: onAvatarTap) {
                    RemoteImage(url: URL(string: avatarURL ?? "")) { image in
                        image.resizable().scaledToFill()
                    } placeholder: {
                        Circle().fill(.quaternary)
                    }
                    .frame(width: 38, height: 38)
                    .clipShape(Circle())
                    .frame(minWidth: 44, minHeight: 44)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Open \(username)'s account")
            }
        }
        .padding(.horizontal, 20)
        .frame(minHeight: 76)
    }
}

struct RyntraTabBar: View {
    @Binding var selection: RyntraDestination
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.accessibilityReduceMotion) private var systemReduceMotion
    @AppStorage("reduceMotion") private var appReduceMotion = false

    var body: some View {
        HStack(spacing: 0) {
            ForEach(RyntraDestination.allCases, id: \.rawValue) { destination in
                Button {
                    if systemReduceMotion || appReduceMotion {
                        selection = destination
                    } else {
                        withAnimation(RyntraMotion.control) {
                            selection = destination
                        }
                    }
                } label: {
                    VStack(spacing: 2) {
                        Image(systemName: destination.symbol)
                            .font(.system(size: 18, weight: .semibold))
                            .frame(width: 38, height: 28)
                        Text(destination.label)
                            .font(.caption2.weight(selection == destination ? .semibold : .regular))
                            .lineLimit(2)
                            .multilineTextAlignment(.center)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .foregroundStyle(selection == destination ? Color.ryntraGreen : Color.secondary)
                    .frame(maxWidth: .infinity, minHeight: 54)
                    .background(
                        selection == destination ? selectedBackground : Color.clear,
                        in: RoundedRectangle(cornerRadius: 24)
                    )
                    .scaleEffect(selection == destination ? 1 : 0.97)
                    .overlay {
                        if selection == destination {
                            RoundedRectangle(cornerRadius: 24)
                                .stroke(Color.primary.opacity(0.16), lineWidth: 0.5)
                        }
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(selection == destination ? .isSelected : [])
            }
        }
        .padding(.horizontal, 4)
        .frame(minHeight: 60)
        .ryntraCapsuleGlass()
        .padding(.horizontal, 16)
        .padding(.top, 6)
        .padding(.bottom, 8)
        .animation(
            RyntraMotion.resolved(RyntraMotion.control, reduceMotion: systemReduceMotion || appReduceMotion),
            value: selection
        )
    }

    private var selectedBackground: Color {
        colorScheme == .dark ? Color.white.opacity(0.075) : Color.black.opacity(0.055)
    }
}

private extension View {
    @ViewBuilder
    func ryntraCapsuleGlass() -> some View {
#if compiler(>=6.2)
        // macOS has to be named explicitly: `*` resolves to the deployment
        // target there (14.0), and glassEffect needs 26.0.
        if #available(iOS 26.0, macOS 26.0, *) {
            glassEffect(.regular.interactive(), in: .capsule)
        } else {
            ryntraCapsuleMaterialFallback()
        }
#else
        ryntraCapsuleMaterialFallback()
#endif
    }

    private func ryntraCapsuleMaterialFallback() -> some View {
        background(.ultraThinMaterial, in: Capsule())
            .overlay {
                Capsule().stroke(Color.primary.opacity(0.16), lineWidth: 0.5)
            }
            .shadow(color: .black.opacity(0.14), radius: 14, y: 6)
    }
}

extension View {
    func ryntraChrome(
        title: String,
        dashboard: Dashboard,
        isRefreshing: Bool,
        onAvatarTap: @escaping () -> Void,
        showsBackButton: Bool = false,
        onBack: @escaping () -> Void = {},
        showsAvatar: Bool = true,
        onSearchTap: (() -> Void)? = nil,
        onNotificationsTap: (() -> Void)? = nil,
        unreadNotificationCount: Int = 0,
        windowTitle: String? = nil,
        usesSystemBackButton: Bool = false
    ) -> some View {
        modifier(
            RyntraChromeModifier(
                title: title,
                dashboard: dashboard,
                isRefreshing: isRefreshing,
                onAvatarTap: onAvatarTap,
                showsBackButton: showsBackButton,
                onBack: onBack,
                showsAvatar: showsAvatar,
                onSearchTap: onSearchTap,
                onNotificationsTap: onNotificationsTap,
                unreadNotificationCount: unreadNotificationCount,
                windowTitle: windowTitle,
                usesSystemBackButton: usesSystemBackButton
            )
        )
    }
}

private struct RyntraChromeModifier: ViewModifier {
    @AppStorage("themeStyle") private var storedThemeStyle = RyntraThemeStyle.platform.rawValue

    let title: String
    let dashboard: Dashboard
    let isRefreshing: Bool
    let onAvatarTap: () -> Void
    let showsBackButton: Bool
    let onBack: () -> Void
    let showsAvatar: Bool
    let onSearchTap: (() -> Void)?
    let onNotificationsTap: (() -> Void)?
    let unreadNotificationCount: Int
    /// Window title to use instead of `title`. Changing the navigation title
    /// makes SwiftUI rebuild the whole toolbar, and on macOS that rebuild is
    /// visible as the titlebar flickering on every tab switch. The tab screens
    /// pass a constant here so the toolbar stays put; `title` still drives the
    /// Ryntra theme's own top bar.
    var windowTitle: String?
    let usesSystemBackButton: Bool

    @ViewBuilder
    func body(content: Content) -> some View {
        if storedThemeStyle == RyntraThemeStyle.platform.rawValue {
            content
                .navigationTitle(windowTitle ?? title)
#if !os(macOS)
                .navigationBarTitleDisplayMode(showsBackButton ? .inline : .large)
#endif
                .toolbar {
                    if showsBackButton && !usesSystemBackButton {
                        ToolbarItem(placement: .ryntraLeading) {
                            Button(action: onBack) {
                                Image(systemName: "chevron.left")
                            }
                            .accessibilityLabel("Back")
                        }
                    }
                    ToolbarItemGroup(placement: .ryntraTrailing) {
                        if isRefreshing { ProgressView() }
                        if let onSearchTap {
                            Button(action: onSearchTap) {
                                Image(systemName: "safari")
                            }
                            .keyboardShortcut("f", modifiers: .command)
                            .accessibilityLabel(NSLocalizedString("Browse Modrinth", comment: "Navigation action"))
                            .help(NSLocalizedString("Browse Modrinth", comment: "Navigation action"))
                        }
                        if let onNotificationsTap {
                            Button(action: onNotificationsTap) {
                                Image(systemName: "bell")
                                    .overlay(alignment: .topTrailing) {
                                        if unreadNotificationCount > 0 {
                                            Circle().fill(Color.ryntraGreen).frame(width: 7, height: 7)
                                        }
                                    }
                            }
                            .accessibilityLabel(NSLocalizedString("Notifications", comment: "Navigation action"))
                            .accessibilityValue(String.localizedStringWithFormat(
                                NSLocalizedString("%d unread", comment: "Notification unread count"),
                                unreadNotificationCount
                            ))
                        }
                        if showsAvatar {
                            Button(action: onAvatarTap) {
                                RemoteImage(url: URL(string: dashboard.account.avatarUrl ?? "")) { image in
                                    image.resizable().scaledToFill()
                                } placeholder: {
                                    Circle().fill(.quaternary)
                                }
                                .frame(width: 32, height: 32)
                                .clipShape(Circle())
                            }
                            .accessibilityLabel("Open \(dashboard.account.username)'s account")
                        }
                    }
                }
        } else {
            content
#if !os(macOS)
                // On macOS the equivalent placement is the window toolbar, and
                // hiding that takes the whole titlebar — window controls
                // included — with it.
                .toolbar(.hidden, for: .navigationBar)
#endif
                .safeAreaInset(edge: .top, spacing: 0) {
                    RyntraTopBar(
                        title: title,
                        avatarURL: dashboard.account.avatarUrl,
                        username: dashboard.account.username,
                        isRefreshing: isRefreshing,
                        onAvatarTap: onAvatarTap,
                        showsBackButton: showsBackButton,
                        onBack: onBack,
                        showsAvatar: showsAvatar,
                        onSearchTap: onSearchTap,
                        onNotificationsTap: onNotificationsTap,
                        unreadNotificationCount: unreadNotificationCount
                    )
                }
        }
    }
}

/// Where a screen's search field lives.
///
/// The system search bar belongs to the navigation bar, so it only exists on iOS in the
/// platform theme. The Ryntra theme hides the navigation bar for its own top bar, which
/// took a `searchable` field down with it, and on macOS the field would land in the window
/// titlebar and shift the rest of the toolbar as tabs change. Both keep the field in the
/// content instead.
enum RyntraSearchPlacement {
    static func usesSystemSearchBar(themeStyle: String) -> Bool {
#if os(macOS)
        false
#else
        themeStyle == RyntraThemeStyle.platform.rawValue
#endif
    }
}

extension View {
    /// The system search bar, when ``RyntraSearchPlacement`` says the screen has one
    @ViewBuilder
    func ryntraSystemSearch(
        text: Binding<String>,
        prompt: String,
        isEnabled: Bool,
        onSubmit: @escaping () -> Void = {}
    ) -> some View {
#if os(macOS)
        self
#else
        if isEnabled {
            searchable(text: text, prompt: prompt)
                .onSubmit(of: .search, onSubmit)
        } else {
            self
        }
#endif
    }
}

/// The in-content search field used where there is no system search bar
struct RyntraSearchField: View {
    @Binding var text: String
    let prompt: String
    var onSubmit: () -> Void = {}

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
            TextField(prompt, text: $text)
                .textFieldStyle(.plain)
                .ryntraNoAutocapitalization()
                .autocorrectionDisabled()
                .submitLabel(.search)
                .onSubmit(onSubmit)
            if !text.isEmpty {
                Button {
                    text = ""
                } label: {
                    Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(NSLocalizedString("Clear search", comment: "Search action"))
            }
        }
        .padding(.horizontal, 12)
        .frame(minHeight: 40)
        .background(Color.ryntraSurface, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
    }
}
