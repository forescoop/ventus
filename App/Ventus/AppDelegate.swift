//
//  AppDelegate.swift
//  Ventus
//
//  Created by southfox on 07/06/2017.
//  Copyright © 2023 southfox. All rights reserved.
//

import Ventus
import VentusFirebase
import VentusProviders
#if VENTUS_DEV && canImport(VentusWindguru)
import VentusWindguru
#endif

#if os(macOS)
import Cocoa
import SwiftUI

/// The Mac app's delegate. Since #578 the app itself is the SwiftUI
/// `VentusMacApp`, which owns the windows and menus; this delegate keeps the
/// launch work and the widget gallery.
final class AppDelegate: NSObject, NSApplicationDelegate {
    let environment = AppEnvironment(analytics: VentusFirebase())

    override init() {
        VentusProviders.register()
#if VENTUS_DEV && canImport(VentusWindguru)
        ForecastProviderRegistry.register(WindguruForecastService.option)
#endif
        super.init()
    }

    func applicationDidFinishLaunching(_ aNotification: Notification) {
        environment.analytics.configure()
        environment.syncRemoteConfig()
        ForecastAlertMacBackgroundRefresh.start()
    }

    @MainActor
    func addVentusWidget() {
        environment.analytics.log(.widgetAddRequested)
        let didOpenGallery = NSApp.sendAction(
            Selector(("showWidgetGallery:")),
            to: nil,
            from: nil
        )

        guard !didOpenGallery else { return }

        let alert = NSAlert()
        alert.messageText = "Add Ventus Widget".localized
        alert.informativeText = "Right-click an empty area of the desktop and choose Edit Widgets, or click the date and time in the menu bar and choose Edit Widgets at the bottom. Search for “Ventus”, choose a size and drag it to the desktop or Notification Center.".localized
        alert.addButton(withTitle: "Done".localized)

        if let window = NSApp.keyWindow ?? NSApp.mainWindow {
            alert.beginSheetModal(for: window)
        } else {
            alert.runModal()
        }
    }
}

#elseif os(iOS) || os(tvOS)

import UIKit
import SwiftUI

@UIApplicationMain
class AppDelegate: UIResponder, UIApplicationDelegate {
    let environment = AppEnvironment(analytics: VentusFirebase())

    override init() {
        VentusProviders.register()
#if VENTUS_DEV && canImport(VentusWindguru)
        ForecastProviderRegistry.register(WindguruForecastService.option)
#endif
        super.init()
    }

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        environment.analytics.configure()
        environment.syncRemoteConfig()
#if os(iOS)
        WatchAccountSync.shared.activate()
#endif
        ForecastAlertBackgroundRefresh.register()
        ForecastAlertBackgroundRefresh.schedule()
        return true
    }

    func application(
        _ application: UIApplication,
        configurationForConnecting connectingSceneSession: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        let configuration = UISceneConfiguration(name: nil, sessionRole: connectingSceneSession.role)
        configuration.delegateClass = SceneDelegate.self
        return configuration
    }

    func applicationWillResignActive(_ application: UIApplication) {
        // Sent when the application is about to move from active to inactive state. This can occur for certain types of temporary interruptions (such as an incoming phone call or SMS message) or when the user quits the application and it begins the transition to the background state.
        // Use this method to pause ongoing tasks, disable timers, and throttle down OpenGL ES frame rates. Games should use this method to pause the game.
    }


    func applicationDidEnterBackground(_ application: UIApplication) {
        // Use this method to release shared resources, save user data, invalidate timers, and store enough application state information to restore your application to its current state in case it is terminated later.
        // If your application supports background execution, this method is called instead of applicationWillTerminate: when the user quits.
        ForecastAlertBackgroundRefresh.schedule()
    }

    func applicationWillEnterForeground(_ application: UIApplication) {
        // Called as part of the transition from the background to the inactive state; here you can undo many of the changes made on entering the background.
    }

    func applicationDidBecomeActive(_ application: UIApplication) {
        // Restart any tasks that were paused (or not yet started) while the application was inactive. If the application was previously in the background, optionally refresh the user interface.
    }

    func applicationWillTerminate(_ application: UIApplication) {
        // Called when the application is about to terminate. Save data if appropriate. See also applicationDidEnterBackground:.
    }


}

class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?
    private var environment: AppEnvironment?

    func scene(
        _ scene: UIScene,
        willConnectTo session: UISceneSession,
        options connectionOptions: UIScene.ConnectionOptions
    ) {
        guard let windowScene = scene as? UIWindowScene else { return }

        let environment = (UIApplication.shared.delegate as? AppDelegate)?.environment ?? AppEnvironment()
        if let handoff = VentusForecastLink.takeFromAppClip() {
            environment.selectedSpotStore.save(handoff.spotId)
        }
        openForecast(
            from: connectionOptions.userActivities.first(where: { $0.activityType == NSUserActivityTypeBrowsingWeb })?.webpageURL,
            in: environment
        )
        let window = UIWindow(windowScene: windowScene)
        window.rootViewController = UIHostingController(rootView: ForecastDashboardView(environment: environment))
        window.makeKeyAndVisible()
        self.window = window
        self.environment = environment
    }

    func scene(_ scene: UIScene, continue userActivity: NSUserActivity) {
        guard userActivity.activityType == NSUserActivityTypeBrowsingWeb,
              let environment else { return }

        openForecast(from: userActivity.webpageURL, in: environment)
        window?.rootViewController = UIHostingController(rootView: ForecastDashboardView(environment: environment))
    }

    private func openForecast(from url: URL?, in environment: AppEnvironment) {
        guard let url,
              let host = url.host?.lowercased(),
              VentusForecastLink.hosts.contains(host) else { return }

        guard let link = VentusForecastLink(url: url) else { return }

        environment.selectedSpotStore.save(link.spotId)
    }
}

#elseif os(visionOS)

// visionOS uses VisionVentusApp's SwiftUI lifecycle.

#else

import UIKit

@UIApplicationMain
class AppDelegate: UIResponder, UIApplicationDelegate {

    var window: UIWindow?
}

#endif
