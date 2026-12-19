//
//  VentusMacApp.swift
//  Ventus
//
//  The Mac app as a SwiftUI app (#578): a window with a sidebar, toolbar
//  and inspector, plus View, Forecast, Location and Widgets menus. It
//  replaces the AppKit window and Main.storyboard.
//

#if os(macOS)
import SwiftUI
import Ventus

@main
struct VentusMacApp: App {
    @NSApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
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
    }
}
#endif
