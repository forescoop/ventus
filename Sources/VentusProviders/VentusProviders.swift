import Foundation
import Ventus
import VentusOpenMeteo
import VentusMetNorway
import VentusAccuWeather
import VentusWeatherKit
import VentusPirateWeather
import VentusStormglass

public enum VentusProviders {
    public static let keychainGroupKey = "VentusKeychainGroup"

    public static func register(bundle: Bundle = .main) {
        if let group = keychainGroup(in: bundle) {
            ForecastProviderKeys.store = KeychainForecastProviderKeyStore(accessGroup: group)
        }
        ForecastProviderRegistry.register(OpenMeteoForecastService.option)
        ForecastProviderRegistry.register(MetNorwayForecastService.option)
        ForecastProviderRegistry.register(AccuWeatherForecastService.option)
        ForecastProviderRegistry.register(WeatherKitForecastService.option)
        ForecastProviderRegistry.register(PirateWeatherForecastService.option)
        ForecastProviderRegistry.register(StormglassForecastService.option)
    }

    static func keychainGroup(in bundle: Bundle) -> String? {
        keychainGroup(from: bundle.object(forInfoDictionaryKey: keychainGroupKey) as? String)
    }

    static func keychainGroup(from value: String?) -> String? {
        guard let value = value?.trimmingCharacters(in: .whitespaces),
              let dot = value.firstIndex(of: "."), value.index(after: dot) < value.endIndex else { return nil }
        let team = value[..<dot]
        guard team.count == 10, team.allSatisfy({ $0.isASCII && ($0.isUppercase || $0.isNumber) }) else { return nil }
        return value
    }
}
