//
//  ForecastWidgetProvider.swift
//  Ventus package
//
//  Created by Javier Fuchs on 8/15/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if canImport(WidgetKit) && !os(tvOS)
import Ventus
import VentusProviders
import SwiftUI
import WidgetKit

public struct ForecastWidgetProvider: TimelineProvider, Sendable {
    private let environment = AppEnvironment()

    public init() {
        VentusProviders.register()
    }

    public func placeholder(in context: Context) -> ForecastWidgetEntry { .placeholder }

    public func getSnapshot(in context: Context, completion: @escaping @Sendable (ForecastWidgetEntry) -> Void) {
        Task {
            let (snapshot, _) = await currentSnapshot()
            completion(entries(from: snapshot).first ?? .needsUpdate)
        }
    }

    public func getTimeline(in context: Context, completion: @escaping @Sendable (Timeline<ForecastWidgetEntry>) -> Void) {
        Task {
            let (snapshot, isFresh) = await currentSnapshot()
            let nextReload = Date().addingTimeInterval(isFresh ? Self.reloadInterval : Self.retryInterval)
            completion(Timeline(entries: entries(from: snapshot), policy: .after(nextReload)))
        }
    }

    private static let snapshotFreshnessWindow: TimeInterval = 50 * 60
    private static let reloadInterval: TimeInterval = 3 * 3_600
    private static let retryInterval: TimeInterval = 3_600

    private func entries(from snapshot: SharedForecastSnapshot?) -> [ForecastWidgetEntry] {
        guard let snapshot else { return [.needsUpdate] }
        return ForecastWidgetEntryBuilder.timeline(from: snapshot, sources: sources, environment: environment)
    }

    private func currentSnapshot() async -> (snapshot: SharedForecastSnapshot?, isFresh: Bool) {
        let store = environment.sharedForecastSnapshotStore
        let saved = store.load()
        if let saved, Date().timeIntervalSince(saved.date) < Self.snapshotFreshnessWindow {
            return (saved, true)
        }
        let spotID = environment.selectedSpotStore.load()
        let coordinate = environment.selectedSpotStore.selectedCoordinate
        let fetched = await fetchSnapshot(replacing: saved)
        let latest = store.load()
        if let latest, latest.date != saved?.date {
            return (latest, true)
        }
        guard let fetched, (latest == nil) == (saved == nil) else { return (latest, false) }
        let currentCoordinate = environment.selectedSpotStore.selectedCoordinate
        guard environment.selectedSpotStore.load() == spotID,
              currentCoordinate?.latitude == coordinate?.latitude,
              currentCoordinate?.longitude == coordinate?.longitude else { return (latest, false) }
        store.saveWithoutReloadingWidgets(fetched)
        return (fetched, true)
    }

    private func fetchSnapshot(replacing previous: SharedForecastSnapshot?) async -> SharedForecastSnapshot? {
        let spotID = ForecastPlaceLoader.knownSpotID(
            environment.selectedSpotStore.load(),
            savedLocations: environment.savedMapLocationStore.load()
        )
        let savedLocationName = environment.savedMapLocationStore.load().first(where: { $0.spotID == spotID })?.name

        let selectedCoordinate = environment.selectedSpotStore.selectedCoordinate
        let modelIDs = environment.selectedModelIDs(forSpot: spotID, coordinate: selectedCoordinate)
        if let location = selectedCoordinate.map(ForecastPlaceLoader.location(for:))
            ?? ForecastPlaceLoader.location(forSpotID: spotID, savedLocations: environment.savedMapLocationStore.load()) {
            let name = selectedCoordinate?.locationName ?? savedLocationName
            return await withTimeout(seconds: 12) {
                let loaded = await ForecastCallPolicy.$usesOnlySavedLimitedData.withValue(true) {
                    await ForecastPlaceLoader.forecast(at: location, modelIDs: modelIDs)
                }
                guard let forecast = loaded else { return nil }
                return ForecastWidgetEntryBuilder.snapshot(from: forecast, coordinateLocationName: name, replacing: previous, environment: environment)
            }
        }
        return nil
    }

    private func withTimeout<T: Sendable>(seconds: TimeInterval, operation: @escaping @Sendable () async -> T?) async -> T? {
        await withTaskGroup(of: T?.self) { group in
            group.addTask { await operation() }
            group.addTask {
                try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000))
                return nil
            }
            let result = await group.next() ?? nil
            group.cancelAll()
            return result ?? nil
        }
    }

    private var sources: [String] {
        let spotID = ForecastPlaceLoader.knownSpotID(
            environment.selectedSpotStore.load(),
            savedLocations: environment.savedMapLocationStore.load()
        )
        let modelIDs = environment.selectedModelIDs(forSpot: spotID, coordinate: environment.selectedSpotStore.selectedCoordinate)
        return ForecastProviderRegistry.current.sourceShortNames(for: modelIDs)
    }
}

#if DEBUG
#Preview("Provider result") {
    ForecastWidgetView(entry: .placeholder, theme: .system)
        .frame(width: 320, height: 150)
        .padding()
        .background(.blue.gradient)
}
#endif
#endif
