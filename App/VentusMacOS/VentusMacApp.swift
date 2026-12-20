#if os(macOS)
import SwiftUI
import Ventus

@main
struct VentusMacApp: App {
    @NSApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @AppStorage(VentusMenuBarExtra.isShownKey) private var showsMenuBarExtra = VentusMenuBarExtra.isShownByDefault

    private static let forecastWindowID = "forecast"

    private var menuBarExtraInserted: Binding<Bool> {
        Binding(
            get: { showsMenuBarExtra },
            set: { isInserted in
                guard isInserted != showsMenuBarExtra else { return }
                showsMenuBarExtra = isInserted
            }
        )
    }

    var body: some Scene {
        WindowGroup(id: Self.forecastWindowID) {
            ForecastDashboardView(environment: appDelegate.environment)
                .frame(minWidth: 900, minHeight: 650)
        }
        .defaultSize(width: 1_180, height: 820)
        .windowToolbarStyle(.unified)
        .commands {
            SidebarCommands()
            VentusMacCommands()
            CommandMenu("Widgets".localized) {
                Button("Add Ventus Widget…".localized) {
                    appDelegate.addVentusWidget()
                }
                .accessibilityIdentifier("widgets.addForecastWidget")
            }
        }

        Settings {
            VentusSettingsWindow(environment: appDelegate.environment)
        }

        MenuBarExtra(isInserted: menuBarExtraInserted) {
            VentusMenuBarContent(environment: appDelegate.environment, windowID: Self.forecastWindowID)
        } label: {
            VentusMenuBarLabel(environment: appDelegate.environment)
        }
        .menuBarExtraStyle(.window)
    }
}
#endif
